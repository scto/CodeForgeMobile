//! Umbenennen: nur eigene Namen, gültige Bezeichner, alle Vorkommen.

use aidl_lsp::features::{ident_ranges, is_valid_identifier, rename_target};
use aidl_lsp::parse;
use rowan::TextSize;

const SRC: &str = "package com.example;\nimport com.example.Bar;\ninterface IFoo {\n    void send(in Bar bar, String name);\n    Bar get();\n}\n";

#[test]
fn user_names_can_be_renamed() {
    let root = parse(SRC).syntax();
    let offset = TextSize::from(SRC.find("Bar bar").unwrap() as u32);
    let (name, _) = rename_target(&root, offset).expect("Bar is renameable");
    assert_eq!(name, "Bar");
    assert_eq!(ident_ranges(&root, "Bar").len(), 3);
}

#[test]
fn builtins_are_not_renamed() {
    let root = parse(SRC).syntax();
    let offset = TextSize::from(SRC.find("String").unwrap() as u32);
    assert!(rename_target(&root, offset).is_none());
}

#[test]
fn new_names_are_checked() {
    assert!(is_valid_identifier("Baz_2"));
    assert!(!is_valid_identifier("2Baz"));
    assert!(!is_valid_identifier("in"));
    assert!(!is_valid_identifier("String"));
    assert!(!is_valid_identifier("a-b"));
}
