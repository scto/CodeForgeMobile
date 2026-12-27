//! LSP-Features auf Basis von [`crate::document::Analysis`].

pub mod definition;
pub mod diagnostics;
pub mod folding;
pub mod highlight;
pub mod hover;
pub mod links;
pub mod symbols;

use std::path::Path;
use std::str::FromStr;

use tower_lsp_server::ls_types::{Position, Range, Uri};

/// Zeilenbereich (ganze Zeilen) als LSP-Range.
pub fn line_range(start: u32, end: u32, end_col: u32) -> Range {
    Range::new(Position::new(start, 0), Position::new(end, end_col))
}

/// `file:///…/File.kt#L42` bzw. `#L12,5` (1-basiert, wie in Editoren üblich).
pub fn uri_with_line(path: &Path, line0: u32, col0: u32) -> Option<Uri> {
    let base = Uri::from_file_path(path)?;
    let frag = if col0 > 0 { format!("#L{},{}", line0 + 1, col0 + 1) } else { format!("#L{}", line0 + 1) };
    Uri::from_str(&format!("{}{}", base.as_str(), frag)).ok()
}
