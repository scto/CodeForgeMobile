//! Gliederung, Faltung, Vervollständigung und Hervorhebung für Smali.

use ropey::Rope;
use rowan::{TextRange, TextSize};
use tower_lsp_server::ls_types::{
    CompletionItem, CompletionItemKind, DocumentHighlight, DocumentHighlightKind, DocumentSymbol, FoldingRange,
    FoldingRangeKind, InsertTextFormat, SymbolKind,
};

use crate::ast::FileModel;
use crate::dalvik::opcodes;
use crate::features::token_at;
use crate::line_index;
use crate::syntax::{SyntaxKind::*, SyntaxNode};

#[allow(deprecated)] // DocumentSymbol::deprecated ist Pflichtfeld
fn sym(rope: &Rope, name: String, detail: Option<String>, kind: SymbolKind, range: TextRange, sel: TextRange) -> DocumentSymbol {
    DocumentSymbol {
        name,
        detail,
        kind,
        tags: None,
        deprecated: None,
        range: line_index::range(rope, range),
        selection_range: line_index::range(rope, sel),
        children: None,
    }
}

/// Klasse → Felder, Methoden (→ Labels).
pub fn document_symbols(model: &FileModel, root: &SyntaxNode, rope: &Rope) -> Vec<DocumentSymbol> {
    let mut members = Vec::new();
    for f in &model.fields {
        let kind = if f.is_static { SymbolKind::CONSTANT } else { SymbolKind::FIELD };
        members.push(sym(rope, f.name.clone(), Some(f.ty.clone()), kind, f.name_range, f.name_range));
    }
    for m in &model.methods {
        let kind = if m.name == "<init>" || m.name == "<clinit>" { SymbolKind::CONSTRUCTOR } else { SymbolKind::METHOD };
        let mut s = sym(rope, m.name.clone(), Some(m.proto.clone()), kind, m.range, m.name_range);
        let labels: Vec<DocumentSymbol> = m
            .label_defs
            .iter()
            .map(|(n, r)| sym(rope, format!(":{n}"), None, SymbolKind::KEY, *r, *r))
            .collect();
        if !labels.is_empty() {
            s.children = Some(labels);
        }
        members.push(s);
    }
    match &model.class {
        Some(c) => {
            let mut s = sym(rope, c.desc.clone(), None, SymbolKind::CLASS, root.text_range(), c.range);
            if !members.is_empty() {
                s.children = Some(members);
            }
            vec![s]
        }
        None => members,
    }
}

/// Methoden, Annotationen, Payloads (packed-switch, array-data …) und Kommentarblöcke.
pub fn folding_ranges(root: &SyntaxNode, rope: &Rope) -> Vec<FoldingRange> {
    let line = |o: TextSize| line_index::position(rope, usize::from(o)).line;
    let mut out = Vec::new();
    for node in root.descendants() {
        if !matches!(node.kind(), METHOD | ANNOTATION | PAYLOAD) {
            continue;
        }
        let r = node.text_range();
        let (s, mut e) = (line(r.start()), line(r.end()));
        // Knoten endet meist mit dem Zeilenumbruch → Ende ist die nächste Zeile
        if node.text().to_string().ends_with('\n') {
            e = e.saturating_sub(1);
        }
        if e > s {
            out.push(FoldingRange { start_line: s, end_line: e, ..Default::default() });
        }
    }
    let mut run: Option<(u32, u32)> = None;
    let flush = |run: &mut Option<(u32, u32)>, out: &mut Vec<FoldingRange>| {
        if let Some((s, e)) = run.take()
            && e > s
        {
            out.push(FoldingRange { start_line: s, end_line: e, kind: Some(FoldingRangeKind::Comment), ..Default::default() });
        }
    };
    for tok in root.descendants_with_tokens().filter_map(|e| e.into_token()) {
        if tok.kind() != COMMENT {
            continue;
        }
        let l = line(tok.text_range().start());
        match run {
            Some((s, e)) if l == e + 1 => run = Some((s, l)),
            _ => {
                flush(&mut run, &mut out);
                run = Some((l, l));
            }
        }
    }
    flush(&mut run, &mut out);
    out
}

const CLASS_DIRECTIVES: &[(&str, &str, &str)] = &[
    (".super", ".super L${1:java/lang/Object};", "Oberklasse"),
    (".implements", ".implements L${1:pkg/Interface};", "implementiertes Interface"),
    (".source", ".source \"${1:File}.java\"", "Quelldatei"),
    (".field", ".field ${1:private} ${2:name}:${3:I}", "Feld"),
    (
        ".method",
        ".method ${1:public} ${2:name}(${3})${4:V}\n    .registers ${5:1}\n\n    $0\n    return-void\n.end method",
        "Methode",
    ),
    (".annotation", ".annotation ${1:runtime} L${2:pkg/Anno};\n    $0\n.end annotation", "Annotation"),
];

const METHOD_DIRECTIVES: &[(&str, &str, &str)] = &[
    (".registers", ".registers ${1:2}", "Anzahl aller Register"),
    (".locals", ".locals ${1:1}", "Anzahl lokaler Register (ohne Parameter)"),
    (".param", ".param p${1:1}, \"${2:name}\"", "Parametername"),
    (".line", ".line ${1:1}", "Quellzeile"),
    (".local", ".local v${1:0}, \"${2:name}\":${3:I}", "lokale Variable (Debug-Info)"),
    (".end local", ".end local v${1:0}", "Ende einer lokalen Variable"),
    (".prologue", ".prologue", "Ende des Prologs"),
    (".catch", ".catch L${1:java/lang/Exception}; {:${2:try_start} .. :${3:try_end}} :${4:handler}", "Ausnahmebehandlung"),
    (".catchall", ".catchall {:${1:try_start} .. :${2:try_end}} :${3:handler}", "alle Ausnahmen"),
    (".end method", ".end method", "Methodenende"),
];

fn snippet(label: &str, body: &str, detail: &str, kind: CompletionItemKind) -> CompletionItem {
    CompletionItem {
        label: label.into(),
        kind: Some(kind),
        detail: Some(detail.into()),
        insert_text: Some(body.into()),
        insert_text_format: Some(InsertTextFormat::SNIPPET),
        filter_text: Some(label.trim_start_matches('.').into()),
        ..Default::default()
    }
}

/// Vorschläge je nach Position: Zeilenanfang (Direktiven/Opcodes), nach einem Opcode (Register, Labels),
/// nach `:` (Labels), in Typen (`L…;` aus dem Index).
pub fn completion(model: &FileModel, text: &str, offset: TextSize, classes: &[String]) -> Vec<CompletionItem> {
    let off = usize::from(offset).min(text.len());
    let line_start = text[..off].rfind('\n').map_or(0, |i| i + 1);
    let prefix = &text[line_start..off];
    let trimmed = prefix.trim_start();
    let current_word = trimmed.rsplit([' ', ',', '{', '(', '\t']).next().unwrap_or("");
    let method = model.method_at(offset);
    let mut out = Vec::new();

    if current_word.starts_with('L') && !current_word.contains(';') && trimmed.contains(' ') {
        for c in classes {
            out.push(CompletionItem {
                label: c.clone(),
                kind: Some(CompletionItemKind::CLASS),
                ..Default::default()
            });
        }
        return out;
    }
    if current_word.starts_with(':') {
        if let Some(m) = method {
            for (name, _) in &m.label_defs {
                out.push(CompletionItem {
                    label: format!(":{name}"),
                    kind: Some(CompletionItemKind::REFERENCE),
                    filter_text: Some(format!(":{name}")),
                    ..Default::default()
                });
            }
        }
        return out;
    }
    let first_word = !trimmed.contains([' ', '\t']);
    if first_word {
        match method {
            Some(_) => {
                for (l, b, d) in METHOD_DIRECTIVES {
                    out.push(snippet(l, b, d, CompletionItemKind::KEYWORD));
                }
                for op in opcodes::all() {
                    out.push(CompletionItem {
                        label: op.name.clone(),
                        kind: Some(CompletionItemKind::FUNCTION),
                        detail: Some(op.format.syntax().to_string()),
                        documentation: Some(tower_lsp_server::ls_types::Documentation::String(op.description.clone())),
                        ..Default::default()
                    });
                }
            }
            None => {
                for (l, b, d) in CLASS_DIRECTIVES {
                    out.push(snippet(l, b, d, CompletionItemKind::KEYWORD));
                }
            }
        }
        return out;
    }
    // Operanden: Register und Labels der Methode
    if let Some(m) = method {
        let owner = model.class.as_ref().map(|c| c.desc.as_str());
        let regs = m.registers(owner);
        for v in 0..regs.locals {
            out.push(CompletionItem {
                label: format!("v{v}"),
                kind: Some(CompletionItemKind::VARIABLE),
                detail: Some("lokales Register".into()),
                sort_text: Some(format!("a{v:05}")),
                ..Default::default()
            });
        }
        for (p, slot) in regs.slots.iter().enumerate() {
            let name = m.param_names.iter().find(|(i, _)| *i as usize == p).map(|(_, n)| n.clone());
            let detail = if slot.is_this {
                "this".to_string()
            } else {
                format!("{}{}", slot.desc, name.map(|n| format!(" {n}")).unwrap_or_default())
            };
            out.push(CompletionItem {
                label: format!("p{p}"),
                kind: Some(CompletionItemKind::VARIABLE),
                detail: Some(detail),
                sort_text: Some(format!("b{p:05}")),
                ..Default::default()
            });
        }
        for (name, _) in &m.label_defs {
            out.push(CompletionItem {
                label: format!(":{name}"),
                kind: Some(CompletionItemKind::REFERENCE),
                sort_text: Some(format!("c{name}")),
                ..Default::default()
            });
        }
    }
    out
}

/// Hervorhebung: gleiches Register oder gleiches Label innerhalb der Methode; Typen und Namen in der Datei.
pub fn highlights(model: &FileModel, root: &SyntaxNode, rope: &Rope, offset: TextSize) -> Vec<DocumentHighlight> {
    let Some(tok) = token_at(root, offset) else { return Vec::new() };
    let scope = match tok.kind() {
        REGISTER | LABEL => model.method_at(offset).map(|m| m.range).unwrap_or(root.text_range()),
        CLASS_TYPE => root.text_range(),
        _ => return Vec::new(),
    };
    let name = tok.text().to_string();
    let label_name = name.trim_start_matches(':').to_string();
    root.descendants_with_tokens()
        .filter_map(|e| e.into_token())
        .filter(|t| scope.contains_range(t.text_range()))
        .filter(|t| match tok.kind() {
            LABEL => t.kind() == LABEL && t.text().trim_start_matches(':') == label_name,
            k => t.kind() == k && t.text() == name,
        })
        .map(|t| {
            let def = t.parent().is_some_and(|p| p.kind() == LABEL_DEF);
            DocumentHighlight {
                range: line_index::range(rope, t.text_range()),
                kind: Some(if def { DocumentHighlightKind::WRITE } else { DocumentHighlightKind::READ }),
            }
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::parser::parse;

    const SRC: &str = ".class public Lcom/a/B;\n.super Ljava/lang/Object;\n\n# eins\n# zwei\n.field private x:I\n\n.method public f(I)V\n    .registers 3\n    const/4 v0, 0x1\n    if-eqz p1, :done\n    add-int v0, v0, p1\n    :done\n    return-void\n.end method\n";

    fn setup() -> (FileModel, SyntaxNode, Rope) {
        let p = parse(SRC);
        let root = p.syntax();
        (FileModel::build(&root), root, Rope::from_str(SRC))
    }

    #[test]
    fn outline() {
        let (m, root, rope) = setup();
        let s = document_symbols(&m, &root, &rope);
        assert_eq!(s.len(), 1);
        let kids = s[0].children.as_ref().unwrap();
        assert_eq!(kids.iter().map(|k| k.name.as_str()).collect::<Vec<_>>(), ["x", "f"]);
        assert_eq!(kids[1].children.as_ref().unwrap()[0].name, ":done");
    }

    #[test]
    fn folds_method_and_comments() {
        let (_, root, rope) = setup();
        let f = folding_ranges(&root, &rope);
        assert!(f.iter().any(|r| r.start_line == 7 && r.end_line == 14), "{f:?}");
        assert!(f.iter().any(|r| r.kind == Some(FoldingRangeKind::Comment) && r.start_line == 3 && r.end_line == 4));
    }

    #[test]
    fn completes_by_position() {
        let (m, _, _) = setup();
        let at = |needle: &str, extra: usize| TextSize::from((SRC.find(needle).unwrap() + extra) as u32);
        // Zeilenanfang in der Methode → Opcodes
        let items = completion(&m, SRC, at("    const/4", 4), &[]);
        assert!(items.iter().any(|c| c.label == "invoke-virtual"));
        assert!(items.iter().any(|c| c.label == ".locals"));
        // Operand → Register v0..v1 (3 Register, 2 Parameter-Slots: this, I) und p0/p1
        let items = completion(&m, SRC, at("add-int v0", 8), &[]);
        let labels: Vec<&str> = items.iter().map(|c| c.label.as_str()).collect();
        assert!(labels.contains(&"v0") && labels.contains(&"p1") && labels.contains(&":done"));
        assert!(!labels.contains(&"v1"), "nur 1 lokales Register: {labels:?}");
        // außerhalb von Methoden → Klassen-Direktiven
        let items = completion(&m, SRC, at(".field", 0), &[]);
        assert!(items.iter().any(|c| c.label == ".method"));
    }

    #[test]
    fn highlights_registers_in_method() {
        let (m, root, rope) = setup();
        let off = TextSize::from(SRC.find("v0, 0x1").unwrap() as u32);
        assert_eq!(highlights(&m, &root, &rope, off).len(), 3);
        let off = TextSize::from(SRC.find(":done\n").unwrap() as u32 + 1);
        assert_eq!(highlights(&m, &root, &rope, off).len(), 2);
    }
}
