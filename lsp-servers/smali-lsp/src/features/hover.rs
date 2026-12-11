//! Hover: Opcodes (Format, Operanden, Registerbreiten), Deskriptoren, Member-Referenzen,
//! Register (`p`→`v`), `.locals`/`.registers`, Labels.

use rowan::{TextRange, TextSize};

use super::{MemberKind, member_ref_at, token_at, type_at};
use crate::ast::{MethodModel, RegRef};
use crate::dalvik::descriptor::{class_part, field_signature, java_name, method_signature, short_name};
use crate::dalvik::opcodes;
use crate::document::Document;
use crate::index::WorkspaceIndex;
use crate::syntax::{SyntaxKind::*, SyntaxToken};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct HoverResult {
    pub markdown: String,
    pub range: TextRange,
}

fn res(markdown: String, range: TextRange) -> Option<HoverResult> {
    Some(HoverResult { markdown, range })
}

pub fn hover(doc: &Document, offset: TextSize, index: Option<&WorkspaceIndex>) -> Option<HoverResult> {
    let root = doc.root();
    let tok = token_at(&root, offset)?;
    let parent = tok.parent()?;
    let owner = doc.model.class.as_ref().map(|c| c.desc.as_str());

    // Opcode
    if parent.kind() == INSN && tok.kind() == IDENT && super::prev_non_trivia(&tok).is_none() {
        return match opcodes::lookup(tok.text()) {
            Some(info) => res(info.hover_markdown(), tok.text_range()),
            None => {
                let hint = opcodes::suggest(tok.text()).map(|s| format!(" – meinten Sie `{s}`?")).unwrap_or_default();
                res(format!("unbekannter Opcode `{}`{hint}", tok.text()), tok.text_range())
            }
        };
    }

    match tok.kind() {
        REGISTER => {
            let m = doc.model.method_at(offset)?;
            let r = RegRef::from_token(&tok)?;
            return res(register_hover(m, owner, &r), tok.text_range());
        }
        DIRECTIVE => {
            let m = doc.model.method_at(offset);
            return res(directive_hover(&tok, m, owner)?, tok.text_range());
        }
        LABEL => {
            let m = doc.model.method_at(offset)?;
            let name = &tok.text()[1..];
            let def = m.label_defs.iter().find(|(n, _)| n == name);
            let refs = m.label_refs.iter().filter(|r| r.name == name).count();
            let md = match def {
                Some((_, r)) => {
                    let line = crate::line_index::position(&doc.rope, r.start().into()).line + 1;
                    format!("Label `:{name}` – definiert in Zeile {line}, {refs} Verwendung(en) in `{}`", m.name)
                }
                None => format!("Label `:{name}` ist in `{}` nicht definiert", m.name),
            };
            return res(md, tok.text_range());
        }
        _ => {}
    }

    // Member-Referenz `Owner;->name…`
    if let Some(mr) = member_ref_at(&tok) {
        let on_owner = tok.text_range() == mr.owner_range;
        let on_name = tok.kind() == ARROW || mr.name_range.contains_inclusive(offset);
        if !on_owner && (on_name || type_at(&tok, offset).is_none()) {
            let (sig, what) = match &mr.kind {
                MemberKind::Method { proto } => (method_signature(Some(&mr.owner), &mr.name, proto), "Methode"),
                MemberKind::Field { ty } => (field_signature(Some(&mr.owner), &mr.name, ty), "Feld"),
            };
            let mut md = format!("```java\n{sig}\n```\n{what} `{}` in `{}`", mr.name, java_name(&mr.owner));
            if let MemberKind::Method { proto } = &mr.kind
                && let Ok((params, _)) = crate::dalvik::descriptor::parse_proto(proto)
            {
                let words = crate::dalvik::descriptor::param_words(&params);
                md.push_str(&format!(" · Parameter-Wörter: {words} (+1 Receiver außer bei `invoke-static`)"));
            }
            if let Some(loc) = index.and_then(|ix| match &mr.kind {
                MemberKind::Method { proto } => ix.method(&mr.owner, &mr.name, proto),
                MemberKind::Field { .. } => ix.field(&mr.owner, &mr.name),
            }) {
                md.push_str(&format!("\n\nDefiniert in `{}`, Zeile {}", file_name(&loc.uri), loc.range.start.line + 1));
            }
            let range = TextRange::new(mr.owner_range.start(), tok.text_range().end().max(mr.name_range.end()));
            return res(md, range);
        }
    }

    // Typdeskriptor
    if let Some(t) = type_at(&tok, offset) {
        return res(type_hover(&t.desc, index), t.range);
    }

    // Deklarationen: Methodenkopf, Feld
    match parent.kind() {
        METHOD_HEADER => {
            let m = doc.model.method_at(offset)?;
            if m.name_range.contains_inclusive(offset) {
                let regs = m.registers(owner);
                let md = format!(
                    "```java\n{}\n```\nRegister: total = {} · locals = {} · ins = {} (`p0` = `v{}`{})",
                    method_signature(owner, &m.name, &m.proto),
                    regs.total,
                    regs.locals,
                    regs.ins,
                    regs.locals,
                    if m.is_static { "" } else { ", `this`" }
                );
                return res(md, m.name_range);
            }
        }
        FIELD if tok.kind() == TYPED_NAME => {
            let (name, ty) = tok.text().split_once(':')?;
            return res(format!("```java\n{}\n```", field_signature(owner, name, ty)), tok.text_range());
        }
        _ => {}
    }
    None
}

fn file_name(uri: &tower_lsp_server::ls_types::Uri) -> String {
    let s = uri.as_str();
    s.rsplit('/').next().unwrap_or(s).to_string()
}

pub fn type_hover(desc: &str, index: Option<&WorkspaceIndex>) -> String {
    let java = java_name(desc);
    let mut md = format!("```java\n{java}\n```\nDeskriptor `{desc}`");
    let dims = desc.len() - desc.trim_start_matches('[').len();
    if dims > 0 {
        md.push_str(&format!(" · Array ({dims} Dimension(en)), belegt 1 Register"));
    } else if desc == "J" || desc == "D" {
        md.push_str(" · 64 Bit, belegt ein Registerpaar (`vN`, `vN+1`)");
    } else if desc == "V" {
        md.push_str(" · nur als Rückgabetyp");
    } else if desc.len() == 1 {
        md.push_str(" · belegt 1 Register");
    }
    if let (Some(class), Some(ix)) = (class_part(desc), index)
        && let Some(e) = ix.get(class)
    {
        md.push_str(&format!("\n\nDefiniert in `{}`, Zeile {}", file_name(&e.uri), e.range.start.line + 1));
    }
    md
}

fn register_hover(m: &MethodModel, owner: Option<&str>, r: &RegRef) -> String {
    let regs = m.registers(owner);
    let summary = format!(
        "\n\n`{}`: total = {} · locals = {} · ins = {}",
        m.name, regs.total, regs.locals, regs.ins
    );
    let v = regs.to_v(r.is_param, r.index);
    let p = if r.is_param { Some(r.index) } else { regs.to_p(v) };
    let mut head = if r.is_param { format!("`{}` = `v{v}`", r.name()) } else { format!("`v{v}`") };
    if !r.is_param && let Some(p) = p {
        head.push_str(&format!(" = `p{p}`"));
    }
    let detail = match p.and_then(|p| regs.slot(p).map(|s| (p, s))) {
        Some((_, s)) if s.is_this => format!(" – `this` (`{}`)", java_name(&s.desc)),
        Some((p, s)) => {
            let n = s.param_no.unwrap_or(0);
            let name = m
                .param_names
                .iter()
                .find(|(pp, _)| *pp == p)
                .map(|(_, n)| format!(" `{n}`"))
                .unwrap_or_default();
            if s.second_half {
                format!(" – zweite Hälfte von Parameter {} (`{}`)", n + 1, short_name(&s.desc))
            } else {
                let wide = if s.desc == "J" || s.desc == "D" { format!(", belegt auch `p{}`", p + 1) } else { String::new() };
                format!(" – Parameter {}{name}: `{}`{wide}", n + 1, short_name(&s.desc))
            }
        }
        None if r.is_param || v >= regs.total => " – **außerhalb** der Register dieser Methode".to_string(),
        None => " – lokales Register".to_string(),
    };
    let width = if v <= 15 {
        "passt in 4/8/16-Bit-Formate"
    } else if v <= 255 {
        "zu groß für 4-Bit-Formate (12x, 22c, 22t, 35c …)"
    } else {
        "nur in 16-Bit-Formaten (22x, 32x, 3rc)"
    };
    format!("{head}{detail}\n\n{width}{summary}")
}

fn directive_hover(tok: &SyntaxToken, m: Option<&MethodModel>, owner: Option<&str>) -> Option<String> {
    let name = tok.text();
    match (name, m) {
        (".locals", Some(m)) => {
            let r = m.registers(owner);
            Some(format!(
                "`.locals {}` → total = {} + ins {} = **{}** (`p0` = `v{}`)",
                r.locals, r.locals, r.ins, r.total, r.locals
            ))
        }
        (".registers", Some(m)) => {
            let r = m.registers(owner);
            Some(format!(
                "`.registers {}` → locals = {} − ins {} = **{}** (`p0` = `v{}`)",
                r.total, r.total, r.ins, r.locals, r.locals
            ))
        }
        _ => {
            let d = match name {
                ".class" => "Klassendeklaration (genau einmal, zuerst)",
                ".super" => "Oberklasse",
                ".source" => "Quelldatei",
                ".implements" => "implementiertes Interface",
                ".field" => "Felddeklaration `name:Typ`",
                ".method" => "Methodenkopf `.method <Flags> name(Parameter)Rückgabe`",
                ".end" => "Blockende",
                ".param" => "Parameter-Metadaten (`pN`, Name, Annotationen)",
                ".local" => "Debug-Info: lokale Variable",
                ".line" => "Debug-Info: Quellzeile",
                ".catch" => "Exception-Handler: `.catch Typ {:start .. :end} :handler`",
                ".catchall" => "Handler für alle Exceptions",
                ".annotation" => "Annotation",
                ".packed-switch" => "Payload für `packed-switch`",
                ".sparse-switch" => "Payload für `sparse-switch`",
                ".array-data" => "Payload für `fill-array-data`",
                ".prologue" | ".epilogue" => "Debug-Info",
                _ => return None,
            };
            Some(format!("`{name}` – {d}"))
        }
    }
}
