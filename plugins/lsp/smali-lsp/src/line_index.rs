//! Byte-Offset ↔ LSP-Position (UTF-16) über ropey.

use ropey::Rope;
use rowan::{TextRange, TextSize};
use tower_lsp_server::ls_types::{Position, Range};

/// LSP-Position → Byte-Offset (auf Zeilenende/Dateiende begrenzt).
pub fn offset(rope: &Rope, pos: Position) -> usize {
    char_index(rope, pos).map(|c| rope.char_to_byte(c)).unwrap_or(rope.len_bytes())
}

/// LSP-Position → Zeichenindex (für Edits).
pub fn char_index(rope: &Rope, pos: Position) -> Option<usize> {
    let line = pos.line as usize;
    if line >= rope.len_lines() {
        return None;
    }
    let line_start = rope.line_to_char(line);
    let line_slice = rope.line(line);
    // Zeilenende ohne Umbruch
    let mut line_len = line_slice.len_chars();
    while line_len > 0 {
        let c = line_slice.char(line_len - 1);
        if c == '\n' || c == '\r' {
            line_len -= 1;
        } else {
            break;
        }
    }
    let base_u16 = rope.char_to_utf16_cu(line_start);
    let end_u16 = rope.char_to_utf16_cu(line_start + line_len);
    let target = (base_u16 + pos.character as usize).min(end_u16);
    Some(rope.utf16_cu_to_char(target))
}

/// Byte-Offset → LSP-Position.
pub fn position(rope: &Rope, offset: usize) -> Position {
    let offset = offset.min(rope.len_bytes());
    let c = rope.byte_to_char(offset);
    let line = rope.char_to_line(c);
    let line_start = rope.line_to_char(line);
    let col = rope.char_to_utf16_cu(c) - rope.char_to_utf16_cu(line_start);
    Position::new(line as u32, col as u32)
}

pub fn range(rope: &Rope, r: TextRange) -> Range {
    Range::new(position(rope, r.start().into()), position(rope, r.end().into()))
}

pub fn text_size(rope: &Rope, pos: Position) -> TextSize {
    TextSize::from(offset(rope, pos) as u32)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn utf16_roundtrip() {
        let rope = Rope::from_str("a😀b\r\nxy\n");
        assert_eq!(offset(&rope, Position::new(0, 3)), 5); // nach dem Emoji (2 UTF-16-Einheiten)
        assert_eq!(position(&rope, 5), Position::new(0, 3));
        assert_eq!(offset(&rope, Position::new(1, 1)), 9);
        assert_eq!(offset(&rope, Position::new(0, 99)), 6); // begrenzt aufs Zeilenende
    }
}
