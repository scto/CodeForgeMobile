//! Workspace index against a Gradle-style fixture tree: types from other files
//! drive the direction rule and go-to-definition resolves imports.

use std::fs;

use aidl_lsp::ast::DeclKind;
use aidl_lsp::check::check;
use aidl_lsp::diag::codes;
use aidl_lsp::index::WorkspaceIndex;
use aidl_lsp::parse;
use aidl_lsp::server::qualified_name_at;
use aidl_lsp::syntax::TextSize;

#[test]
fn gradle_tree_is_indexed_and_used_by_checks() {
    let root = std::env::temp_dir().join(format!("aidl-lsp-index-{}", std::process::id()));
    let pkg = root.join("app/src/main/aidl/com/example");
    fs::create_dir_all(&pkg).expect("mkdir");
    fs::create_dir_all(root.join("app/build/generated/aidl/com/example")).expect("mkdir build");
    let ifoo = "package com.example;\nimport com.example.Bar;\ninterface IFoo { void a(Bar b); void l(out IListener l); }\n";
    fs::write(pkg.join("IFoo.aidl"), ifoo).expect("write");
    fs::write(pkg.join("Bar.aidl"), "package com.example;\nparcelable Bar { int a; }\n").expect("write");
    fs::write(pkg.join("IListener.aidl"), "package com.example;\ninterface IListener { void on(); }\n").expect("write");
    // generated copies under build/ must be ignored
    fs::write(root.join("app/build/generated/aidl/com/example/Bar.aidl"), "package com.example;\nenum Bar { A }\n")
        .expect("write");

    let index = WorkspaceIndex::new();
    assert_eq!(index.scan_root(&root), 3);
    let bar = index.get("com.example.Bar").expect("Bar indexed");
    assert_eq!(bar.kind, DeclKind::StructuredParcelable);
    assert!(bar.uri.as_str().ends_with("app/src/main/aidl/com/example/Bar.aidl"), "{}", bar.uri.as_str());
    assert_eq!((bar.range.start.line, bar.range.start.character), (1, 11));

    let p = parse(ifoo);
    let d = check(&p, &index);
    assert_eq!(d.iter().filter(|d| d.code == codes::MISSING_DIRECTION).count(), 1, "{d:#?}");
    // IListener (same package, interface) -> out is invalid
    assert_eq!(d.iter().filter(|d| d.code == codes::INVALID_DIRECTION).count(), 1, "{d:#?}");

    let import_offset = TextSize::from(ifoo.find("Bar;").expect("import") as u32 + 1);
    assert_eq!(qualified_name_at(p.syntax(), import_offset, &index).as_deref(), Some("com.example.Bar"));
    let use_offset = TextSize::from(ifoo.find("Bar b").expect("use") as u32);
    assert_eq!(qualified_name_at(p.syntax(), use_offset, &index).as_deref(), Some("com.example.Bar"));

    let _ = fs::remove_dir_all(&root);
}
