//! Performance-Budget: Indexierung + Blöcke + Diagnosen + Symbole + Folding für 50 000 Zeilen.
//! Maßgeblich: `cargo test --release --test perf_50k -- --nocapture` < 100 ms.

mod fixtures;

use log_lsp::analyze;

#[test]
fn perf_50k_lines_under_100ms() {
    let text = fixtures::synthetic_log(50_000, 0xC0FFEE);
    let _ = analyze(&text); // Warm-up (LazyLock, Allokator)
    let start = std::time::Instant::now();
    let a = analyze(&text);
    let elapsed = start.elapsed();
    eprintln!(
        "perf_50k: {} Zeilen, {} Blöcke, {} Diagnosen, {} Symbole, {} Folding-Ranges in {elapsed:?}",
        a.analysis.index.line_count(),
        a.analysis.blocks.len(),
        a.diagnostics.len(),
        a.symbols.len(),
        a.folding.len()
    );
    assert!(a.analysis.index.line_count() >= 50_000);
    assert!(a.diagnostics.len() <= 250, "Diagnosen nicht gedrosselt: {}", a.diagnostics.len());
    assert!(a.symbols.len() >= 300);
    let budget = if cfg!(debug_assertions) { 1_000 } else { 100 };
    assert!(elapsed.as_millis() < budget, "50k Zeilen: {elapsed:?} (Budget {budget} ms)");
}

#[test]
fn line_index_memory_under_1mb() {
    let text = fixtures::synthetic_log(50_000, 7);
    let a = analyze(&text);
    let bytes = a.analysis.index.heap_bytes();
    eprintln!("LineIndex für {} Zeilen: {bytes} Bytes", a.analysis.index.line_count());
    assert!(bytes < 1_000_000, "LineIndex {bytes} Bytes");
}
