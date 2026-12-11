//! Protocol-independent diagnostics and fixes (byte ranges into the source).

use crate::syntax::TextRange;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Severity {
    Error,
    Warning,
    Hint,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Edit {
    pub range: TextRange,
    pub new_text: String,
}

impl Edit {
    pub fn insert(at: crate::syntax::TextSize, text: impl Into<String>) -> Self {
        Self { range: TextRange::empty(at), new_text: text.into() }
    }

    pub fn replace(range: TextRange, text: impl Into<String>) -> Self {
        Self { range, new_text: text.into() }
    }

    pub fn delete(range: TextRange) -> Self {
        Self { range, new_text: String::new() }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Fix {
    pub title: String,
    pub edits: Vec<Edit>,
    pub preferred: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Diag {
    pub range: TextRange,
    pub severity: Severity,
    /// Stable rule code, e.g. `aidl::missing-direction`.
    pub code: &'static str,
    pub message: String,
    pub fixes: Vec<Fix>,
}

pub mod codes {
    pub const SYNTAX: &str = "aidl::syntax";
    pub const MISSING_DIRECTION: &str = "aidl::missing-direction";
    pub const INVALID_DIRECTION: &str = "aidl::invalid-direction";
    pub const DIRECTION_NOT_ALLOWED: &str = "aidl::direction-not-allowed";
    pub const VOID_PARAM: &str = "aidl::void-param";
    pub const ONEWAY_RETURN: &str = "aidl::oneway-return";
    pub const ONEWAY_OUT_PARAM: &str = "aidl::oneway-out-param";
    pub const REDUNDANT_ONEWAY: &str = "aidl::redundant-oneway";
}

/// Applies non-overlapping edits to `src` (used by tests and for previews).
pub fn apply_edits(src: &str, edits: &[Edit]) -> String {
    let mut sorted: Vec<&Edit> = edits.iter().collect();
    sorted.sort_by_key(|e| std::cmp::Reverse(e.range.start()));
    let mut out = src.to_string();
    for e in sorted {
        out.replace_range(std::ops::Range::<usize>::from(e.range), &e.new_text);
    }
    out
}
