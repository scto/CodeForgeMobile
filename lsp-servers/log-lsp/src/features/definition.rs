//! Go-to-Definition: Stack-Frame/Build-Pfad unter dem Cursor → Datei im Workspace,
//! Zeile 0-basiert (`:42` → 41, `:12:5` → (11, 4)). Mehrdeutig → alle Kandidaten.

use tower_lsp_server::ls_types::{GotoDefinitionResponse, Location, Position, Range, Uri};

use crate::document::Document;
use crate::workspace::{WorkspaceIndex, line_ref, resolve};

pub fn compute(doc: &Document, pos: Position, ws: &WorkspaceIndex) -> Option<GotoDefinitionResponse> {
    let line = pos.line as usize;
    let text = doc.line_text(line)?;
    let r = line_ref(doc.analysis.kind(line), &text)?;
    let target = Position::new(r.line0, r.col0);
    let locs: Vec<Location> = resolve(ws, &r)
        .into_iter()
        .filter_map(|p| Uri::from_file_path(&p))
        .map(|u| Location::new(u, Range::new(target, target)))
        .collect();
    match locs.len() {
        0 => None,
        1 => locs.into_iter().next().map(GotoDefinitionResponse::Scalar),
        _ => Some(GotoDefinitionResponse::Array(locs)),
    }
}
