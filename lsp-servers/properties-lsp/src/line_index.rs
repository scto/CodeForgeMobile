//! Byte-Offset ↔ LSP-Position (UTF-16) über `ropey`.
//!
//! `ropey` ist ohne `unicode_lines` gebaut: Zeilenenden sind nur `\n`, `\r\n`, `\r` – wie in Java und LSP.
//! Ein Formfeed (`\x0c`) ist in `.properties` Leerraum und darf keine Zeile beenden.

use ropey::Rope;
use tower_lsp_server::ls_types::{Position, Range};

/// Byte-Offset → Position (Spalte in UTF-16-Code-Units).
pub fn position(rope: &Rope, byte: usize) -> Position {
    let byte = byte.min(rope.len_bytes());
    let char_idx = rope.byte_to_char(byte);
    let line = rope.char_to_line(char_idx);
    let line_start = rope.line_to_char(line);
    let col = rope.char_to_utf16_cu(char_idx) - rope.char_to_utf16_cu(line_start);
    Position::new(line as u32, col as u32)
}

pub fn range(rope: &Rope, r: &std::ops::Range<usize>) -> Range {
    Range::new(position(rope, r.start), position(rope, r.end))
}

/// Position → Char-Index; Zeile und Spalte werden auf das Dokument begrenzt.
pub fn char_index(rope: &Rope, pos: Position) -> usize {
    let line = (pos.line as usize).min(rope.len_lines().saturating_sub(1));
    let line_start = rope.line_to_char(line);
    let line_end = if line + 1 < rope.len_lines() {
        rope.line_to_char(line + 1)
    } else {
        rope.len_chars()
    };
    let start_cu = rope.char_to_utf16_cu(line_start);
    let end_cu = rope.char_to_utf16_cu(line_end);
    let cu = (start_cu + pos.character as usize).min(end_cu);
    rope.utf16_cu_to_char(cu)
}

/// Position → Byte-Offset.
pub fn byte_offset(rope: &Rope, pos: Position) -> usize {
    rope.char_to_byte(char_index(rope, pos))
}
