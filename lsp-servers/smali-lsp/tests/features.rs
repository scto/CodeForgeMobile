//! Hover, Label-Rename und Go-to-Definition auf Modell-/Feature-Ebene.

use rowan::TextSize;
use smali_lsp::document::Document;
use smali_lsp::features::definition::{self, Target};
use smali_lsp::features::{hover, rename};
use smali_lsp::index::WorkspaceIndex;
use tower_lsp_server::ls_types::Uri;

const FOO: &str = r#".class public Lcom/example/Foo;
.super Ljava/lang/Object;

.field private bar:Lcom/example/Bar;
.field private count:I

.method public run(IJ)V
    .locals 2
    .param p1, "index"
    iget-object v0, p0, Lcom/example/Foo;->bar:Lcom/example/Bar;
    invoke-virtual {v0, p1, p2, p3}, Lcom/example/Bar;->compute(IJ)[Ljava/lang/String;
    move-result-object v1
    if-eqz p1, :a
    goto :a
    :a
    return-void
.end method

.method public other()V
    .locals 0
    goto :a
    :a
    return-void
.end method
"#;

const BAR: &str = r#".class public Lcom/example/Bar;
.super Ljava/lang/Object;

.field public total:J

.method public compute(IJ)[Ljava/lang/String;
    .registers 5
    const/4 v0, 0x0
    return-object v0
.end method

.method public static make()Lcom/example/Bar$Inner;
    .registers 1
    const/4 v0, 0x0
    return-object v0
.end method
"#;

fn at(text: &str, needle: &str, delta: usize) -> TextSize {
    TextSize::from((text.find(needle).unwrap_or_else(|| panic!("{needle} fehlt")) + delta) as u32)
}

fn nth(text: &str, needle: &str, n: usize) -> usize {
    text.match_indices(needle).nth(n).unwrap_or_else(|| panic!("{needle} #{n} fehlt")).0
}

fn uri(path: &str) -> Uri {
    path.parse().unwrap()
}

fn index_with_bar() -> WorkspaceIndex {
    let ix = WorkspaceIndex::new();
    let bar = Document::new(BAR, 1);
    ix.update_from_model(&uri("file:///ws/smali/com/example/Bar.smali"), &bar.model, &bar.rope);
    ix
}

#[test]
fn hover_opcode_shows_format_and_widths() {
    let doc = Document::new(FOO, 1);
    let h = hover::hover(&doc, at(FOO, "iget-object", 2), None).unwrap();
    assert!(h.markdown.contains("`iget-object`"), "{}", h.markdown);
    assert!(h.markdown.contains("Format `22c`"));
    assert!(h.markdown.contains("A: 4 Bit"));
    assert!(h.markdown.contains("vA, vB"));

    let h = hover::hover(&doc, at(FOO, "invoke-virtual", 3), None).unwrap();
    assert!(h.markdown.contains("Format `35c`"));
    assert!(h.markdown.contains("/range"));
}

#[test]
fn hover_member_reference_translates_descriptor() {
    let doc = Document::new(FOO, 1);
    let ix = index_with_bar();
    let h = hover::hover(&doc, at(FOO, "->compute", 4), Some(&ix)).unwrap();
    assert!(h.markdown.contains("String[] com.example.Bar.compute(int, long)"), "{}", h.markdown);
    assert!(h.markdown.contains("Bar.smali"), "Definitionsort fehlt: {}", h.markdown);

    let h = hover::hover(&doc, at(FOO, "->bar:", 3), None).unwrap();
    assert!(h.markdown.contains("Bar com.example.Foo.bar"), "{}", h.markdown);
}

#[test]
fn hover_descriptors() {
    let doc = Document::new(FOO, 1);
    let ix = index_with_bar();
    // Owner einer Member-Referenz → Klassen-Hover mit Definitionsort
    let p = nth(FOO, "Lcom/example/Bar;->compute", 0) + 3;
    let h = hover::hover(&doc, TextSize::from(p as u32), Some(&ix)).unwrap();
    assert!(h.markdown.contains("com.example.Bar"), "{}", h.markdown);
    assert!(h.markdown.contains("Definiert in `Bar.smali`, Zeile 1"), "{}", h.markdown);
    // Rückgabetyp-Array
    let h = hover::hover(&doc, at(FOO, "[Ljava/lang/String;", 3), None).unwrap();
    assert!(h.markdown.contains("java.lang.String[]"), "{}", h.markdown);
    // Element in Parameterliste: J
    let h = hover::hover(&doc, at(FOO, "(IJ)[L", 2), None).unwrap();
    assert!(h.markdown.contains("long") && h.markdown.contains("Registerpaar"), "{}", h.markdown);
    // Inner Class
    let bar = Document::new(BAR, 1);
    let h = hover::hover(&bar, at(BAR, "Lcom/example/Bar$Inner;", 2), None).unwrap();
    assert!(h.markdown.contains("com.example.Bar.Inner"), "{}", h.markdown);
}

#[test]
fn hover_registers_and_locals() {
    let doc = Document::new(FOO, 1);
    // .locals 2, nicht statisch, (IJ): ins = 4, p1 = v3
    let h = hover::hover(&doc, at(FOO, "p1, :a", 0), None).unwrap();
    assert!(h.markdown.contains("`p1` = `v3`"), "{}", h.markdown);
    assert!(h.markdown.contains("`index`"), "{}", h.markdown);
    let h = hover::hover(&doc, at(FOO, "p3}", 0), None).unwrap();
    assert!(h.markdown.contains("zweite Hälfte"), "{}", h.markdown);
    let h = hover::hover(&doc, at(FOO, "p0, L", 0), None).unwrap();
    assert!(h.markdown.contains("this"), "{}", h.markdown);
    let h = hover::hover(&doc, at(FOO, ".locals 2", 2), None).unwrap();
    assert!(h.markdown.contains("total = 2 + ins 4 = **6**"), "{}", h.markdown);
}

#[test]
fn rename_label_is_method_local() {
    let doc = Document::new(FOO, 1);
    let first_use = nth(FOO, ":a", 0) + 1;
    let prep = rename::prepare(&doc, TextSize::from(first_use as u32)).unwrap();
    assert_eq!(prep.name, "a");
    let ranges = rename::rename(&doc, TextSize::from(first_use as u32), "done").unwrap();
    // if-eqz, goto, Definition in run(); nicht die drei in other()
    assert_eq!(ranges.len(), 3);
    let other_start = FOO.find(".method public other").unwrap();
    assert!(ranges.iter().all(|r| usize::from(r.end()) < other_start));
    for r in &ranges {
        assert_eq!(&FOO[usize::from(r.start())..usize::from(r.end())], "a");
    }
    // In other() umbenennen → nur dort
    let in_other = nth(FOO, ":a", 3) + 1;
    let ranges = rename::rename(&doc, TextSize::from(in_other as u32), "b").unwrap();
    assert_eq!(ranges.len(), 2);
    assert!(ranges.iter().all(|r| usize::from(r.start()) > other_start));
}

#[test]
fn rename_rejects_invalid_and_non_labels() {
    let src = ".class LA;\n.super Ljava/lang/Object;\n.method a()V\n.locals 0\ngoto :x\n:x\n:y\nreturn-void\n.end method\n";
    let doc = Document::new(src, 1);
    let off = TextSize::from((src.find(":x").unwrap() + 1) as u32);
    assert!(rename::rename(&doc, off, "bad name").is_err());
    assert!(rename::rename(&doc, off, "y").unwrap_err().contains("existiert"));
    assert_eq!(rename::rename(&doc, off, ":ok_1").unwrap().len(), 2);
    assert!(rename::prepare(&doc, at(src, "return-void", 1)).is_none());
}

#[test]
fn definition_class_across_workspace() {
    let doc = Document::new(FOO, 1);
    let ix = index_with_bar();
    let foo_uri = uri("file:///ws/smali/com/example/Foo.smali");
    let off = at(FOO, "Lcom/example/Bar;\n.field private count", 4);
    let t = definition::target_at(&doc, off).unwrap();
    assert_eq!(t, Target::Class("Lcom/example/Bar;".into()));
    let loc = definition::resolve(&doc, &foo_uri, &t, &ix).unwrap();
    assert!(loc.uri.as_str().ends_with("Bar.smali"));
    assert_eq!(loc.range.start.line, 0);
    assert_eq!(loc.range.start.character, 14); // `.class public ` → Deskriptor

    // Klassenanteil eines Arrays und Typ in einer Parameterliste
    let src = ".class LA;\n.super Ljava/lang/Object;\n.method a([Lcom/example/Bar;)V\n.locals 0\nreturn-void\n.end method\n";
    let a = Document::new(src, 1);
    let t = definition::target_at(&a, at(src, "Lcom/example/Bar;)", 3)).unwrap();
    assert_eq!(t, Target::Class("Lcom/example/Bar;".into()));

    // eigene Klasse ohne Index
    let t = definition::target_at(&doc, at(FOO, "Lcom/example/Foo;->bar", 2)).unwrap();
    let loc = definition::resolve(&doc, &foo_uri, &t, &WorkspaceIndex::new()).unwrap();
    assert_eq!(loc.uri, foo_uri);
    assert_eq!(loc.range.start.line, 0);

    // unbekannte Klasse → None
    let t = Target::Class("Lcom/unknown/X;".into());
    assert!(definition::resolve(&doc, &foo_uri, &t, &ix).is_none());
}

#[test]
fn definition_members_and_labels() {
    let doc = Document::new(FOO, 1);
    let ix = index_with_bar();
    let foo_uri = uri("file:///ws/smali/com/example/Foo.smali");
    let t = definition::target_at(&doc, at(FOO, "->compute", 3)).unwrap();
    let loc = definition::resolve(&doc, &foo_uri, &t, &ix).unwrap();
    assert!(loc.uri.as_str().ends_with("Bar.smali"));
    assert_eq!(loc.range.start.line, 5);

    let t = definition::target_at(&doc, at(FOO, "->bar:", 3)).unwrap();
    let loc = definition::resolve(&doc, &foo_uri, &t, &ix).unwrap();
    assert_eq!(loc.uri, foo_uri);
    assert_eq!(loc.range.start.line, 3);

    // Label → Definition in derselben Methode (nicht in other())
    let in_other = nth(FOO, ":a", 3) + 1;
    let t = definition::target_at(&doc, TextSize::from(in_other as u32)).unwrap();
    let Target::Local(r) = t else { panic!("kein Label-Ziel") };
    assert_eq!(usize::from(r.start()), nth(FOO, ":a", 4));
}

#[test]
fn index_prefers_open_documents_and_class_line() {
    let ix = WorkspaceIndex::new();
    let disk_uri = uri("file:///ws/smali/com/example/Renamed.smali");
    // Klassenname aus der .class-Zeile, nicht aus dem Pfad
    ix.update_from_disk(&disk_uri, BAR);
    assert_eq!(ix.get("Lcom/example/Bar;").unwrap().uri, disk_uri);

    let open_uri = uri("file:///ws/smali/com/example/Bar.smali");
    ix.set_open(&open_uri, true);
    let doc = Document::new(BAR, 1);
    ix.update_from_model(&open_uri, &doc.model, &doc.rope);
    // erneuter Disk-Scan überschreibt das offene Dokument nicht
    ix.update_from_disk(&disk_uri, BAR);
    assert_eq!(ix.get("Lcom/example/Bar;").unwrap().uri, open_uri);
    ix.remove_file(&open_uri);
    assert!(ix.get("Lcom/example/Bar;").is_none());
}
