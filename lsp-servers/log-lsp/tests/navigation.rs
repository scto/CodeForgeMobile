//! DocumentLinks und Go-to-Definition für Kotlin/Java-Stacktraces und Build-Pfade.

mod fixtures;

use std::str::FromStr;

use fixtures::{CRASH, GRADLE, TempWorkspace};
use log_lsp::Document;
use log_lsp::features::{definition, links};
use log_lsp::workspace::WorkspaceIndex;
use tower_lsp_server::ls_types::{GotoDefinitionResponse, Position, Uri};

fn doc_uri() -> Uri {
    Uri::from_str("file:///tmp/crash.log").unwrap()
}

fn line_of(text: &str, needle: &str) -> (u32, u32) {
    let (i, l) = text.lines().enumerate().find(|(_, l)| l.contains(needle)).unwrap();
    (i as u32, l.find(needle).unwrap() as u32)
}

#[test]
fn definition_maps_frame_to_workspace_file_zero_based() {
    let ws_dir = TempWorkspace::new("def");
    let ws = WorkspaceIndex::build(&[ws_dir.path().to_path_buf()]);
    let doc = Document::new(CRASH, 1);
    let (line, col) = line_of(CRASH, "MainActivity.kt:42");

    let resp = definition::compute(&doc, Position::new(line, col + 3), &ws).expect("Definition");
    let GotoDefinitionResponse::Scalar(loc) = resp else { panic!("ein Ziel erwartet: {resp:?}") };
    assert_eq!(loc.uri.to_file_path().unwrap().as_ref(), ws_dir.main_activity().as_path());
    assert_eq!((loc.range.start.line, loc.range.start.character), (41, 0));
}

#[test]
fn definition_ambiguous_prefers_package_path_else_all() {
    let ws_dir = TempWorkspace::new("amb");
    ws_dir.add("feature/src/main/java/com/other/MainActivity.kt");
    let ws = WorkspaceIndex::build(&[ws_dir.path().to_path_buf()]);
    let doc = Document::new(CRASH, 1);
    let (line, _) = line_of(CRASH, "MainActivity.kt:42");
    // Paket com.example.app passt nur zu einer Datei
    let resp = definition::compute(&doc, Position::new(line, 0), &ws).unwrap();
    assert!(matches!(resp, GotoDefinitionResponse::Scalar(_)));

    // Paket passt zu keiner → alle gleichnamigen Dateien
    let text = "\tat org.unknown.MainActivity.run(MainActivity.kt:7)\n";
    let resp = definition::compute(&Document::new(text, 1), Position::new(0, 5), &ws).unwrap();
    let GotoDefinitionResponse::Array(locs) = resp else { panic!("Array erwartet") };
    assert_eq!(locs.len(), 2);
    assert!(locs.iter().all(|l| l.range.start.line == 6));
}

#[test]
fn no_definition_for_framework_unknown_source_and_native() {
    let ws_dir = TempWorkspace::new("nolink");
    ws_dir.add("app/src/main/java/android/app/Activity.java");
    let ws = WorkspaceIndex::build(&[ws_dir.path().to_path_buf()]);
    let text = "\
\tat com.example.app.MainActivity$onCreate$1.invoke(Unknown Source:12)
\tat android.app.Activity.performCreate(Activity.java:8595)
\tat com.example.app.Native.call(Native Method)
\tat a.b.c(SourceFile:12)
";
    let doc = Document::new(text, 1);
    for l in 0..4 {
        assert!(definition::compute(&doc, Position::new(l, 6), &ws).is_none(), "Zeile {l}");
    }
    assert!(links::compute(&doc, &doc_uri(), &ws).is_empty());
}

#[test]
fn document_links_for_frames_and_kotlinc_paths() {
    let ws_dir = TempWorkspace::new("links");
    let ws = WorkspaceIndex::build(&[ws_dir.path().to_path_buf()]);
    let text = format!("{CRASH}{GRADLE}");
    let doc = Document::new(&text, 1);
    let ls = links::compute(&doc, &doc_uri(), &ws);
    // 1 App-Frame + 2 Kotlinc-Fehler (Pfad vom CI-Rechner, per Suffix aufgelöst)
    assert_eq!(ls.len(), 3, "{ls:#?}");

    let (line, col) = line_of(&text, "MainActivity.kt:42)");
    let frame = &ls[0];
    assert_eq!(frame.range.start.line, line);
    assert_eq!(frame.range.start.character, col);
    assert_eq!(frame.range.end.character, col + "MainActivity.kt:42".len() as u32);
    let target = frame.target.as_ref().unwrap().as_str().to_string();
    assert!(target.ends_with("/app/src/main/java/com/example/app/MainActivity.kt#L42"), "{target}");

    let t2 = ls[1].target.as_ref().unwrap().as_str().to_string();
    assert!(t2.ends_with("MainActivity.kt#L42,13"), "{t2}");

    // Definition auf dem e:-Pfad: :42:13 → (41, 12)
    let (eline, ecol) = line_of(&text, "file:///ci/work");
    let GotoDefinitionResponse::Scalar(loc) = definition::compute(&doc, Position::new(eline, ecol + 4), &ws).unwrap() else {
        panic!()
    };
    assert_eq!((loc.range.start.line, loc.range.start.character), (41, 12));
}

#[test]
fn many_links_are_resolved_lazily() {
    let ws_dir = TempWorkspace::new("lazy");
    let ws = WorkspaceIndex::build(&[ws_dir.path().to_path_buf()]);
    let text: String = (0..links::EAGER_LIMIT + 10)
        .map(|i| format!("\tat com.example.app.MainActivity.f{i}(MainActivity.kt:{})\n", i + 1))
        .collect();
    let doc = Document::new(&text, 1);
    let ls = links::compute(&doc, &doc_uri(), &ws);
    assert_eq!(ls.len(), links::EAGER_LIMIT + 10);
    assert!(ls.iter().all(|l| l.target.is_none() && l.data.is_some()));

    let (uri, line) = links::resolve_data(ls[4].data.as_ref().unwrap()).unwrap();
    assert_eq!(uri.as_str(), doc_uri().as_str());
    let target = links::resolve_link(&doc, line, &ws).unwrap();
    assert!(target.as_str().ends_with("MainActivity.kt#L5"), "{}", target.as_str());
}
