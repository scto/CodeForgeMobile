//! DocumentLinks für App-Frames `(File.kt:42)` und Build-Pfade (`e: file:///…:12:5`, javac, AAPT2).
//! Bis [`EAGER_LIMIT`] Links werden sofort aufgelöst (nur Treffer im Workspace), darüber lazy per
//! `documentLink/resolve` (Ziel erst beim Klick, `data` = Dokument + Zeile).

use std::path::PathBuf;
use std::str::FromStr;

use serde_json::{Value, json};
use tower_lsp_server::ls_types::{DocumentLink, Position, Range, Uri};

use super::uri_with_line;
use crate::document::{Document, byte_to_utf16};
use crate::workspace::{LineRef, WorkspaceIndex, line_ref, resolve};

/// Ab dieser Anzahl werden Links ohne Ziel geliefert und erst bei `resolve` aufgelöst.
pub const EAGER_LIMIT: usize = 300;

/// Alle Verweise eines Dokuments (Zeile, Zeilentext-Verweis). Nur Frame-/Build-Zeilen werden gelesen.
pub fn collect(doc: &Document) -> Vec<(u32, LineRef, Range)> {
    let a = &doc.analysis;
    let mut out = Vec::new();
    for (i, &k) in a.index.kinds.iter().enumerate() {
        if !(k == crate::classify::LineKind::Frame || k.is_build_error()) {
            continue;
        }
        let Some(text) = doc.line_text(i) else { continue };
        if let Some(r) = line_ref(k, &text) {
            let range = Range::new(
                Position::new(i as u32, byte_to_utf16(&text, r.span.0)),
                Position::new(i as u32, byte_to_utf16(&text, r.span.1)),
            );
            out.push((i as u32, r, range));
        }
    }
    out
}

fn first_target(ws: &WorkspaceIndex, r: &LineRef) -> Option<(PathBuf, Uri)> {
    let p = resolve(ws, r).into_iter().next()?;
    let u = uri_with_line(&p, r.line0, r.col0)?;
    Some((p, u))
}

pub fn compute(doc: &Document, doc_uri: &Uri, ws: &WorkspaceIndex) -> Vec<DocumentLink> {
    let refs = collect(doc);
    let eager = refs.len() <= EAGER_LIMIT;
    refs.into_iter()
        .filter_map(|(line, r, range)| {
            if eager {
                let (_, target) = first_target(ws, &r)?;
                Some(DocumentLink { range, target: Some(target), tooltip: Some(format!("Öffnen: {}", r.label)), data: None })
            } else {
                Some(DocumentLink {
                    range,
                    target: None,
                    tooltip: Some(format!("Öffnen: {}", r.label)),
                    data: Some(json!({ "uri": doc_uri.as_str(), "line": line })),
                })
            }
        })
        .collect()
}

/// Dokument-URI und Zeile aus `data` eines lazy Links.
pub fn resolve_data(data: &Value) -> Option<(Uri, u32)> {
    let uri = Uri::from_str(data.get("uri")?.as_str()?).ok()?;
    let line = u32::try_from(data.get("line")?.as_u64()?).ok()?;
    Some((uri, line))
}

/// Ziel für einen lazy Link berechnen.
pub fn resolve_link(doc: &Document, line: u32, ws: &WorkspaceIndex) -> Option<Uri> {
    let text = doc.line_text(line as usize)?;
    let r = line_ref(doc.analysis.kind(line as usize), &text)?;
    first_target(ws, &r).map(|(_, u)| u)
}
