//! Statische Prüfungen: Syntax, Opcodes, Register (nach Instruktionsformat), Labels, `.catch`, Deskriptoren.

use std::collections::{HashMap, HashSet};

use rowan::TextRange;

use crate::ast::{FileModel, LabelUse, MethodModel, Operand, RegRef};
use crate::dalvik::descriptor::{param_words, parse_proto, validate_type};
use crate::dalvik::opcodes::{self, RegShape};
use crate::dalvik::registers::RegisterModel;
use crate::parser::SyntaxError;
use crate::syntax::{SyntaxKind::*, SyntaxNode};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Severity {
    Error,
    Warning,
    Hint,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Diag {
    pub range: TextRange,
    pub severity: Severity,
    pub code: &'static str,
    pub message: String,
}

fn d(range: TextRange, severity: Severity, code: &'static str, message: impl Into<String>) -> Diag {
    Diag { range, severity, code, message: message.into() }
}

pub fn check(root: &SyntaxNode, errors: &[SyntaxError], model: &FileModel) -> Vec<Diag> {
    let mut out: Vec<Diag> = errors
        .iter()
        .map(|e| d(e.range, Severity::Error, "syntax", e.message.clone()))
        .collect();
    let owner = model.class.as_ref().map(|c| c.desc.as_str());
    for m in &model.methods {
        check_method(m, owner, &mut out);
    }
    check_descriptors(root, &mut out);
    out.sort_by_key(|x| (x.range.start(), x.code));
    out
}

fn check_method(m: &MethodModel, owner: Option<&str>, out: &mut Vec<Diag>) {
    if let Some(r) = m.proto_range
        && let Err(e) = parse_proto(&m.proto)
    {
        out.push(d(r, Severity::Error, "bad-descriptor", format!("ungültiger Prototyp `{}`: {e}", m.proto)));
    }
    let regs = m.registers(owner);
    if !m.has_code() {
        return;
    }
    match (m.registers, m.locals) {
        (Some(_), Some((_, r))) => {
            out.push(d(r, Severity::Error, "missing-registers", "`.registers` und `.locals` gleichzeitig"));
        }
        (None, None) if !m.insns.is_empty() => {
            out.push(d(m.name_range, Severity::Error, "missing-registers", "Methode mit Code ohne `.registers`/`.locals`"));
        }
        (Some((n, r)), None) if n < regs.ins => {
            out.push(d(
                r,
                Severity::Error,
                "too-few-registers",
                format!("`.registers {n}` ist kleiner als die Parameter-Wörter (ins = {})", regs.ins),
            ));
        }
        _ => {}
    }

    for insn in &m.insns {
        let Some(info) = opcodes::lookup(&insn.opcode) else {
            let hint = opcodes::suggest(&insn.opcode).map(|s| format!(" – meinten Sie `{s}`?")).unwrap_or_default();
            out.push(d(insn.opcode_range, Severity::Error, "unknown-opcode", format!("unbekannter Opcode `{}`{hint}", insn.opcode)));
            continue;
        };
        let fmt = info.format;
        match fmt.shape() {
            RegShape::Plain => {
                let widths = fmt.reg_widths();
                let regs_ops = insn.operands.iter().filter_map(|o| match o {
                    Operand::Reg(r) => Some(*r),
                    _ => None,
                });
                for (i, r) in regs_ops.enumerate() {
                    if !in_range(&regs, &r, out) {
                        continue;
                    }
                    if let Some(&w) = widths.get(i) {
                        let v = regs.to_v(r.is_param, r.index);
                        let max = (1u32 << w) - 1;
                        if v > max {
                            let tip = match fmt.id() {
                                "12x" if insn.opcode.starts_with("move") => {
                                    format!(" – `{}/from16` nutzen", insn.opcode)
                                }
                                _ => " – Wert vorher mit `move…/from16` in ein niedriges Register kopieren".to_string(),
                            };
                            out.push(d(
                                r.range,
                                Severity::Error,
                                "register-width",
                                format!(
                                    "{} passt nicht in {w} Bit (max. `v{max}`) für `{}` (Format {}){tip}",
                                    reg_text(&regs, &r),
                                    insn.opcode,
                                    fmt.id()
                                ),
                            ));
                        }
                    }
                }
            }
            RegShape::List => {
                let Some((list, range)) = insn.operands.iter().find_map(|o| match o {
                    Operand::List(l, r) => Some((l, *r)),
                    _ => None,
                }) else {
                    continue;
                };
                if list.len() > 5 {
                    out.push(d(
                        range,
                        Severity::Error,
                        "too-many-args",
                        format!("`{}` erlaubt höchstens 5 Register ({} angegeben) – `/range` nutzen", insn.opcode, list.len()),
                    ));
                }
                for r in list {
                    if !in_range(&regs, r, out) {
                        continue;
                    }
                    let v = regs.to_v(r.is_param, r.index);
                    if v > 15 {
                        out.push(d(
                            r.range,
                            Severity::Error,
                            "register-width",
                            format!(
                                "{} passt nicht in 4 Bit (max. `v15`) für `{}` (Format {}) – `{}/range` nutzen",
                                reg_text(&regs, r),
                                insn.opcode,
                                fmt.id(),
                                insn.opcode
                            ),
                        ));
                    }
                }
                check_arity(info, insn.callee_proto.as_deref(), list.len() as u32, range, &insn.opcode, out);
            }
            RegShape::Range => {
                let Some((a, b, range)) = insn.operands.iter().find_map(|o| match o {
                    Operand::Range(a, b, r) => Some((*a, *b, *r)),
                    _ => None,
                }) else {
                    continue;
                };
                let ok_a = in_range(&regs, &a, out);
                let ok_b = in_range(&regs, &b, out);
                let (va, vb) = (regs.to_v(a.is_param, a.index), regs.to_v(b.is_param, b.index));
                if vb < va {
                    out.push(d(range, Severity::Error, "invoke-range", format!("Bereich nicht aufsteigend (`v{va}` .. `v{vb}`)")));
                } else if ok_a && ok_b {
                    let count = vb - va + 1;
                    if count > 255 {
                        out.push(d(range, Severity::Error, "invoke-range", format!("{count} Register – höchstens 255 erlaubt")));
                    }
                    check_arity(info, insn.callee_proto.as_deref(), count, range, &insn.opcode, out);
                }
            }
        }
    }

    // Labels (methodenlokal)
    let mut defined: HashMap<&str, TextRange> = HashMap::new();
    for (name, range) in &m.label_defs {
        if defined.insert(name.as_str(), *range).is_some() {
            out.push(d(*range, Severity::Error, "duplicate-label", format!("Label `:{name}` ist in dieser Methode doppelt definiert")));
        }
    }
    let used: HashSet<&str> = m.label_refs.iter().map(|r| r.name.as_str()).collect();
    for r in &m.label_refs {
        if !defined.contains_key(r.name.as_str()) {
            let code = if r.usage == LabelUse::Catch { "catch-range" } else { "undefined-label" };
            out.push(d(r.range, Severity::Error, code, format!("Label `:{}` ist in dieser Methode nicht definiert", r.name)));
        }
    }
    for (name, range) in &m.label_defs {
        if !used.contains(name.as_str()) {
            out.push(d(*range, Severity::Hint, "unused-label", format!("Label `:{name}` wird nicht verwendet")));
        }
    }
    for c in &m.catches {
        if let (Some(s), Some(e)) = (defined.get(c.start.name.as_str()), defined.get(c.end.name.as_str()))
            && s.start() > e.start()
        {
            out.push(d(c.start.range, Severity::Error, "catch-range", "`.catch`-Start liegt hinter dem Ende"));
        }
    }
}

fn reg_text(regs: &RegisterModel, r: &RegRef) -> String {
    if r.is_param {
        format!("`{}` = `v{}`", r.name(), regs.to_v(true, r.index))
    } else {
        format!("`{}`", r.name())
    }
}

/// `vN ≥ total` / `pK ≥ ins` → Diagnose; Rückgabe `true`, wenn im Bereich.
fn in_range(regs: &RegisterModel, r: &RegRef, out: &mut Vec<Diag>) -> bool {
    if !regs.declared {
        return true;
    }
    if r.is_param && r.index >= regs.ins {
        out.push(d(
            r.range,
            Severity::Error,
            "register-out-of-range",
            format!("`{}` existiert nicht: die Methode hat nur {} Parameter-Wörter (p0..p{})", r.name(), regs.ins, regs.ins.saturating_sub(1)),
        ));
        return false;
    }
    let v = regs.to_v(r.is_param, r.index);
    if v >= regs.total {
        out.push(d(
            r.range,
            Severity::Error,
            "register-out-of-range",
            format!("`{}` existiert nicht: die Methode hat {} Register (v0..v{})", r.name(), regs.total, regs.total.saturating_sub(1)),
        ));
        return false;
    }
    true
}

fn check_arity(
    info: &opcodes::OpInfo,
    proto: Option<&str>,
    count: u32,
    range: TextRange,
    opcode: &str,
    out: &mut Vec<Diag>,
) {
    if !info.is_invoke() || opcode.starts_with("invoke-polymorphic") || opcode.starts_with("invoke-custom") {
        return;
    }
    let Some(Ok((params, _))) = proto.map(parse_proto) else {
        return;
    };
    let expected = param_words(&params) + u32::from(!info.is_static_invoke());
    if count != expected {
        out.push(d(
            range,
            Severity::Error,
            "invoke-arity",
            format!("`{opcode}` erwartet {expected} Register (Parameter-Wörter{}), angegeben: {count}", if info.is_static_invoke() { "" } else { " + Receiver" }),
        ));
    }
}

/// Deskriptoren in Typpositionen prüfen (außerhalb von Annotationen).
fn check_descriptors(root: &SyntaxNode, out: &mut Vec<Diag>) {
    for node in root.descendants() {
        if !matches!(node.kind(), INSN | CLASS_DIRECTIVE | FIELD | CATCH) {
            continue;
        }
        if node.ancestors().any(|a| a.kind() == ANNOTATION) {
            continue;
        }
        let toks = crate::ast::non_trivia(&node);
        for (i, t) in toks.iter().enumerate() {
            match t.kind() {
                PROTO if node.kind() == INSN => {
                    let ret = toks.get(i + 1).map(|t| t.text()).unwrap_or("");
                    if let Err(e) = parse_proto(&format!("{}{ret}", t.text())) {
                        let end = toks.get(i + 1).map(|t| t.text_range().end()).unwrap_or(t.text_range().end());
                        out.push(d(TextRange::new(t.text_range().start(), end), Severity::Error, "bad-descriptor", e));
                    }
                }
                IDENT if i > 0 => {
                    let prev_proto = toks[i - 1].kind() == PROTO;
                    let txt = t.text();
                    let looks_like_class = (txt.starts_with('L') || txt.starts_with('[')) && txt.contains('/');
                    let class_dir_operand = node.kind() == CLASS_DIRECTIVE
                        && matches!(toks[0].text(), ".super" | ".implements" | ".class")
                        && i == toks.len() - 1;
                    if prev_proto {
                        continue; // bereits beim PROTO geprüft
                    }
                    if looks_like_class || class_dir_operand {
                        if let Err(e) = validate_type(txt, false) {
                            out.push(d(t.text_range(), Severity::Error, "bad-descriptor", format!("ungültiger Typ `{txt}`: {e}")));
                        }
                    }
                }
                _ => {}
            }
        }
    }
}
