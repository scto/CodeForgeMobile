pub mod definition;
pub mod extra;
pub mod hover;
pub mod rename;

use rowan::{TextRange, TextSize, TokenAtOffset};

use crate::dalvik::descriptor::{parse_type_at, split_types};
use crate::syntax::{SyntaxKind::*, SyntaxNode, SyntaxToken};

/// Nicht-Trivia-Token an `offset` (bei Grenzen das rechte, sonst das linke).
pub fn token_at(root: &SyntaxNode, offset: TextSize) -> Option<SyntaxToken> {
    if offset > root.text_range().end() {
        return None;
    }
    match root.token_at_offset(offset) {
        TokenAtOffset::None => None,
        TokenAtOffset::Single(t) => (!t.kind().is_trivia()).then_some(t),
        TokenAtOffset::Between(l, r) => {
            if !r.kind().is_trivia() {
                Some(r)
            } else if !l.kind().is_trivia() {
                Some(l)
            } else {
                None
            }
        }
    }
}

/// Ein Typdeskriptor innerhalb eines Tokens (absoluter Bereich + Text).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TypeAt {
    pub desc: String,
    pub range: TextRange,
}

/// Findet den Typdeskriptor unter dem Cursor in Tokens, die Typen enthalten
/// (`CLASS_TYPE`, `ARRAY_TYPE`, Typanteil von `TYPED_NAME`/`TYPED_STRING`, Elemente eines `PROTO`,
/// Rückgabe-/Operandentyp als `IDENT`).
pub fn type_at(tok: &SyntaxToken, offset: TextSize) -> Option<TypeAt> {
    let text = tok.text();
    let start = tok.text_range().start();
    let rel = usize::from(offset - start.min(offset));
    let abs = |a: usize, b: usize| TextRange::new(start + TextSize::from(a as u32), start + TextSize::from(b as u32));
    match tok.kind() {
        CLASS_TYPE | ARRAY_TYPE => Some(TypeAt { desc: text.to_string(), range: tok.text_range() }),
        TYPED_NAME | TYPED_STRING => {
            let colon = if tok.kind() == TYPED_STRING { text.rfind("\":")? + 1 } else { text.find(':')? };
            (rel > colon).then(|| TypeAt { desc: text[colon + 1..].to_string(), range: abs(colon + 1, text.len()) })
        }
        PROTO => {
            let inner = &text[1..text.len() - 1];
            let spans = split_types(inner).ok()?;
            spans.into_iter().find(|r| rel > r.start && rel <= r.end).map(|r| TypeAt {
                desc: inner[r.clone()].to_string(),
                range: abs(r.start + 1, r.end + 1),
            })
        }
        IDENT => {
            // Rückgabetyp nach PROTO oder Operandentyp wie `I`, `V`
            let prev = prev_non_trivia(tok);
            let is_type_pos = prev.as_ref().is_some_and(|p| p.kind() == PROTO);
            if is_type_pos && parse_type_at(text, 0, true).ok() == Some(text.len()) {
                Some(TypeAt { desc: text.to_string(), range: tok.text_range() })
            } else {
                None
            }
        }
        _ => None,
    }
}

pub fn prev_non_trivia(tok: &SyntaxToken) -> Option<SyntaxToken> {
    let mut t = tok.prev_token();
    while let Some(x) = t {
        if x.kind() == NEWLINE {
            return None;
        }
        if !x.kind().is_trivia() {
            return Some(x);
        }
        t = x.prev_token();
    }
    None
}

pub fn next_non_trivia(tok: &SyntaxToken) -> Option<SyntaxToken> {
    let mut t = tok.next_token();
    while let Some(x) = t {
        if x.kind() == NEWLINE {
            return None;
        }
        if !x.kind().is_trivia() {
            return Some(x);
        }
        t = x.next_token();
    }
    None
}

/// Member-Referenz `Owner;->name(…)R` bzw. `Owner;->name:T`.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct MemberRef {
    pub owner: String,
    pub owner_range: TextRange,
    pub name: String,
    pub name_range: TextRange,
    pub kind: MemberKind,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum MemberKind {
    Method { proto: String },
    Field { ty: String },
}

/// Erkennt eine Member-Referenz, zu der `tok` gehört (Owner, `->`, Name, Proto, Rückgabe).
pub fn member_ref_at(tok: &SyntaxToken) -> Option<MemberRef> {
    // Pfeil finden: tok selbst, links davon (Name/Proto/Rückgabe) oder rechts (Owner)
    let mut arrow = None;
    let mut cur = Some(tok.clone());
    for _ in 0..4 {
        let Some(t) = cur else { break };
        if t.kind() == ARROW {
            arrow = Some(t);
            break;
        }
        cur = prev_non_trivia(&t);
    }
    if arrow.is_none() && matches!(tok.kind(), CLASS_TYPE | ARRAY_TYPE) {
        arrow = next_non_trivia(tok).filter(|t| t.kind() == ARROW);
    }
    let arrow = arrow?;
    let owner = prev_non_trivia(&arrow).filter(|t| matches!(t.kind(), CLASS_TYPE | ARRAY_TYPE))?;
    let name_tok = next_non_trivia(&arrow)?;
    match name_tok.kind() {
        TYPED_NAME => {
            let (name, ty) = name_tok.text().split_once(':')?;
            let s = name_tok.text_range().start();
            Some(MemberRef {
                owner: owner.text().to_string(),
                owner_range: owner.text_range(),
                name: name.to_string(),
                name_range: TextRange::at(s, TextSize::from(name.len() as u32)),
                kind: MemberKind::Field { ty: ty.to_string() },
            })
        }
        IDENT => {
            let proto = next_non_trivia(&name_tok).filter(|t| t.kind() == PROTO)?;
            let ret = next_non_trivia(&proto).map(|t| t.text().to_string()).unwrap_or_default();
            Some(MemberRef {
                owner: owner.text().to_string(),
                owner_range: owner.text_range(),
                name: name_tok.text().to_string(),
                name_range: name_tok.text_range(),
                kind: MemberKind::Method { proto: format!("{}{ret}", proto.text()) },
            })
        }
        _ => None,
    }
}
