//! Formate, Blöcke, Symbole, Drosselung und Robustheit.

mod fixtures;

use fixtures::{CRASH, GRADLE, TOMBSTONE};
use log_lsp::analyze;
use log_lsp::blocks::BlockKind;
use tower_lsp_server::ls_types::DiagnosticSeverity;

fn kinds(text: &str) -> Vec<(BlockKind, u32, u32)> {
    analyze(text).analysis.blocks.iter().map(|b| (b.kind, b.start, b.end)).collect()
}

#[test]
fn crash_is_one_symbol_and_one_diagnostic() {
    let r = analyze(CRASH);
    assert_eq!(r.symbols.len(), 1);
    assert_eq!(r.diagnostics.len(), 1);
    let d = &r.diagnostics[0];
    assert!(d.message.contains("java.lang.NullPointerException: boom"), "{}", d.message);
    assert!(d.message.contains("MainActivity.kt:42") && d.message.contains("com.example.app"));
    assert_eq!((d.range.start.line, d.range.end.line), (0, 8));
    let children = r.symbols[0].children.as_ref().unwrap();
    assert!(children[0].name.starts_with("Caused by: java.lang.NullPointerException"));
}

#[test]
fn logcat_formats_brief_time_tag_studio() {
    let brief = "E/AndroidRuntime( 4321): FATAL EXCEPTION: main\nE/AndroidRuntime( 4321): Process: com.example.app, PID: 4321\nE/AndroidRuntime( 4321): java.lang.IllegalStateException: x\nE/AndroidRuntime( 4321): \tat com.example.app.A.b(A.kt:3)\nI/Other( 99): noise\n";
    assert_eq!(kinds(brief), vec![(BlockKind::Crash, 0, 3)]);
    let time = "12-10 22:33:01.123 E/AndroidRuntime( 4321): FATAL EXCEPTION: main\n12-10 22:33:01.123 E/AndroidRuntime( 4321): \tat com.example.app.A.b(A.kt:3)\n";
    assert_eq!(kinds(time), vec![(BlockKind::Crash, 0, 1)]);
    let tag = "E/AndroidRuntime: FATAL EXCEPTION: main\nE/AndroidRuntime: java.lang.IllegalStateException: x\nE/AndroidRuntime: \tat com.example.app.A.b(A.kt:3)\n";
    assert_eq!(kinds(tag).len(), 1);
    let studio = "2026-12-10 22:33:01.123  4321-4350  AndroidRuntime  com.example.app  E  FATAL EXCEPTION: main\n2026-12-10 22:33:01.123  4321-4350  AndroidRuntime  com.example.app  E  \tat com.example.app.A.b(A.kt:3)\n";
    assert_eq!(kinds(studio), vec![(BlockKind::Crash, 0, 1)]);
}

#[test]
fn tombstone_anr_and_gradle() {
    let r = analyze(TOMBSTONE);
    assert_eq!(r.analysis.blocks.len(), 1);
    let d = &r.diagnostics[0];
    assert!(d.message.contains("SIGSEGV (SEGV_MAPERR)") && d.message.contains("com.example.app"), "{}", d.message);

    let anr = "\
12-10 22:33:05.000  1000  1100 E ActivityManager: ANR in com.example.app (com.example.app/.MainActivity)
12-10 22:33:05.000  1000  1100 E ActivityManager: PID: 4321
12-10 22:33:05.000  1000  1100 E ActivityManager: Reason: Input dispatching timed out
12-10 22:33:05.000  1000  1100 I Other: x
";
    let r = analyze(anr);
    assert_eq!(r.analysis.blocks[0].kind, BlockKind::Anr);
    assert!(r.diagnostics[0].message.contains("Reason: Input dispatching timed out"));

    let r = analyze(GRADLE);
    let k: Vec<_> = r.analysis.blocks.iter().map(|b| b.kind).collect();
    assert_eq!(k, vec![BlockKind::TaskFailed, BlockKind::BuildError, BlockKind::BuildError, BlockKind::BuildFailure]);
    // Fehler als Kinder des Task-Symbols
    assert_eq!(r.symbols.len(), 2);
    assert_eq!(r.symbols[0].children.as_ref().unwrap().len(), 2);
    // TaskFailed mit eigenen Fehlern → keine extra Diagnose
    assert_eq!(r.diagnostics.len(), 3);
    assert!(r.diagnostics.iter().all(|d| d.severity == Some(DiagnosticSeverity::ERROR)));
}

#[test]
fn diagnostics_are_throttled_with_hint() {
    // 1000 verschiedene Crashes (verschiedene App-Frames → keine Aggregation)
    let mut t = String::new();
    for i in 0..1000 {
        t.push_str(&format!(
            "FATAL EXCEPTION: main\nProcess: com.example.app, PID: {p}\njava.lang.IllegalStateException: {i}\n\tat com.example.app.S{i}.f(S{i}.kt:{i})\nnoise\n",
            p = i + 1
        ));
    }
    let r = analyze(&t);
    assert_eq!(r.analysis.blocks.len(), 1000);
    assert_eq!(r.diagnostics.len(), 250);
    assert!(r.diagnostics[0].message.contains("751 weitere Fehlerblöcke ausgeblendet"), "{}", r.diagnostics[0].message);
    assert_eq!(r.symbols.len(), 1000);
}

#[test]
fn identical_crashes_are_aggregated() {
    let t = CRASH.repeat(400);
    let r = analyze(&t);
    assert_eq!(r.analysis.blocks.len(), 400);
    assert_eq!(r.diagnostics.len(), 1);
    assert!(r.diagnostics[0].message.starts_with("400× "));
    assert_eq!(r.diagnostics[0].related_information.as_ref().unwrap().len(), 20);
}

#[test]
fn robustness_crlf_truncated_garbage_long_lines() {
    let crlf = CRASH.replace('\n', "\r\n");
    let r = analyze(&crlf);
    assert_eq!(r.analysis.blocks.len(), 1);
    assert_eq!(r.analysis.blocks[0].frame_text.as_deref(), Some("MainActivity.kt:42"));

    // abgeschnittener Block am Dateiende (ohne Zeilenumbruch)
    let cut = "FATAL EXCEPTION: main\nProcess: com.example.app, PID: 1\njava.lang.Error\n\tat com.example.app.A.b(A.kt";
    let r = analyze(cut);
    assert_eq!(r.analysis.blocks.len(), 1);
    assert_eq!(r.analysis.blocks[0].end, 3);

    // ungültiges UTF-8 kommt vom Client als U+FFFD
    let garbage = format!("\u{FFFD}\u{FFFD}\0\x01 FATAL EXCEPTION\n{}\n", "\u{FFFD}".repeat(1000));
    let _ = analyze(&garbage);

    // > 1 MB in einer Zeile, ohne Quadratik
    let long = format!("12-10 22:33:01.123  1  2 I Tag: {}\n{CRASH}", "at (".repeat(300_000));
    let start = std::time::Instant::now();
    let r = analyze(&long);
    assert_eq!(r.analysis.blocks.len(), 1);
    assert!(start.elapsed().as_secs() < 5);
}
