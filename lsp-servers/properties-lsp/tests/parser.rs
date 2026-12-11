//! Parser- und Dekodierungsfälle nach `java.util.Properties` (Referenz §1–§5).

use properties_lsp::check::analyze;
use properties_lsp::parser::parse;
use properties_lsp::profile::{Context, Profile};

fn pairs(src: &str) -> Vec<(String, String)> {
    parse(src).entries.iter().map(|e| (e.key().to_owned(), e.value().to_owned())).collect()
}

fn p(k: &str, v: &str) -> (String, String) {
    (k.to_owned(), v.to_owned())
}

fn codes(src: &str) -> Vec<&'static str> {
    let parse = parse(src);
    analyze(src, &parse, Profile::Generic, Context::default()).iter().map(|i| i.code).collect()
}

#[test]
fn separators() {
    for src in ["key=value", "key = value", "key:value", "key value", "key\t=\tvalue", "  key=value"] {
        assert_eq!(pairs(src), vec![p("key", "value")], "{src:?}");
    }
    assert_eq!(pairs("key = = value"), vec![p("key", "= value")]);
    assert_eq!(pairs("key="), vec![p("key", "")]);
    assert_eq!(pairs("=value"), vec![p("", "value")]);
    assert!(codes("=value").contains(&"empty-key"));
    assert_eq!(pairs("key=a  "), vec![p("key", "a  ")], "nachgestellter Leerraum bleibt erhalten");
}

#[test]
fn trap_table() {
    // Referenz §5, Fälle 1–19.
    assert_eq!(pairs("a\\=b=c"), vec![p("a=b", "c")]); // 1
    assert_eq!(pairs("a\\:b:c"), vec![p("a:b", "c")]); // 2
    assert_eq!(pairs("key\\ with\\ space = v"), vec![p("key with space", "v")]); // 3
    assert_eq!(pairs("k = v # x"), vec![p("k", "v # x")]); // 4
    assert_eq!(pairs("  # comment\n! comment\n"), vec![]); // 5
    assert_eq!(pairs("k=a\\\n   b\\\n   c"), vec![p("k", "abc")]); // 6
    assert_eq!(pairs("k=a\\\\\nb=c"), vec![p("k", "a\\"), p("b", "c")]); // 7
    assert_eq!(pairs("k=a\\\\\\\n b"), vec![p("k", "a\\b")]); // 8
    assert_eq!(pairs("k=\\u0041\\u00e4"), vec![p("k", "Aä")]); // 9
    assert_eq!(codes("k=\\u12G4"), vec!["malformed-unicode-escape"]); // 10
    assert_eq!(codes("k=\\u12"), vec!["malformed-unicode-escape"]); // 11
    assert_eq!(codes("k=\\u12\n"), vec!["malformed-unicode-escape"]); // 11 (Zeilenende)
    assert_eq!(pairs("k=C:\\Users\\me"), vec![p("k", "C:Usersme")]); // 12
    assert_eq!(codes("k=C:\\Users\\me"), vec!["useless-escape", "useless-escape"]); // 12
    assert_eq!(pairs("k=a\nk=b").last(), Some(&p("k", "b"))); // 13
    assert_eq!(codes("k=a\nk=b"), vec!["duplicate-key"]); // 13
    assert_eq!(pairs("k=a \\\n# x"), vec![p("k", "a # x")]); // 14
    assert_eq!(codes("k=a \\\n# x"), vec!["continuation-into-comment"]); // 14
    assert_eq!(codes("k=a\\"), vec!["dangling-continuation"]); // 15
    assert_eq!(pairs("key"), vec![p("key", "")]); // 16
    assert_eq!(pairs("k==v"), vec![p("k", "=v")]); // 17
    assert_eq!(pairs("k\tv"), vec![p("k", "v")]); // 18
    assert_eq!(pairs("\\#notcomment=1"), vec![p("#notcomment", "1")]); // 19
}

#[test]
fn malformed_escape_range_points_at_escape() {
    let src = "k=\\u12G4";
    let parse = parse(src);
    let issues = analyze(src, &parse, Profile::Generic, Context::default());
    assert_eq!(&src[issues[0].range.clone()], "\\u12G4");
}

#[test]
fn continuation_rules() {
    assert_eq!(pairs("ke\\\n  y=v"), vec![p("key", "v")], "Fortsetzung mitten im Key");
    assert_eq!(pairs("k=\\u00\\\n  41"), vec![p("k", "A")], "Escape über Zeilengrenze ist gültig");
    assert_eq!(codes("k=\\u00\\\n  41"), vec!["escape-spans-lines"]);
    assert_eq!(pairs("k=a\\\n   \nb=c"), vec![p("k", "a"), p("b", "c")], "Leerzeile beendet Fortsetzung");
    assert!(codes("k=a\\\n   \nb=c").contains(&"dangling-continuation"));
    assert_eq!(pairs("# c \\\nk=v"), vec![p("k", "v")], "Kommentar mit Backslash setzt nicht fort");
    assert_eq!(pairs("k=a\\\r\n b\rc=d"), vec![p("k", "ab"), p("c", "d")], "CRLF und CR");
    assert_eq!(pairs("k=\\U0041"), vec![p("k", "U0041")]);
    assert_eq!(pairs("a\\=b=1\na\\u003db=2").len(), 2);
    assert_eq!(codes("a\\=b=1\na\\u003db=2"), vec!["duplicate-key"], "Vergleich auf dekodiertem Key");
}

#[test]
fn lossless_roundtrip() {
    let samples = [
        "",
        "\n\n",
        "# c\n! d\r\nk=v\rk2 : v2\n",
        "k=a\\\n   b\\\n   c",
        "k=a\\\n\nx=y",
        "k=a\\",
        "  key\\ x \\\n  = \\\n  v\n",
        "=v\n\\u12G4=x\n😀=ä\n",
        "\u{feff}k=v\n",
    ];
    for src in samples {
        assert_eq!(parse(src).syntax().to_string(), src, "{src:?}");
    }
}

#[test]
fn every_prefix_parses_without_panic() {
    let src = "# Kopf\norg.gradle.jvmargs=-Xmx2g \\\n  -Dfile.encoding=UTF-8\nk\\u00\\\n 41=\\u12G4 😀\nsdk.dir=C:\\Users\\me\\\n";
    let mut cut = 0;
    while cut <= src.len() {
        if src.is_char_boundary(cut) {
            let prefix = &src[..cut];
            let parse = parse(prefix);
            assert_eq!(parse.syntax().to_string(), prefix);
            for profile in [Profile::Gradle, Profile::Local, Profile::Generic] {
                let _ = analyze(prefix, &parse, profile, Context { agp_major: Some(9) });
                for off in 0..=prefix.len() {
                    if prefix.is_char_boundary(off) {
                        let _ = properties_lsp::features::completion::complete(prefix, &parse, profile, off);
                    }
                }
            }
        }
        cut += 1;
    }
}
