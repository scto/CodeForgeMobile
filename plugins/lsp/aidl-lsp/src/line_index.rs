//! Byte offset (`TextSize`) ↔ LSP `Position` conversion. LSP columns are UTF-16 code
//! units; ropey is built with `cr_lines` only, so line breaks are `\n`, `\r\n`, `\r`
//! exactly like in the LSP specification.

use ropey::Rope;
use tower_lsp_server::ls_types::{Position, Range};

use crate::syntax::{TextRange, TextSize};

pub fn offset_to_position(rope: &Rope, offset: TextSize) -> Position {
    let byte = usize::from(offset).min(rope.len_bytes());
    let ch = rope.byte_to_char(byte);
    let line = rope.char_to_line(ch);
    let line_start = rope.line_to_char(line);
    let col = rope.char_to_utf16_cu(ch) - rope.char_to_utf16_cu(line_start);
    Position::new(line as u32, col as u32)
}

pub fn range_to_lsp(rope: &Rope, range: TextRange) -> Range {
    Range::new(offset_to_position(rope, range.start()), offset_to_position(rope, range.end()))
}

/// Char index for an LSP position; out-of-range lines/columns are clamped (as the
/// specification demands for columns past the line end).
pub fn position_to_char(rope: &Rope, pos: Position) -> usize {
    let line = pos.line as usize;
    if line >= rope.len_lines() {
        return rope.len_chars();
    }
    let line_start = rope.line_to_char(line);
    let slice = rope.line(line);
    let mut content_len = slice.len_chars();
    // strip the line break
    while content_len > 0 && matches!(slice.char(content_len - 1), '\n' | '\r') {
        content_len -= 1;
    }
    let start_cu = rope.char_to_utf16_cu(line_start);
    let max_cu = rope.char_to_utf16_cu(line_start + content_len);
    let target = (start_cu + pos.character as usize).min(max_cu);
    rope.utf16_cu_to_char(target)
}

pub fn position_to_offset(rope: &Rope, pos: Position) -> TextSize {
    TextSize::from(rope.char_to_byte(position_to_char(rope, pos)) as u32)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn utf16_columns() {
        // "ä" = 1 UTF-16 unit / 2 bytes, "😀" = 2 UTF-16 units / 4 bytes
        let src = "// ä😀\nint x;\r\nvoid";
        let rope = Rope::from_str(src);
        let x = src.find('x').map(|i| TextSize::from(i as u32)).unwrap_or_default();
        assert_eq!(offset_to_position(&rope, x), Position::new(1, 4));
        let after_emoji = TextSize::from(src.find('\n').unwrap_or(0) as u32);
        assert_eq!(offset_to_position(&rope, after_emoji), Position::new(0, 6));
        assert_eq!(position_to_offset(&rope, Position::new(0, 6)), after_emoji);
        assert_eq!(position_to_offset(&rope, Position::new(2, 99)), TextSize::of(src));
        assert_eq!(position_to_offset(&rope, Position::new(1, 99)), TextSize::from((src.find('\r').unwrap_or(0)) as u32));
    }
}
