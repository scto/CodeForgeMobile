//! CST: `FILE > (ENTRY | COMMENT | BLANK)*`, `ENTRY > WHITESPACE? KEY SEPARATOR? VALUE? NEWLINE?`.
//! Fortsetzungen bleiben als `CONTINUATION`-Tokens im jeweiligen Knoten erhalten; der Baum ist verlustfrei
//! (`SyntaxNode::to_string() == source`).

use std::ops::Range;

use rowan::{GreenNode, GreenNodeBuilder};

use crate::decode::{Decoded, decode};
use crate::lexer::{Item, RawEntry, lex};
use crate::syntax::{SyntaxKind, SyntaxNode};

#[derive(Debug, Clone)]
pub struct Entry {
    pub raw: RawEntry,
    pub key: Decoded,
    pub value: Decoded,
}

impl Entry {
    pub fn key(&self) -> &str {
        &self.key.text
    }

    pub fn value(&self) -> &str {
        &self.value.text
    }

    pub fn key_range(&self) -> Range<usize> {
        self.raw.key_range()
    }

    pub fn value_range(&self) -> Range<usize> {
        self.raw.value_range()
    }

    /// Alle physischen Zeilen des Eintrags inkl. Zeilenumbruch – zum Entfernen der Zeile.
    pub fn line_range(&self) -> Range<usize> {
        self.raw.line_start..self.raw.end
    }

    /// Inhalt ohne führenden Leerraum und ohne Zeilenumbruch.
    pub fn range(&self) -> Range<usize> {
        self.raw.start..self.raw.content_end
    }
}

#[derive(Debug, Clone)]
pub struct Parse {
    pub green: GreenNode,
    pub entries: Vec<Entry>,
    /// Kommentarzeilen: `#`/`!` bis Zeilenende.
    pub comments: Vec<Range<usize>>,
}

impl Parse {
    pub fn syntax(&self) -> SyntaxNode {
        SyntaxNode::new_root(self.green.clone())
    }

    pub fn entry(&self, key: &str) -> Option<&Entry> {
        // Java: letzte Definition gewinnt.
        self.entries.iter().rev().find(|e| e.key() == key)
    }

    /// Eintrag, in dessen Inhalt (inkl. Ende) der Offset liegt.
    pub fn entry_at(&self, offset: usize) -> Option<&Entry> {
        self.entries.iter().find(|e| e.raw.start <= offset && offset <= e.raw.content_end)
    }

    pub fn in_comment(&self, offset: usize) -> bool {
        self.comments.iter().any(|r| r.start <= offset && offset <= r.end)
    }
}

pub fn parse(src: &str) -> Parse {
    let items = lex(src);
    let mut b = GreenNodeBuilder::new();
    let mut entries = Vec::new();
    let mut comments = Vec::new();
    b.start_node(SyntaxKind::File.into());
    for item in items {
        match item {
            Item::Blank { range, content_end } => {
                b.start_node(SyntaxKind::Blank.into());
                token(&mut b, SyntaxKind::Whitespace, &src[range.start..content_end]);
                token(&mut b, SyntaxKind::Newline, &src[content_end..range.end]);
                b.finish_node();
            }
            Item::Comment { range, text_start, content_end } => {
                b.start_node(SyntaxKind::Comment.into());
                token(&mut b, SyntaxKind::Whitespace, &src[range.start..text_start]);
                token(&mut b, SyntaxKind::CommentText, &src[text_start..content_end]);
                token(&mut b, SyntaxKind::Newline, &src[content_end..range.end]);
                b.finish_node();
                comments.push(text_start..content_end);
            }
            Item::Entry(raw) => {
                b.start_node(SyntaxKind::Entry.into());
                token(&mut b, SyntaxKind::Whitespace, &src[raw.line_start..raw.start]);
                region(&mut b, src, SyntaxKind::Key, SyntaxKind::KeyText, raw.key_range(), &raw.continuations, true);
                region(
                    &mut b,
                    src,
                    SyntaxKind::Separator,
                    SyntaxKind::SeparatorText,
                    raw.separator_range(),
                    &raw.continuations,
                    false,
                );
                region(&mut b, src, SyntaxKind::Value, SyntaxKind::ValueText, raw.value_range(), &raw.continuations, false);
                token(&mut b, SyntaxKind::Newline, &src[raw.content_end..raw.end]);
                b.finish_node();
                let key = decode(raw.key_chars());
                let value = decode(raw.value_chars());
                entries.push(Entry { raw, key, value });
            }
        }
    }
    b.finish_node();
    Parse { green: b.finish(), entries, comments }
}

fn token(b: &mut GreenNodeBuilder<'_>, kind: SyntaxKind, text: &str) {
    if !text.is_empty() {
        b.token(kind.into(), text);
    }
}

/// Knoten über `range`; Fortsetzungen darin werden eigene Tokens. Fortsetzungen liegen immer zwischen zwei
/// Zeichen der logischen Zeile und überschneiden daher keine Bereichsgrenze.
fn region(
    b: &mut GreenNodeBuilder<'_>,
    src: &str,
    node: SyntaxKind,
    text_kind: SyntaxKind,
    range: Range<usize>,
    continuations: &[Range<usize>],
    always: bool,
) {
    if range.is_empty() && !always {
        return;
    }
    b.start_node(node.into());
    let mut pos = range.start;
    for c in continuations.iter().filter(|c| c.start >= range.start && c.start < range.end) {
        token(b, text_kind, &src[pos..c.start]);
        token(b, SyntaxKind::ContinuationToken, &src[c.start..c.end.min(range.end)]);
        pos = c.end.min(range.end);
    }
    token(b, text_kind, &src[pos..range.end]);
    b.finish_node();
}
