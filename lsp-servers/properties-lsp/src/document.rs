//! Ein geöffnetes Dokument: Rope für inkrementelle Edits, Parse, Profil und berechnete Diagnosen.

use ropey::Rope;
use tower_lsp_server::ls_types::{
    Diagnostic, DiagnosticRelatedInformation, DiagnosticSeverity, DiagnosticTag, Location, NumberOrString,
    TextDocumentContentChangeEvent, Uri,
};

use crate::check;
use crate::issue::{Issue, Severity};
use crate::line_index;
use crate::parser::{Parse, parse};
use crate::profile::{Context, Profile};

pub const SOURCE: &str = "properties";

#[derive(Debug, Clone)]
pub struct Document {
    pub rope: Rope,
    pub text: String,
    pub version: i32,
    pub profile: Profile,
    pub ctx: Context,
    pub parse: Parse,
    pub issues: Vec<Issue>,
}

impl Document {
    pub fn new(text: &str, version: i32, profile: Profile, ctx: Context) -> Self {
        let parse = parse(text);
        let issues = check::analyze(text, &parse, profile, ctx);
        Self { rope: Rope::from_str(text), text: text.to_owned(), version, profile, ctx, parse, issues }
    }

    /// Wendet Änderungen an (Range → `rope.remove`/`insert`, sonst Volltext) und parst neu.
    pub fn apply_changes(&mut self, version: i32, changes: Vec<TextDocumentContentChangeEvent>) {
        for change in changes {
            match change.range {
                Some(range) => {
                    let start = line_index::char_index(&self.rope, range.start);
                    let end = line_index::char_index(&self.rope, range.end).max(start);
                    self.rope.remove(start..end);
                    self.rope.insert(start, &change.text);
                }
                None => self.rope = Rope::from_str(&change.text),
            }
        }
        self.version = version;
        self.text = self.rope.to_string();
        self.parse = parse(&self.text);
        self.issues = check::analyze(&self.text, &self.parse, self.profile, self.ctx);
    }

    pub fn to_lsp(&self, uri: &Uri, issue: &Issue) -> Diagnostic {
        let mut tags = Vec::new();
        if issue.deprecated {
            tags.push(DiagnosticTag::DEPRECATED);
        }
        if issue.unnecessary {
            tags.push(DiagnosticTag::UNNECESSARY);
        }
        Diagnostic {
            range: line_index::range(&self.rope, &issue.range),
            severity: Some(match issue.severity {
                Severity::Error => DiagnosticSeverity::ERROR,
                Severity::Warning => DiagnosticSeverity::WARNING,
                Severity::Information => DiagnosticSeverity::INFORMATION,
                Severity::Hint => DiagnosticSeverity::HINT,
            }),
            code: Some(NumberOrString::String(issue.code.to_owned())),
            source: Some(SOURCE.to_owned()),
            message: issue.message.clone(),
            related_information: issue.related.as_ref().map(|(range, message)| {
                vec![DiagnosticRelatedInformation {
                    location: Location { uri: uri.clone(), range: line_index::range(&self.rope, range) },
                    message: message.clone(),
                }]
            }),
            tags: (!tags.is_empty()).then_some(tags),
            ..Default::default()
        }
    }

    pub fn diagnostics(&self, uri: &Uri) -> Vec<Diagnostic> {
        self.issues.iter().map(|i| self.to_lsp(uri, i)).collect()
    }
}
