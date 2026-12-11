//! Language Server für Android-Logs: Logcat, Java/Kotlin-Stacktraces, NDK-Tombstones, ANR, Gradle.
//!
//! Zeilen-Index statt AST ([`index::LineIndex`]), Blöcke per Zustandsautomat ([`blocks::scan`]),
//! Features in [`features`].

pub mod blocks;
pub mod classify;
pub mod document;
pub mod features;
pub mod frames;
pub mod index;
pub mod server;
pub mod signals;
pub mod workspace;

use std::str::FromStr;

use tower_lsp_server::ls_types::{Diagnostic, DocumentSymbol, FoldingRange, Uri};

pub use document::{Analysis, Document};

/// Gesamtergebnis für Tests/Benchmarks: Indexierung + Blöcke + Diagnosen + Symbole + Folding.
pub struct Report {
    pub analysis: Analysis,
    pub diagnostics: Vec<Diagnostic>,
    pub symbols: Vec<DocumentSymbol>,
    pub folding: Vec<FoldingRange>,
}

/// Analysiert einen Text vollständig (ohne LSP-Transport).
pub fn analyze(text: &str) -> Report {
    let analysis = Analysis::build(text.as_bytes());
    let uri = Uri::from_str("file:///analyze.log").expect("statische URI");
    let diagnostics = features::diagnostics::compute(&analysis, &uri, features::diagnostics::MAX_DIAGNOSTICS);
    let symbols = features::symbols::compute(&analysis);
    let folding = features::folding::compute(&analysis);
    Report { analysis, diagnostics, symbols, folding }
}
