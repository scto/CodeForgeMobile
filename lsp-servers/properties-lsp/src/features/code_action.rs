//! Quick-Fixes: werden mit den Diagnosen berechnet, hier nur nach Range und `only` gefiltert.

use std::collections::HashMap;

use tower_lsp_server::ls_types::{
    CodeAction, CodeActionKind, CodeActionOrCommand, CodeActionParams, Position, Range, TextEdit, Uri, WorkspaceEdit,
};

use crate::document::Document;
use crate::line_index;

fn before(a: Position, b: Position) -> bool {
    (a.line, a.character) < (b.line, b.character)
}

/// Überschneidung inkl. Berührung (Cursor am Rand einer Diagnose zählt).
fn intersects(a: Range, b: Range) -> bool {
    !before(a.end, b.start) && !before(b.end, a.start)
}

pub fn code_actions(doc: &Document, uri: &Uri, params: &CodeActionParams) -> Vec<CodeActionOrCommand> {
    if let Some(only) = &params.context.only {
        // Kinds sind hierarchisch: `""` und `quickfix` schließen `quickfix` ein.
        if !only.iter().any(|k| CodeActionKind::QUICKFIX.as_str().starts_with(k.as_str())) {
            return Vec::new();
        }
    }
    let mut actions = Vec::new();
    for issue in &doc.issues {
        let diagnostic = doc.to_lsp(uri, issue);
        if !intersects(diagnostic.range, params.range) {
            continue;
        }
        for fix in &issue.fixes {
            let edits: Vec<TextEdit> = fix
                .edits
                .iter()
                .map(|e| TextEdit { range: line_index::range(&doc.rope, &e.range), new_text: e.new_text.clone() })
                .collect();
            let mut changes = HashMap::new();
            changes.insert(uri.clone(), edits);
            actions.push(CodeActionOrCommand::CodeAction(CodeAction {
                title: fix.title.clone(),
                kind: Some(CodeActionKind::QUICKFIX),
                diagnostics: Some(vec![diagnostic.clone()]),
                edit: Some(WorkspaceEdit { changes: Some(changes), ..Default::default() }),
                is_preferred: fix.preferred.then_some(true),
                ..Default::default()
            }));
        }
    }
    actions
}
