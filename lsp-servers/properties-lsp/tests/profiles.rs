//! Schema-Prüfung, Completion und Quick-Fixes für `gradle.properties` und `local.properties`.

use properties_lsp::check::analyze;
use properties_lsp::document::Document;
use properties_lsp::features::completion::{CandidateKind, complete};
use properties_lsp::issue::{Issue, Severity, apply_edits};
use properties_lsp::parser::parse;
use properties_lsp::profile::{Context, Profile, agp_from_version_catalog};
use tower_lsp_server::ls_types::{DiagnosticTag, Position};

const AGP9: Context = Context { agp_major: Some(9) };
const AGP_UNKNOWN: Context = Context { agp_major: None };

fn issues(profile: Profile, ctx: Context, src: &str) -> Vec<Issue> {
    analyze(src, &parse(src), profile, ctx)
}

fn codes(profile: Profile, ctx: Context, src: &str) -> Vec<&'static str> {
    issues(profile, ctx, src).iter().map(|i| i.code).collect()
}

fn find<'a>(list: &'a [Issue], code: &str) -> &'a Issue {
    list.iter().find(|i| i.code == code).unwrap_or_else(|| panic!("{code} fehlt in {list:#?}"))
}

/// Wendet den bevorzugten Fix der ersten Diagnose mit `code` an.
fn apply_preferred(profile: Profile, ctx: Context, src: &str, code: &str) -> String {
    let list = issues(profile, ctx, src);
    let issue = find(&list, code);
    let preferred: Vec<_> = issue.fixes.iter().filter(|f| f.preferred).collect();
    assert_eq!(preferred.len(), 1, "genau ein bevorzugter Fix für {code}: {:#?}", issue.fixes);
    apply_edits(src, &preferred[0].edits)
}

fn apply_fix(profile: Profile, ctx: Context, src: &str, code: &str, title_part: &str) -> String {
    let list = issues(profile, ctx, src);
    let fix = find(&list, code)
        .fixes
        .iter()
        .find(|f| f.title.contains(title_part))
        .unwrap_or_else(|| panic!("Fix '{title_part}' fehlt"));
    apply_edits(src, &fix.edits)
}

// ---------- gradle.properties: Schema ----------

const VALID_GRADLE: &str = "\
# Project-wide Gradle settings
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
org.gradle.parallel=true
org.gradle.caching=true
org.gradle.configuration-cache=true
org.gradle.workers.max=4
org.gradle.console=plain
android.enableR8.fullMode=true
kotlin.code.style=official
my.own.property=anything goes
";

#[test]
fn valid_gradle_file_has_no_diagnostics() {
    assert!(issues(Profile::Gradle, AGP9, VALID_GRADLE).is_empty());
    assert!(issues(Profile::Gradle, AGP_UNKNOWN, VALID_GRADLE).is_empty());
}

#[test]
fn gradle_invalid_bool_and_fix() {
    let src = "org.gradle.parallel=yes\n";
    let list = issues(Profile::Gradle, AGP9, src);
    let issue = find(&list, "invalid-value");
    assert_eq!(issue.severity, Severity::Error);
    assert_eq!(&src[issue.range.clone()], "yes");
    let fixed = apply_preferred(Profile::Gradle, AGP9, src, "invalid-value");
    assert_eq!(fixed, "org.gradle.parallel=true\n");
    assert!(issues(Profile::Gradle, AGP9, &fixed).is_empty());
    assert_eq!(apply_preferred(Profile::Gradle, AGP9, "org.gradle.caching=off\n", "invalid-value"), "org.gradle.caching=false\n");
    // Ohne Trenner wird `=` mit eingefügt.
    assert_eq!(apply_preferred(Profile::Gradle, AGP9, "org.gradle.daemon\n", "invalid-value"), "org.gradle.daemon=true\n");
}

#[test]
fn gradle_invalid_int_and_enum() {
    let fixed = apply_preferred(Profile::Gradle, AGP9, "org.gradle.workers.max=-1\n", "invalid-value");
    assert_eq!(fixed, "org.gradle.workers.max=1\n");
    assert_eq!(codes(Profile::Gradle, AGP9, "org.gradle.workers.max=viele\n"), vec!["invalid-value"]);

    let fixed = apply_preferred(Profile::Gradle, AGP9, "org.gradle.console=PLAIN\n", "invalid-value");
    assert_eq!(fixed, "org.gradle.console=plain\n", "Groß-/Kleinschreibung korrigieren");
    let fixed = apply_preferred(Profile::Gradle, AGP9, "org.gradle.console=fancy\n", "invalid-value");
    assert_eq!(fixed, "org.gradle.console=auto\n", "Default bevorzugt");
}

#[test]
fn gradle_deprecated_key_with_replacement() {
    let src = "org.gradle.unsafe.configuration-cache=true\n";
    let list = issues(Profile::Gradle, AGP9, src);
    let issue = find(&list, "deprecated-key");
    assert!(issue.deprecated);
    assert_eq!(issue.severity, Severity::Warning);
    let fixed = apply_preferred(Profile::Gradle, AGP9, src, "deprecated-key");
    assert_eq!(fixed, "org.gradle.configuration-cache=true\n");
    assert!(issues(Profile::Gradle, AGP9, &fixed).is_empty());
    assert_eq!(apply_fix(Profile::Gradle, AGP9, src, "deprecated-key", "Zeile entfernen"), "");
}

#[test]
fn gradle_removed_key_depends_on_agp() {
    let src = "a=1\nandroid.defaults.buildfeatures.aidl=true\nb=2\n";
    let agp9 = issues(Profile::Gradle, AGP9, src);
    assert_eq!(find(&agp9, "removed-key").severity, Severity::Error);
    let unknown = issues(Profile::Gradle, AGP_UNKNOWN, src);
    assert_eq!(find(&unknown, "removed-key").severity, Severity::Warning);
    let agp8 = issues(Profile::Gradle, Context { agp_major: Some(8) }, src);
    assert_eq!(find(&agp8, "deprecated-key").severity, Severity::Warning);
    let fixed = apply_preferred(Profile::Gradle, AGP9, src, "removed-key");
    assert_eq!(fixed, "a=1\nb=2\n");
    assert_eq!(codes(Profile::Gradle, AGP_UNKNOWN, "android.enableR8=true\n"), vec!["removed-key"]);
    assert_eq!(find(&issues(Profile::Gradle, AGP_UNKNOWN, "android.enableR8=true\n"), "removed-key").severity, Severity::Error);
}

#[test]
fn gradle_value_rules() {
    // Redundant nur bei bekannter AGP-Version.
    let list = issues(Profile::Gradle, AGP9, "android.useAndroidX=true\n");
    assert!(find(&list, "redundant-default").unnecessary);
    assert!(issues(Profile::Gradle, AGP_UNKNOWN, "android.useAndroidX=true\n").is_empty());
    assert!(issues(Profile::Gradle, Context { agp_major: Some(8) }, "android.useAndroidX=true\n").is_empty());
    assert_eq!(apply_preferred(Profile::Gradle, AGP9, "android.useAndroidX=true\nx=1\n", "redundant-default"), "x=1\n");

    let list = issues(Profile::Gradle, AGP9, "android.newDsl=false\n");
    assert!(find(&list, "deprecated-value").deprecated);
    assert_eq!(codes(Profile::Gradle, AGP9, "android.enableJetifier=true\n"), vec!["discouraged-value"]);
    assert!(issues(Profile::Gradle, AGP9, "android.enableJetifier=false\n").is_empty());
}

#[test]
fn gradle_typo_suggestion() {
    let src = "org.gradle.paralel=true\n";
    let list = issues(Profile::Gradle, AGP9, src);
    let issue = find(&list, "unknown-key");
    assert!(issue.message.contains("org.gradle.parallel"));
    assert_eq!(apply_preferred(Profile::Gradle, AGP9, src, "unknown-key"), "org.gradle.parallel=true\n");
    assert_eq!(codes(Profile::Gradle, AGP9, "android.useandroidx=true\n"), vec!["unknown-key"]);
    // Offene Key-Menge: eigene Properties ohne Ähnlichkeit bleiben still.
    assert!(issues(Profile::Gradle, AGP9, "org.gradle.something.custom=1\nVERSION_NAME=1.0\n").is_empty());
}

#[test]
fn gradle_java_home_windows_path() {
    let src = "org.gradle.java.home=C:\\Program Files\\Java\\jdk-21\n";
    assert_eq!(codes(Profile::Gradle, AGP9, src), vec!["unescaped-windows-path"]);
}

#[test]
fn gradle_non_latin1_utf16_column() {
    // Referenz §5, Fall 20.
    let src = "ä=1\nk=😀\n";
    let doc = Document::new(src, 1, Profile::Gradle, AGP9);
    let issue = find(&doc.issues, "non-latin1");
    let uri = "file:///p/gradle.properties".parse().unwrap();
    let diag = doc.to_lsp(&uri, issue);
    assert_eq!((diag.range.start, diag.range.end), (Position::new(1, 2), Position::new(1, 4)));
    assert_eq!(apply_preferred(Profile::Gradle, AGP9, src, "non-latin1"), "ä=1\nk=\\uD83D\\uDE00\n");
    assert!(issues(Profile::Generic, AGP9, src).is_empty(), "nur Latin-1-Profile");
}

#[test]
fn duplicate_key_fixes() {
    let src = "org.gradle.parallel=true\nx=1\norg.gradle.parallel=false\n";
    let list = issues(Profile::Gradle, AGP9, src);
    let dup = find(&list, "duplicate-key");
    assert_eq!(dup.range.start, src.rfind("org.gradle.parallel").unwrap());
    assert_eq!(dup.related.as_ref().unwrap().0, 0..19);
    assert_eq!(apply_preferred(Profile::Gradle, AGP9, src, "duplicate-key"), "org.gradle.parallel=true\nx=1\n");
    assert_eq!(apply_fix(Profile::Gradle, AGP9, src, "duplicate-key", "Frühere"), "x=1\norg.gradle.parallel=false\n");
}

#[test]
fn deprecated_tag_reaches_lsp() {
    let doc = Document::new("org.gradle.unsafe.configuration-cache=true\n", 1, Profile::Gradle, AGP9);
    let uri = "file:///p/gradle.properties".parse().unwrap();
    let diags = doc.diagnostics(&uri);
    assert_eq!(diags[0].tags, Some(vec![DiagnosticTag::DEPRECATED]));
    assert_eq!(diags[0].source.as_deref(), Some("properties"));
}

// ---------- local.properties ----------

#[test]
fn valid_local_file_has_no_diagnostics() {
    let src = "## This file must *NOT* be checked into Version Control Systems\nsdk.dir=/home/me/Android/Sdk\n";
    assert!(issues(Profile::Local, AGP_UNKNOWN, src).is_empty());
    let src = "sdk.dir=C\\:\\\\Users\\\\me\\\\AppData\\\\Local\\\\Android\\\\Sdk\ncmake.dir=C:/cmake\nMAPS_API_KEY=abc\n";
    assert!(issues(Profile::Local, AGP_UNKNOWN, src).is_empty(), "{:#?}", issues(Profile::Local, AGP_UNKNOWN, src));
}

#[test]
fn local_windows_path_fixes() {
    let src = "sdk.dir=C:\\Users\\me\\AppData\\Local\\Android\\Sdk\n";
    let list = issues(Profile::Local, AGP_UNKNOWN, src);
    let issue = find(&list, "unescaped-windows-path");
    assert_eq!(issue.severity, Severity::Error);
    assert!(issue.message.contains("C:UsersmeAppDataLocalAndroidSdk"));
    assert!(!list.iter().any(|i| i.code == "useless-escape"), "Einzel-Hinweise werden zusammengefasst");

    let escaped = apply_preferred(Profile::Local, AGP_UNKNOWN, src, "unescaped-windows-path");
    assert_eq!(escaped, "sdk.dir=C\\:\\\\Users\\\\me\\\\AppData\\\\Local\\\\Android\\\\Sdk\n");
    assert!(issues(Profile::Local, AGP_UNKNOWN, &escaped).is_empty());
    assert_eq!(parse(&escaped).entries[0].value(), "C:\\Users\\me\\AppData\\Local\\Android\\Sdk");

    let slashed = apply_fix(Profile::Local, AGP_UNKNOWN, src, "unescaped-windows-path", "/");
    assert_eq!(slashed, "sdk.dir=C:/Users/me/AppData/Local/Android/Sdk\n");
    assert!(issues(Profile::Local, AGP_UNKNOWN, &slashed).is_empty());
}

#[test]
fn local_lowercase_users_path_breaks_unicode_escape() {
    let src = "sdk.dir=C:\\users\\me\\Sdk\n";
    let c = codes(Profile::Local, AGP_UNKNOWN, src);
    assert!(c.contains(&"malformed-unicode-escape") && c.contains(&"unescaped-windows-path"), "{c:?}");
    let fixed = apply_preferred(Profile::Local, AGP_UNKNOWN, src, "unescaped-windows-path");
    assert!(issues(Profile::Local, AGP_UNKNOWN, &fixed).is_empty());
}

#[test]
fn local_ndk_dir_deprecated() {
    let src = "sdk.dir=/sdk\nndk.dir=/sdk/ndk/27.0.12077973\n";
    let list = issues(Profile::Local, AGP_UNKNOWN, src);
    let issue = find(&list, "deprecated-key");
    assert!(issue.deprecated && issue.message.contains("android.ndkVersion"));
    assert_eq!(apply_preferred(Profile::Local, AGP_UNKNOWN, src, "deprecated-key"), "sdk.dir=/sdk\n");
}

#[test]
fn local_missing_sdk_dir() {
    let src = "cmake.dir=/opt/cmake";
    let list = issues(Profile::Local, AGP_UNKNOWN, src);
    assert_eq!(find(&list, "missing-key").severity, Severity::Information);
    let fixed = apply_preferred(Profile::Local, AGP_UNKNOWN, src, "missing-key");
    assert_eq!(fixed, "cmake.dir=/opt/cmake\nsdk.dir=\n");
    assert!(!codes(Profile::Local, AGP_UNKNOWN, &fixed).contains(&"missing-key"));
    assert_eq!(codes(Profile::Local, AGP_UNKNOWN, "sdk.dri=/x\n"), vec!["missing-key", "unknown-key"]);
}

#[test]
fn local_flutter_values() {
    assert_eq!(codes(Profile::Local, AGP_UNKNOWN, "sdk.dir=/s\nflutter.buildMode=fast\n"), vec!["invalid-value"]);
    assert_eq!(codes(Profile::Local, AGP_UNKNOWN, "sdk.dir=/s\nflutter.versionCode=0\n"), vec!["invalid-value"]);
}

// ---------- Completion ----------

fn labels(profile: Profile, src: &str, offset: usize) -> Vec<String> {
    complete(src, &parse(src), profile, offset).into_iter().map(|c| c.label).collect()
}

#[test]
fn completion_keys_after_prefix() {
    let src = "org.gradle.jvmargs=-Xmx2g\norg.gradle.";
    let items = complete(src, &parse(src), Profile::Gradle, src.len());
    let names: Vec<_> = items.iter().map(|c| c.label.as_str()).collect();
    assert!(names.contains(&"org.gradle.jvmargs") && names.contains(&"org.gradle.parallel"));
    assert!(names.iter().all(|n| n.starts_with("org.gradle.")));
    assert!(!names.contains(&"org.gradle.unsafe.configuration-cache"), "veraltet nur bei eindeutigem Präfix");
    let parallel = items.iter().find(|c| c.label == "org.gradle.parallel").unwrap();
    assert_eq!(parallel.kind, CandidateKind::Key);
    assert_eq!(parallel.edit.new_text, "org.gradle.parallel=");
    assert_eq!(&src[parallel.edit.range.clone()], "org.gradle.");
    let jvm = items.iter().find(|c| c.label == "org.gradle.jvmargs").unwrap();
    assert!(jvm.sort_text > parallel.sort_text, "bereits gesetzte Keys weiter unten");

    let deprecated = complete("org.gradle.uns", &parse("org.gradle.uns"), Profile::Gradle, 14);
    assert!(deprecated.iter().any(|c| c.label == "org.gradle.unsafe.configuration-cache" && c.deprecated));
    assert!(!labels(Profile::Gradle, "android.defaults.buildfeatures.a", 33).contains(&"android.defaults.buildfeatures.aidl".to_owned()), "entfernte Keys nie");
}

#[test]
fn completion_key_with_existing_separator_keeps_value() {
    let src = "org.gradle.par=true";
    let items = complete(src, &parse(src), Profile::Gradle, 14);
    let c = items.iter().find(|c| c.label == "org.gradle.parallel").unwrap();
    assert_eq!(apply_edits(src, std::slice::from_ref(&c.edit)), "org.gradle.parallel=true");
}

#[test]
fn completion_values_by_type() {
    let src = "org.gradle.caching=";
    assert_eq!(labels(Profile::Gradle, src, src.len()), vec!["true", "false"]);
    let src = "org.gradle.console = r";
    assert_eq!(labels(Profile::Gradle, src, src.len()), vec!["rich"]);
    let src = "org.gradle.jvmargs=-Xmx2g -XX:Max";
    let items = complete(src, &parse(src), Profile::Gradle, src.len());
    assert_eq!(items.len(), 1);
    assert_eq!(apply_edits(src, &[items[0].edit.clone()]), "org.gradle.jvmargs=-Xmx2g -XX:MaxMetaspaceSize=512m");
    assert!(labels(Profile::Local, "sdk.dir=", 8).is_empty(), "Pfade ohne Vorschläge");
    assert_eq!(labels(Profile::Local, "flutter.buildMode=", 18), vec!["debug", "profile", "release"]);
}

#[test]
fn completion_local_and_generic() {
    let names = labels(Profile::Local, "\n", 0);
    assert!(names.contains(&"sdk.dir".to_owned()));
    assert!(!names.contains(&"ndk.dir".to_owned()), "veraltet ohne Präfix ausgeblendet");
    assert!(labels(Profile::Local, "ndk.d", 5).contains(&"ndk.dir".to_owned()), "eindeutiges Präfix");
    assert!(labels(Profile::Generic, "org.gradle.", 11).is_empty());
    assert!(labels(Profile::Gradle, "# org.gradle.", 13).is_empty(), "nicht in Kommentaren");
}

#[test]
fn profile_detection() {
    assert_eq!(Profile::from_uri("file:///home/me/app/gradle.properties"), Profile::Gradle);
    assert_eq!(Profile::from_uri("file:///C:/Users/me/My%20App/local.properties"), Profile::Local);
    assert_eq!(Profile::from_uri("file:///p/messages_de.properties"), Profile::Generic);
    assert_eq!(agp_from_version_catalog("[versions]\nkotlin = \"2.2.0\"\nagp = \"9.0.0\"\n[libraries]\n"), Some(9));
    assert_eq!(agp_from_version_catalog("[libraries]\nagp = \"9.0.0\"\n"), None);
}
