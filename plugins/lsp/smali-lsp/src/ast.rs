//! Typisierte Sicht auf den CST: Klasse, Felder, Methoden mit Instruktionen, Labels und `.catch`.

use rowan::TextRange;

use crate::dalvik::descriptor::parse_proto;
use crate::dalvik::registers::RegisterModel;
use crate::syntax::{SyntaxKind::*, SyntaxNode, SyntaxToken};

#[derive(Debug, Clone, Default)]
pub struct FileModel {
    pub class: Option<ClassDecl>,
    pub fields: Vec<FieldDecl>,
    pub methods: Vec<MethodModel>,
}

#[derive(Debug, Clone)]
pub struct ClassDecl {
    pub desc: String,
    pub range: TextRange,
}

#[derive(Debug, Clone)]
pub struct FieldDecl {
    pub name: String,
    pub ty: String,
    pub name_range: TextRange,
    pub is_static: bool,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct RegRef {
    pub is_param: bool,
    pub index: u32,
    pub range: TextRange,
}

impl RegRef {
    pub fn from_token(tok: &SyntaxToken) -> Option<Self> {
        let t = tok.text();
        let is_param = t.starts_with('p');
        let index = t.get(1..)?.parse().ok()?;
        Some(Self { is_param, index, range: tok.text_range() })
    }

    pub fn name(&self) -> String {
        format!("{}{}", if self.is_param { 'p' } else { 'v' }, self.index)
    }
}

#[derive(Debug, Clone)]
pub enum Operand {
    Reg(RegRef),
    List(Vec<RegRef>, TextRange),
    Range(RegRef, RegRef, TextRange),
    Label(String, TextRange),
    Other(TextRange),
}

#[derive(Debug, Clone)]
pub struct Insn {
    pub opcode: String,
    pub opcode_range: TextRange,
    pub operands: Vec<Operand>,
    /// Prototyp einer referenzierten Methode (`->m(…)R`), falls vorhanden
    pub callee_proto: Option<String>,
    pub range: TextRange,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LabelUse {
    Insn,
    Catch,
    Payload,
}

#[derive(Debug, Clone)]
pub struct LabelRef {
    pub name: String,
    /// Bereich des ganzen Tokens inkl. `:`
    pub range: TextRange,
    pub usage: LabelUse,
}

#[derive(Debug, Clone)]
pub struct Catch {
    pub start: LabelRef,
    pub end: LabelRef,
    pub handler: Option<LabelRef>,
}

#[derive(Debug, Clone)]
pub struct MethodModel {
    pub name: String,
    pub name_range: TextRange,
    pub proto: String,
    pub proto_range: Option<TextRange>,
    pub params: Vec<String>,
    pub ret: String,
    pub flags: Vec<String>,
    pub is_static: bool,
    pub range: TextRange,
    pub header_range: TextRange,
    pub registers: Option<(u32, TextRange)>,
    pub locals: Option<(u32, TextRange)>,
    /// `.param pN, "name"`
    pub param_names: Vec<(u32, String)>,
    pub insns: Vec<Insn>,
    pub label_defs: Vec<(String, TextRange)>,
    pub label_refs: Vec<LabelRef>,
    pub catches: Vec<Catch>,
}

impl MethodModel {
    pub fn has_code(&self) -> bool {
        !self.flags.iter().any(|f| f == "abstract" || f == "native")
    }

    pub fn registers(&self, owner: Option<&str>) -> RegisterModel {
        RegisterModel::new(
            self.is_static,
            owner,
            &self.params,
            self.registers.map(|r| r.0),
            self.locals.map(|l| l.0),
        )
    }

    pub fn key(&self) -> String {
        format!("{}{}", self.name, self.proto)
    }
}

pub fn non_trivia(node: &SyntaxNode) -> Vec<SyntaxToken> {
    node.descendants_with_tokens()
        .filter_map(|e| e.into_token())
        .filter(|t| !t.kind().is_trivia())
        .collect()
}

fn parse_number(s: &str) -> Option<u32> {
    let s = s.trim();
    if let Some(h) = s.strip_prefix("0x").or_else(|| s.strip_prefix("0X")) {
        u32::from_str_radix(h, 16).ok()
    } else {
        s.parse().ok()
    }
}

fn label_ref(tok: &SyntaxToken, usage: LabelUse) -> LabelRef {
    LabelRef { name: tok.text()[1..].to_string(), range: tok.text_range(), usage }
}

impl FileModel {
    pub fn build(root: &SyntaxNode) -> Self {
        let mut m = FileModel::default();
        for node in root.children() {
            match node.kind() {
                CLASS_DIRECTIVE => {
                    let toks = non_trivia(&node);
                    if toks.first().map(|t| t.text()) == Some(".class") && m.class.is_none() {
                        if let Some(t) = toks.iter().skip(1).rfind(|t| t.kind() == CLASS_TYPE) {
                            m.class = Some(ClassDecl { desc: t.text().to_string(), range: t.text_range() });
                        }
                    }
                }
                FIELD => {
                    let toks = non_trivia(&node);
                    if let Some(t) = toks.iter().find(|t| t.kind() == TYPED_NAME) {
                        let (name, ty) = t.text().split_once(':').unwrap_or((t.text(), ""));
                        let start = t.text_range().start();
                        m.fields.push(FieldDecl {
                            name: name.to_string(),
                            ty: ty.to_string(),
                            name_range: TextRange::at(start, (name.len() as u32).into()),
                            is_static: toks.iter().any(|t| t.kind() == IDENT && t.text() == "static"),
                        });
                    }
                }
                METHOD => m.methods.push(build_method(&node)),
                _ => {}
            }
        }
        m
    }

    pub fn method_at(&self, offset: rowan::TextSize) -> Option<&MethodModel> {
        self.methods.iter().find(|m| m.range.contains_inclusive(offset))
    }
}

fn build_method(node: &SyntaxNode) -> MethodModel {
    let mut mm = MethodModel {
        name: String::new(),
        name_range: node.text_range(),
        proto: String::new(),
        proto_range: None,
        params: Vec::new(),
        ret: String::new(),
        flags: Vec::new(),
        is_static: false,
        range: node.text_range(),
        header_range: node.text_range(),
        registers: None,
        locals: None,
        param_names: Vec::new(),
        insns: Vec::new(),
        label_defs: Vec::new(),
        label_refs: Vec::new(),
        catches: Vec::new(),
    };
    for child in node.children() {
        match child.kind() {
            METHOD_HEADER => {
                mm.header_range = child.text_range();
                let toks = non_trivia(&child);
                let proto_idx = toks.iter().position(|t| t.kind() == PROTO);
                if let Some(pi) = proto_idx {
                    if pi > 1 {
                        let n = &toks[pi - 1];
                        mm.name = n.text().to_string();
                        mm.name_range = n.text_range();
                    }
                    let ret = toks.get(pi + 1).map(|t| t.text()).unwrap_or("");
                    mm.proto = format!("{}{}", toks[pi].text(), ret);
                    let end = toks.get(pi + 1).map(|t| t.text_range().end()).unwrap_or(toks[pi].text_range().end());
                    mm.proto_range = Some(TextRange::new(toks[pi].text_range().start(), end));
                    if let Ok((p, r)) = parse_proto(&mm.proto) {
                        mm.params = p;
                        mm.ret = r;
                    }
                    mm.flags = toks[1..pi.saturating_sub(1).max(1)].iter().map(|t| t.text().to_string()).collect();
                } else if let Some(last) = toks.last().filter(|_| toks.len() > 1) {
                    mm.name = last.text().to_string();
                    mm.name_range = last.text_range();
                }
                mm.is_static = mm.flags.iter().any(|f| f == "static");
            }
            DIRECTIVE_LINE => {
                let toks = non_trivia(&child);
                match toks.first().map(|t| t.text()) {
                    Some(".registers") | Some(".locals") => {
                        let v = toks.get(1).and_then(|t| parse_number(t.text()));
                        if let Some(v) = v {
                            let r = toks[1].text_range();
                            if toks[0].text() == ".registers" {
                                mm.registers = Some((v, r));
                            } else {
                                mm.locals = Some((v, r));
                            }
                        }
                    }
                    Some(".param") => {
                        if let (Some(r), Some(s)) = (
                            toks.get(1).and_then(RegRef::from_token),
                            toks.iter().find(|t| t.kind() == STRING),
                        ) {
                            mm.param_names.push((r.index, s.text().trim_matches('"').to_string()));
                        }
                    }
                    _ => {}
                }
            }
            LABEL_DEF => {
                if let Some(t) = non_trivia(&child).first() {
                    mm.label_defs.push((t.text()[1..].to_string(), t.text_range()));
                }
            }
            CATCH => {
                let labels: Vec<_> = non_trivia(&child)
                    .into_iter()
                    .filter(|t| t.kind() == LABEL)
                    .map(|t| label_ref(&t, LabelUse::Catch))
                    .collect();
                mm.label_refs.extend(labels.iter().cloned());
                if labels.len() >= 2 {
                    mm.catches.push(Catch {
                        start: labels[0].clone(),
                        end: labels[1].clone(),
                        handler: labels.get(2).cloned(),
                    });
                }
            }
            PAYLOAD => {
                for entry in child.children().filter(|n| n.kind() == PAYLOAD_ENTRY) {
                    for t in non_trivia(&entry).into_iter().filter(|t| t.kind() == LABEL) {
                        mm.label_refs.push(label_ref(&t, LabelUse::Payload));
                    }
                }
            }
            INSN => {
                let insn = build_insn(&child);
                for op in &insn.operands {
                    if let Operand::Label(name, range) = op {
                        mm.label_refs.push(LabelRef { name: name.clone(), range: *range, usage: LabelUse::Insn });
                    }
                }
                mm.insns.push(insn);
            }
            _ => {}
        }
    }
    mm
}

fn build_insn(node: &SyntaxNode) -> Insn {
    let toks = non_trivia(node);
    let op = &toks[0];
    let mut operands = Vec::new();
    let mut callee_proto = None;
    let mut i = 1;
    while i < toks.len() {
        let t = &toks[i];
        match t.kind() {
            REGISTER => {
                if let Some(r) = RegRef::from_token(t) {
                    operands.push(Operand::Reg(r));
                }
            }
            LBRACE => {
                let start = t.text_range().start();
                let mut regs = Vec::new();
                let mut has_range = false;
                let mut end = t.text_range().end();
                i += 1;
                while i < toks.len() {
                    let u = &toks[i];
                    end = u.text_range().end();
                    match u.kind() {
                        RBRACE => break,
                        REGISTER => regs.extend(RegRef::from_token(u)),
                        DOTDOT => has_range = true,
                        _ => {}
                    }
                    i += 1;
                }
                let r = TextRange::new(start, end);
                if has_range && regs.len() == 2 {
                    operands.push(Operand::Range(regs[0], regs[1], r));
                } else {
                    operands.push(Operand::List(regs, r));
                }
            }
            LABEL => operands.push(Operand::Label(t.text()[1..].to_string(), t.text_range())),
            COMMA => {}
            PROTO => {
                let ret = toks.get(i + 1).map(|t| t.text()).unwrap_or("");
                callee_proto = Some(format!("{}{}", t.text(), ret));
                operands.push(Operand::Other(t.text_range()));
            }
            _ => operands.push(Operand::Other(t.text_range())),
        }
        i += 1;
    }
    Insn {
        opcode: op.text().to_string(),
        opcode_range: op.text_range(),
        operands,
        callee_proto,
        range: node.text_range(),
    }
}
