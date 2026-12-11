//! Interne Diagnose-Darstellung auf Byte-Offsets; Umrechnung in LSP-Typen erst am Rand.

use std::ops::Range;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Severity {
    Error,
    Warning,
    Information,
    Hint,
}

/// Ein Text-Edit auf Byte-Offsets der aktuellen Dokumentversion.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Edit {
    pub range: Range<usize>,
    pub new_text: String,
}

impl Edit {
    pub fn new(range: Range<usize>, new_text: impl Into<String>) -> Self {
        Self { range, new_text: new_text.into() }
    }
}

/// Ein Quick-Fix, der zu genau einer Diagnose gehört.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Fix {
    pub title: String,
    pub edits: Vec<Edit>,
    pub preferred: bool,
}

impl Fix {
    pub fn new(title: impl Into<String>, edits: Vec<Edit>, preferred: bool) -> Self {
        Self { title: title.into(), edits, preferred }
    }
}

#[derive(Debug, Clone)]
pub struct Issue {
    pub range: Range<usize>,
    pub severity: Severity,
    /// Stabiler Diagnose-Code (für Quick-Fixes, Tests und Clients).
    pub code: &'static str,
    pub message: String,
    pub deprecated: bool,
    /// Redundanter Eintrag (Editor blendet ihn aus).
    pub unnecessary: bool,
    /// Verweis auf eine andere Stelle im selben Dokument (z. B. Erstdefinition).
    pub related: Option<(Range<usize>, String)>,
    pub fixes: Vec<Fix>,
}

impl Issue {
    pub fn new(range: Range<usize>, severity: Severity, code: &'static str, message: impl Into<String>) -> Self {
        Self {
            range,
            severity,
            code,
            message: message.into(),
            deprecated: false,
            unnecessary: false,
            related: None,
            fixes: Vec::new(),
        }
    }

    pub fn deprecated(mut self) -> Self {
        self.deprecated = true;
        self
    }

    pub fn unnecessary(mut self) -> Self {
        self.unnecessary = true;
        self
    }

    pub fn related(mut self, range: Range<usize>, message: impl Into<String>) -> Self {
        self.related = Some((range, message.into()));
        self
    }

    pub fn fix(mut self, fix: Fix) -> Self {
        self.fixes.push(fix);
        self
    }
}

/// Wendet Edits (nicht überlappend, beliebige Reihenfolge) auf einen Text an – für Tests und Clients ohne LSP.
pub fn apply_edits(text: &str, edits: &[Edit]) -> String {
    let mut sorted: Vec<&Edit> = edits.iter().collect();
    sorted.sort_by_key(|e| std::cmp::Reverse(e.range.start));
    let mut out = text.to_owned();
    for e in sorted {
        out.replace_range(e.range.clone(), &e.new_text);
    }
    out
}
