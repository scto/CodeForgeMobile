//! An open editor document: rope (for incremental edits) + current parse.

use ropey::Rope;
use tower_lsp_server::ls_types::{
    CodeAction, CodeActionKind, Diagnostic, DiagnosticSeverity, NumberOrString, TextDocumentContentChangeEvent,
    TextEdit, Uri, WorkspaceEdit,
};

use crate::check::{self, TypeLookup};
use crate::diag::{Diag, Severity};
use crate::line_index::{position_to_char, range_to_lsp};
use crate::parser::{Parse, parse};

pub const SOURCE: &str = "aidl-lsp";

pub struct Document {
    pub rope: Rope,
    pub version: i32,
    text: String,
    parse: Parse,
}

impl Document {
    pub fn new(text: &str, version: i32) -> Self {
        Self { rope: Rope::from_str(text), version, text: text.to_string(), parse: parse(text) }
    }

    pub fn text(&self) -> &str {
        &self.text
    }

    pub fn parse(&self) -> &Parse {
        &self.parse
    }

    /// Applies one `didChange` content change (ranged or full text).
    pub fn apply(&mut self, change: TextDocumentContentChangeEvent) {
        match change.range {
            Some(range) => {
                let mut start = position_to_char(&self.rope, range.start);
                let mut end = position_to_char(&self.rope, range.end);
                if end < start {
                    std::mem::swap(&mut start, &mut end);
                }
                self.rope.remove(start..end);
                self.rope.insert(start, &change.text);
            }
            None => self.rope = Rope::from_str(&change.text),
        }
    }

    pub fn reparse(&mut self) {
        self.text = self.rope.to_string();
        self.parse = parse(&self.text);
    }

    pub fn diags(&self, lookup: &dyn TypeLookup) -> Vec<Diag> {
        check::check(&self.parse, lookup)
    }

    pub fn to_lsp(&self, d: &Diag) -> Diagnostic {
        Diagnostic {
            range: range_to_lsp(&self.rope, d.range),
            severity: Some(match d.severity {
                Severity::Error => DiagnosticSeverity::ERROR,
                Severity::Warning => DiagnosticSeverity::WARNING,
                Severity::Hint => DiagnosticSeverity::HINT,
            }),
            code: Some(NumberOrString::String(d.code.to_string())),
            source: Some(SOURCE.into()),
            message: d.message.clone(),
            ..Default::default()
        }
    }

    pub fn diagnostics(&self, lookup: &dyn TypeLookup) -> Vec<Diagnostic> {
        self.diags(lookup).iter().map(|d| self.to_lsp(d)).collect()
    }

    /// Quick-fixes for all diagnostics that match the request.
    /// `wanted` = diagnostics sent by the client (matched by code + range); if empty,
    /// every diagnostic overlapping `range` is used.
    pub fn code_actions(
        &self,
        uri: &Uri,
        lookup: &dyn TypeLookup,
        range: tower_lsp_server::ls_types::Range,
        wanted: &[Diagnostic],
    ) -> Vec<CodeAction> {
        let mut actions = Vec::new();
        for d in self.diags(lookup).iter().filter(|d| !d.fixes.is_empty()) {
            let lsp = self.to_lsp(d);
            let matches = if wanted.is_empty() {
                overlaps(lsp.range, range)
            } else {
                wanted.iter().any(|w| w.code == lsp.code && overlaps(w.range, lsp.range))
            };
            if !matches {
                continue;
            }
            for fix in &d.fixes {
                let edits = fix
                    .edits
                    .iter()
                    .map(|e| TextEdit { range: range_to_lsp(&self.rope, e.range), new_text: e.new_text.clone() })
                    .collect();
                let mut changes = std::collections::HashMap::new();
                changes.insert(uri.clone(), edits);
                actions.push(CodeAction {
                    title: fix.title.clone(),
                    kind: Some(CodeActionKind::QUICKFIX),
                    diagnostics: Some(vec![lsp.clone()]),
                    edit: Some(WorkspaceEdit { changes: Some(changes), ..Default::default() }),
                    is_preferred: Some(fix.preferred),
                    ..Default::default()
                });
            }
        }
        actions
    }
}

fn overlaps(a: tower_lsp_server::ls_types::Range, b: tower_lsp_server::ls_types::Range) -> bool {
    let key = |p: tower_lsp_server::ls_types::Position| (p.line, p.character);
    key(a.start) <= key(b.end) && key(b.start) <= key(a.end)
}
