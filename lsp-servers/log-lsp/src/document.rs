//! Offenes Dokument: ropey für Edits, daraus Zeilen-Index und Blöcke (Analyse).

use std::sync::Arc;

use ropey::Rope;
use tower_lsp_server::ls_types::{Position, TextDocumentContentChangeEvent};

use crate::blocks::{Block, scan};
use crate::classify::{ANCHOR_AC, LineKind};
use crate::index::LineIndex;

/// Ergebnis der Analyse eines Textes – unveränderlich, per `Arc` zwischen Handlern geteilt.
#[derive(Debug, Default)]
pub struct Analysis {
    pub index: LineIndex,
    pub blocks: Vec<Block>,
}

impl Analysis {
    pub fn build(text: &[u8]) -> Self {
        let index = LineIndex::build(text, &ANCHOR_AC);
        let blocks = scan(text, &index);
        Self { index, blocks }
    }

    pub fn kind(&self, line: usize) -> LineKind {
        self.index.kind(line)
    }
}

pub struct Document {
    pub rope: Rope,
    pub version: i32,
    pub analysis: Arc<Analysis>,
}

impl Document {
    pub fn new(text: &str, version: i32) -> Self {
        let rope = Rope::from_str(text);
        let analysis = Arc::new(Analysis::build(text.as_bytes()));
        Self { rope, version, analysis }
    }

    /// Wendet LSP-Änderungen an (inkrementell oder Volltext) und analysiert neu.
    pub fn apply_changes(&mut self, changes: Vec<TextDocumentContentChangeEvent>, version: i32) {
        for ch in changes {
            match ch.range {
                Some(r) => {
                    let s = self.pos_to_char(r.start);
                    let e = self.pos_to_char(r.end).max(s);
                    self.rope.remove(s..e);
                    self.rope.insert(s, &ch.text);
                }
                None => self.rope = Rope::from_str(&ch.text),
            }
        }
        self.version = version;
        self.reanalyze();
    }

    /// Index und Blöcke neu aufbauen. Der Text wird dafür einmal zusammenhängend kopiert und danach
    /// verworfen (ropey bleibt die einzige dauerhafte Kopie). 50k Zeilen: wenige Millisekunden.
    fn reanalyze(&mut self) {
        let mut buf = Vec::with_capacity(self.rope.len_bytes());
        for c in self.rope.chunks() {
            buf.extend_from_slice(c.as_bytes());
        }
        self.analysis = Arc::new(Analysis::build(&buf));
    }

    /// LSP-Position (UTF-16) → Zeichenindex in ropey, geklemmt.
    pub fn pos_to_char(&self, p: Position) -> usize {
        let line = (p.line as usize).min(self.rope.len_lines().saturating_sub(1));
        let lc = self.rope.line_to_char(line);
        let line_slice = self.rope.line(line);
        let line_u16 = line_slice.len_utf16_cu();
        let base = self.rope.char_to_utf16_cu(lc);
        let u = base + (p.character as usize).min(line_u16);
        self.rope.utf16_cu_to_char(u)
    }

    /// Text einer Zeile (nach dem Index, ohne `\r\n`). Nur für angefragte Zeilen.
    pub fn line_text(&self, line: usize) -> Option<String> {
        if line >= self.analysis.index.line_count() {
            return None;
        }
        let (s, e) = self.analysis.index.raw_bounds(line);
        let e = e.min(self.rope.len_bytes());
        let mut t = self.rope.byte_slice(s.min(e)..e).to_string();
        if t.ends_with('\r') {
            t.pop();
        }
        Some(t)
    }
}

/// Byte-Offset in einer Zeile → UTF-16-Spalte.
pub fn byte_to_utf16(line: &str, byte: usize) -> u32 {
    let b = byte.min(line.len());
    let b = (0..=b).rev().find(|i| line.is_char_boundary(*i)).unwrap_or(0);
    line[..b].encode_utf16().count() as u32
}

/// UTF-16-Spalte → Byte-Offset in einer Zeile.
pub fn utf16_to_byte(line: &str, col: u32) -> usize {
    let mut u = 0u32;
    for (i, ch) in line.char_indices() {
        if u >= col {
            return i;
        }
        u += ch.len_utf16() as u32;
    }
    line.len()
}

#[cfg(test)]
mod tests {
    use super::*;
    use tower_lsp_server::ls_types::Range;

    #[test]
    fn incremental_edit_and_lines() {
        let mut d = Document::new("aä\r\nline2\n", 1);
        assert_eq!(d.line_text(0).as_deref(), Some("aä"));
        d.apply_changes(
            vec![TextDocumentContentChangeEvent {
                range: Some(Range::new(Position::new(1, 0), Position::new(1, 5))),
                range_length: None,
                text: "\tat com.x.Y.z(Y.kt:3)".into(),
            }],
            2,
        );
        assert_eq!(d.line_text(1).as_deref(), Some("\tat com.x.Y.z(Y.kt:3)"));
        assert_eq!(d.analysis.kind(1), LineKind::Frame);
        assert_eq!(byte_to_utf16("aä😀b", 7), 4);
        assert_eq!(utf16_to_byte("aä😀b", 4), 7);
    }
}
