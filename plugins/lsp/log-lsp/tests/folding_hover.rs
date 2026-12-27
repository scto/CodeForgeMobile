//! FoldingRanges (Stacktraces, Tombstone-Abschnitte, `> Task … FAILED`, Gradle-Abschnitte) und
//! Hover für NDK-Signale.

mod fixtures;

use fixtures::{CRASH, GRADLE, TOMBSTONE};
use log_lsp::features::hover;
use log_lsp::{Document, analyze};
use tower_lsp_server::ls_types::{FoldingRange, HoverContents, Position};

fn find(f: &[FoldingRange], start: u32) -> &FoldingRange {
    f.iter().find(|r| r.start_line == start).unwrap_or_else(|| panic!("keine Range ab Zeile {start}: {f:#?}"))
}

#[test]
fn folding_stacktraces() {
    let f = analyze(CRASH).folding;
    // ganzer Crash-Block 0..=8
    assert_eq!(find(&f, 0).end_line, 8);
    // Exception-Zeile (2) faltet die Frames 3–4
    let r = find(&f, 2);
    assert_eq!(r.end_line, 4);
    assert_eq!(r.collapsed_text.as_deref(), Some("2 Frames"));
    // Caused by (5) faltet 6–8 inkl. "... 12 more"
    let r = find(&f, 5);
    assert_eq!(r.end_line, 8);
    assert!(f.iter().all(|r| r.end_line > r.start_line));
    // Startzeilen eindeutig
    let mut starts: Vec<_> = f.iter().map(|r| r.start_line).collect();
    starts.dedup();
    assert_eq!(starts.len(), f.len());
}

#[test]
fn folding_raw_stacktrace_without_logcat() {
    let t = "\
java.lang.IllegalStateException: outer
\tat com.example.A.a(A.kt:1)
\tat com.example.B.b(B.kt:2)
Caused by: java.io.IOException: inner
\tat com.example.C.c(C.kt:3)
\t... 2 more
";
    let f = analyze(t).folding;
    assert_eq!(find(&f, 0).end_line, 2);
    assert_eq!(find(&f, 3).end_line, 5);
}

#[test]
fn folding_tombstone_sections() {
    let f = analyze(TOMBSTONE).folding;
    assert_eq!(find(&f, 0).end_line, 8);
    let bt = find(&f, 5); // backtrace: bis zum letzten #NN
    assert_eq!(bt.end_line, 8);
    assert_eq!(bt.collapsed_text.as_deref(), Some("backtrace:"));
}

#[test]
fn folding_gradle_task_failed_and_sections() {
    let f = analyze(GRADLE).folding;
    // > Task :app:compileDebugKotlin FAILED (Zeile 1) bis zum letzten e: (Zeile 3)
    let t = find(&f, 1);
    assert_eq!(t.end_line, 3);
    assert_eq!(t.collapsed_text.as_deref(), Some("> Task :app:compileDebugKotlin FAILED"));
    // FAILURE: … BUILD FAILED
    assert_eq!(find(&f, 5).end_line, 14);
    // * What went wrong: (7) bis vor * Try: ohne Leerzeile
    assert_eq!(find(&f, 7).end_line, 9);
    assert_eq!(find(&f, 11).end_line, 12);
}

#[test]
fn folding_buffer_sections() {
    let t = format!("--------- beginning of main\n{CRASH}--------- beginning of crash\n{TOMBSTONE}");
    let f = analyze(&t).folding;
    assert_eq!(find(&f, 0).end_line, 9);
    assert_eq!(find(&f, 10).end_line, 19);
}

fn hover_text(doc: &Document, line: u32, col: u32) -> String {
    let h = hover::compute(doc, Position::new(line, col)).expect("Hover");
    let HoverContents::Markup(m) = h.contents else { panic!("Markdown erwartet") };
    m.value
}

#[test]
fn hover_explains_sigsegv_and_segv_maperr() {
    let doc = Document::new(TOMBSTONE, 1);
    let line = TOMBSTONE.lines().nth(3).unwrap();
    let sig = line.find("SIGSEGV").unwrap() as u32;
    let v = hover_text(&doc, 3, sig + 1);
    assert!(v.contains("SIGSEGV (11)"), "{v}");
    assert!(v.contains("Ungültiger Speicherzugriff"));
    assert!(v.contains("SEGV_MAPERR"), "Code aus derselben Zeile fehlt: {v}");
    assert!(v.contains("ndk-stack"));

    let code = line.find("SEGV_MAPERR").unwrap() as u32;
    let v = hover_text(&doc, 3, code + 4);
    assert!(v.contains("Adresse nicht gemappt"), "{v}");
    assert!(v.contains("Null-Pointer-Dereferenz"), "fault addr 0x0 → Null: {v}");

    // irgendwo auf der Signalzeile → kombinierte Erklärung
    let v = hover_text(&doc, 3, line.find("signal").unwrap() as u32 + 1);
    assert!(v.contains("SIGSEGV") && v.contains("SEGV_MAPERR"));
}

#[test]
fn hover_other_signals_and_native_frames() {
    let t = "\
12-10 22:33:02.000  5555  5555 F libc    : Fatal signal 6 (SIGABRT), code -6 (SI_TKILL) in tid 4350 (RenderThread), pid 4321
signal 7 (SIGBUS), code 2 (BUS_ADRERR), fault addr 0x7f00001000
Abort message: 'JNI DETECTED ERROR IN APPLICATION'
      #00 pc 000000000004e8c0  /data/app/~~x/com.example.app-y/lib/arm64/libnative.so (crash+24)
12-10 22:33:02.000  1  1 I Foo     : nothing to see
";
    let doc = Document::new(t, 1);
    let l0 = t.lines().next().unwrap();
    let v = hover_text(&doc, 0, l0.find("SIGABRT").unwrap() as u32);
    assert!(v.contains("SIGABRT (6)") && v.contains("SI_TKILL") && v.contains("Abort message"), "{v}");
    let v = hover_text(&doc, 1, 0);
    assert!(v.contains("SIGBUS") && v.contains("BUS_ADRERR"), "{v}");
    let v = hover_text(&doc, 2, 3);
    assert!(v.contains("SIGABRT"));
    let v = hover_text(&doc, 3, 8);
    assert!(v.contains("App-eigene Bibliothek") && v.contains("ndk-stack"));
    assert!(hover::compute(&doc, Position::new(4, 40)).is_none());
}
