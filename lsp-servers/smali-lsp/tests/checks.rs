//! Diagnosen gegen die Testtabelle der Referenz (§9) und Robustheit des Parsers.

use smali_lsp::check::{Diag, check};
use smali_lsp::document::Document;

fn diags(body: &str, header: &str) -> Vec<Diag> {
    let src = format!(
        ".class public Lcom/example/T;\n.super Ljava/lang/Object;\n\n.method {header}\n{body}\n.end method\n"
    );
    let doc = Document::new(&src, 1);
    check(&doc.root(), &doc.errors, &doc.model)
}

fn codes(ds: &[Diag]) -> Vec<&'static str> {
    ds.iter().filter(|d| d.code != "unused-label").map(|d| d.code).collect()
}

#[test]
fn format_widths() {
    // 4: move-object v0, v18 → 12x
    let d = diags("    .registers 20\n    move-object v0, v18\n    return-void", "public a()V");
    assert_eq!(codes(&d), vec!["register-width"]);
    assert!(d[0].message.contains("move-object/from16"), "{}", d[0].message);
    // 5: /from16 ok
    let d = diags("    .registers 20\n    move-object/from16 v0, v18\n    return-void", "public a()V");
    assert!(codes(&d).is_empty(), "{d:?}");
    // 6: invoke-virtual {p0, p1} mit .locals 16
    let d = diags("    .locals 16\n    invoke-virtual {p0, p1}, Lcom/example/T;->b(I)V\n    return-void", "public a(I)V");
    assert_eq!(codes(&d), vec!["register-width", "register-width"]);
    assert!(d[0].message.contains("`p0` = `v16`"), "{}", d[0].message);
    // 7: /range ok
    let d = diags("    .locals 16\n    invoke-virtual/range {p0 .. p1}, Lcom/example/T;->b(I)V\n    return-void", "public a(I)V");
    assert!(codes(&d).is_empty(), "{d:?}");
    // 8: iget v0, p0 mit .locals 16 (22c)
    let d = diags("    .locals 16\n    iget v0, p0, Lcom/example/T;->f:I\n    return-void", "public a()V");
    assert_eq!(codes(&d), vec!["register-width"]);
    // 9/10: if-eq (22t) vs. if-eqz (21t)
    let d = diags("    .registers 201\n    if-eq v1, v17, :l\n    if-eqz v200, :l\n    :l\n    return-void", "public static a()V");
    assert_eq!(codes(&d), vec!["register-width"]);
}

#[test]
fn labels_catch_and_arity() {
    // 11: undefiniertes Label
    let d = diags("    .locals 0\n    goto :nope\n    return-void", "public a()V");
    assert_eq!(codes(&d), vec!["undefined-label"]);
    // doppelt
    let d = diags("    .locals 0\n    :x\n    :x\n    goto :x", "public a()V");
    assert_eq!(codes(&d), vec!["duplicate-label"]);
    // 13: .catch ohne Handler-Label
    let d = diags(
        "    .locals 0\n    :try_start_0\n    nop\n    :try_end_0\n    .catch Ljava/io/IOException; {:try_start_0 .. :try_end_0} :catch_0\n    return-void",
        "public a()V",
    );
    assert_eq!(codes(&d), vec!["catch-range"]);
    // 14/15: Wide-Arity
    let d = diags("    .locals 2\n    invoke-static {v0, v1}, LA;->f(J)V\n    return-void", "public static a()V");
    assert!(codes(&d).is_empty(), "{d:?}");
    let d = diags("    .locals 2\n    invoke-static {v0}, LA;->f(J)V\n    return-void", "public static a()V");
    assert_eq!(codes(&d), vec!["invoke-arity"]);
    // unbenutztes Label ist nur ein Hinweis
    let d = diags("    .locals 0\n    :unused\n    return-void", "public a()V");
    assert_eq!(d.len(), 1);
    assert_eq!(d[0].code, "unused-label");
}

#[test]
fn registers_opcodes_descriptors() {
    let d = diags("    move-object v0, v1\n    return-void", "public a()V");
    assert_eq!(codes(&d), vec!["missing-registers"]);
    let d = diags("    .registers 1\n    return-void", "public a(I)V");
    assert_eq!(codes(&d), vec!["too-few-registers"]);
    let d = diags("    .locals 1\n    const/4 v1, 0x0\n    return-void", "public static a()V");
    assert_eq!(codes(&d), vec!["register-out-of-range"]);
    let d = diags("    .locals 1\n    invoke-virtul {p0}, LA;->b()V\n    return-void", "public a()V");
    assert_eq!(codes(&d), vec!["unknown-opcode"]);
    assert!(d[0].message.contains("invoke-virtual"));
    let d = diags("    .locals 1\n    new-instance v0, Lfoo/Bar\n    return-void", "public a()V");
    assert_eq!(codes(&d), vec!["bad-descriptor"]);
    let d = diags("    .locals 0\n    return-void", "public a(V)V");
    assert_eq!(codes(&d), vec!["bad-descriptor"]);
    // abstrakte Methode ohne Code
    let d = diags("", "public abstract a()V");
    assert!(d.is_empty(), "{d:?}");
}

const SAMPLE: &str = r#".class public final Lcom/example/Sample;
.super Ljava/lang/Object;
.source "Sample.java"

# annotations
.annotation system Ldalvik/annotation/MemberClasses;
    value = {
        Lcom/example/Sample$Inner;
    }
.end annotation

.field private static final TAG:Ljava/lang/String; = "Sample"
.field private count:I

.method public constructor <init>()V
    .registers 1
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method

.method public sw(I)I
    .locals 2
    .param p1, "x"
    .annotation runtime Ljava/lang/Deprecated;
    .end annotation
    .line 10
    .local v0, "s":Ljava/lang/String;
    :try_start_0
    packed-switch p1, :pswitch_data_0
    const-wide/16 v0, 0x1
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0
    const/4 v0, -0x1
    return v0
    :pswitch_0
    const/4 v0, 0x1
    return v0
    :catchall_0
    move-exception v0
    throw v0
    :pswitch_data_0
    .packed-switch 0x0
        :pswitch_0
    .end packed-switch
.end method
"#;

#[test]
fn realistic_file_is_clean() {
    let doc = Document::new(SAMPLE, 1);
    let d = check(&doc.root(), &doc.errors, &doc.model);
    assert!(d.is_empty(), "{d:#?}");
    assert_eq!(doc.model.methods.len(), 2);
    assert_eq!(doc.model.fields.len(), 2);
}

#[test]
fn every_prefix_parses_without_panic_and_roundtrips() {
    for (i, _) in SAMPLE.char_indices() {
        let prefix = &SAMPLE[..i];
        let doc = Document::new(prefix, 1);
        assert_eq!(doc.root().to_string(), prefix);
        let _ = check(&doc.root(), &doc.errors, &doc.model);
    }
}

#[test]
fn incremental_edit_matches_full_parse() {
    use tower_lsp_server::ls_types::{Position, Range, TextDocumentContentChangeEvent};
    let mut doc = Document::new(SAMPLE, 1);
    doc.apply_changes(
        vec![TextDocumentContentChangeEvent {
            range: Some(Range::new(Position::new(28, 18), Position::new(28, 19))),
            range_length: None,
            text: "q".into(),
        }],
        2,
    );
    assert!(doc.text.contains("packed-switch q1"), "{}", doc.text.lines().nth(28).unwrap_or(""));
    assert_eq!(doc.version, 2);
    assert_eq!(doc.root().to_string(), doc.text);
}
