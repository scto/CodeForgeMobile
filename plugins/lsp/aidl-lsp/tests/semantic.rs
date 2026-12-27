//! Rule tests for direction tags and oneway, including quick-fix application:
//! apply the fix → the rule must not fire any more.

use aidl_lsp::ast::DeclKind;
use aidl_lsp::check::{NoLookup, TypeLookup, check};
use aidl_lsp::diag::{Diag, Severity, apply_edits, codes};
use aidl_lsp::parse;

const HEADER: &str = "package com.example;\nimport com.example.Bar;\nimport com.example.IListener;\nimport com.example.Mode;\nimport com.example.U;\nparcelable Local { int a; }\n";

/// Workspace knowledge used by the tests (instead of a disk scan).
fn workspace(q: &str) -> Option<DeclKind> {
    match q {
        "com.example.Bar" => Some(DeclKind::StructuredParcelable),
        "com.example.IListener" => Some(DeclKind::Interface),
        "com.example.Mode" => Some(DeclKind::Enum),
        "com.example.U" => Some(DeclKind::Union),
        "com.example.Same" => Some(DeclKind::StructuredParcelable),
        _ => None,
    }
}

fn diags(body: &str) -> (String, Vec<Diag>) {
    let src = format!("{HEADER}{body}");
    let p = parse(&src);
    assert!(p.errors.is_empty(), "unexpected syntax errors: {:?}", p.errors);
    let d = check(&p, &workspace);
    (src, d)
}

fn with_code<'a>(d: &'a [Diag], code: &str) -> Vec<&'a Diag> {
    d.iter().filter(|d| d.code == code).collect()
}

fn text<'a>(src: &'a str, d: &Diag) -> &'a str {
    &src[std::ops::Range::<usize>::from(d.range)]
}

/// Applies the preferred fix of the first diagnostic with `code` and re-checks.
fn apply_preferred(src: &str, d: &[Diag], code: &str) -> (String, Vec<Diag>) {
    let diag = d.iter().find(|d| d.code == code).unwrap_or_else(|| panic!("no {code} in {d:?}"));
    let fix = diag.fixes.iter().find(|f| f.preferred).unwrap_or_else(|| panic!("no preferred fix for {code}"));
    let fixed = apply_edits(src, &fix.edits);
    let p = parse(&fixed);
    assert!(p.errors.is_empty(), "fix produced syntax errors: {fixed}\n{:?}", p.errors);
    let after = check(&p, &workspace);
    (fixed, after)
}

// ---- valid code: no diagnostics -------------------------------------------

#[test]
fn valid_interface_has_no_diagnostics() {
    let (_, d) = diags(
        "interface IOk {\n\
         void a(in Bar b, out Bar[] r, inout List<Bar> l);\n\
         int b(int x, String s, IBinder cb, in int[] raw, IListener l, Mode m);\n\
         oneway void c(in Bar b, in Map<String, Bar> m);\n\
         void d(in String s, in int x);\n\
         void e(in @nullable Bar b, in ParcelFileDescriptor fd, in U u, in Local loc, in Same same);\n\
         }\n",
    );
    assert!(d.is_empty(), "{d:#?}");
}

#[test]
fn unresolved_type_is_not_flagged_as_missing_direction() {
    // `Unknown` is neither built-in, imported nor in the index: the direction rule stays silent.
    let (_, d) = diags("interface I { void a(Unknown u); }\n");
    assert!(with_code(&d, codes::MISSING_DIRECTION).is_empty(), "{d:#?}");
}

// ---- missing-direction ------------------------------------------------------

#[test]
fn parcelable_without_direction_is_error() {
    let (src, d) = diags("interface I { void a(Bar b); }\n");
    let m = with_code(&d, codes::MISSING_DIRECTION);
    assert_eq!(m.len(), 1, "{d:#?}");
    assert_eq!(m[0].severity, Severity::Error);
    assert_eq!(text(&src, m[0]), "Bar");
    assert_eq!(m[0].fixes.len(), 3, "in (preferred), out, inout");
}

#[test]
fn arrays_containers_unions_fds_and_local_parcelables_need_direction() {
    let (_, d) = diags(
        "interface I { void a(int[] x, List<String> l, Map<String, Bar> m, U u, ParcelFileDescriptor fd, Local loc, Same s); }\n",
    );
    assert_eq!(with_code(&d, codes::MISSING_DIRECTION).len(), 7, "{d:#?}");
}

#[test]
fn missing_direction_quick_fix_inserts_in_before_annotations() {
    let (src, d) = diags("interface I { void a(@nullable Bar b); }\n");
    let (fixed, after) = apply_preferred(&src, &d, codes::MISSING_DIRECTION);
    assert!(fixed.contains("void a(in @nullable Bar b);"), "{fixed}");
    assert!(after.is_empty(), "{after:#?}");
}

#[test]
fn missing_direction_in_oneway_offers_only_in() {
    let (_, d) = diags("interface I { oneway void a(Bar b); }\n");
    let m = with_code(&d, codes::MISSING_DIRECTION);
    assert_eq!(m.len(), 1);
    assert_eq!(m[0].fixes.len(), 1);
    assert!(m[0].fixes[0].preferred);
}

// ---- invalid-direction ------------------------------------------------------

#[test]
fn out_and_inout_on_string_primitive_enum_interface_are_errors() {
    let (src, d) = diags(
        "interface I { void a(out String s, inout int x, out Mode m, inout IListener l, out IBinder b, out CharSequence c); }\n",
    );
    let inv = with_code(&d, codes::INVALID_DIRECTION);
    assert_eq!(inv.len(), 6, "{d:#?}");
    assert!(inv.iter().all(|d| d.severity == Severity::Error));
    assert_eq!(text(&src, inv[0]), "out");
    assert_eq!(text(&src, inv[1]), "inout");
}

#[test]
fn explicit_in_on_primitive_is_allowed() {
    let (_, d) = diags("interface I { void a(in int x, in String s, in Mode m); }\n");
    assert!(d.is_empty(), "{d:#?}");
}

#[test]
fn invalid_direction_quick_fix_removes_tag() {
    let (src, d) = diags("interface I { void a(out String s); }\n");
    let (fixed, after) = apply_preferred(&src, &d, codes::INVALID_DIRECTION);
    assert!(fixed.contains("void a(String s);"), "{fixed}");
    assert!(after.is_empty(), "{after:#?}");
}

#[test]
fn void_parameter_is_error() {
    let (_, d) = diags("interface I { void a(void v); }\n");
    assert_eq!(with_code(&d, codes::VOID_PARAM).len(), 1, "{d:#?}");
}

#[test]
fn direction_on_field_is_error_with_fix() {
    let (src, d) = diags("parcelable P { in Bar b; }\n");
    let x = with_code(&d, codes::DIRECTION_NOT_ALLOWED);
    assert_eq!(x.len(), 1, "{d:#?}");
    let (fixed, after) = apply_preferred(&src, &d, codes::DIRECTION_NOT_ALLOWED);
    assert!(fixed.contains("parcelable P { Bar b; }"), "{fixed}");
    assert!(after.is_empty());
}

// ---- oneway-return ----------------------------------------------------------

#[test]
fn oneway_method_with_return_value_is_error() {
    let (src, d) = diags("interface I { oneway int send(in Bar b); }\n");
    let r = with_code(&d, codes::ONEWAY_RETURN);
    assert_eq!(r.len(), 1, "{d:#?}");
    assert_eq!(r[0].severity, Severity::Error);
    assert_eq!(text(&src, r[0]), "int");
    // two fixes: return type -> void (preferred), remove oneway
    assert_eq!(r[0].fixes.len(), 2);
    assert!(r[0].fixes[0].preferred);
    let remove = apply_edits(&src, &r[0].fixes[1].edits);
    assert!(remove.contains("interface I { int send(in Bar b); }"), "{remove}");
    assert!(check(&parse(&remove), &workspace).is_empty());
}

#[test]
fn method_in_oneway_interface_with_return_value_is_error() {
    let (src, d) = diags("oneway interface I { Bar get(); void ok(in Bar b); }\n");
    let r = with_code(&d, codes::ONEWAY_RETURN);
    assert_eq!(r.len(), 1, "{d:#?}");
    assert!(r[0].message.contains("oneway interface"));
    // only "-> void" – removing an interface-level oneway is left to the user
    assert_eq!(r[0].fixes.len(), 1);
    let (fixed, after) = apply_preferred(&src, &d, codes::ONEWAY_RETURN);
    assert!(fixed.contains("void get();"), "{fixed}");
    assert!(after.is_empty(), "{after:#?}");
}

#[test]
fn nullable_return_is_replaced_completely() {
    let (src, d) = diags("interface I { oneway @nullable Bar get(); }\n");
    let (fixed, after) = apply_preferred(&src, &d, codes::ONEWAY_RETURN);
    assert!(fixed.contains("oneway void get();"), "{fixed}");
    assert!(after.is_empty(), "{after:#?}");
}

#[test]
fn non_oneway_return_value_is_fine() {
    let (_, d) = diags("interface I { int a(); Bar b(); }\n");
    assert!(d.is_empty(), "{d:#?}");
}

// ---- oneway-out-param -------------------------------------------------------

#[test]
fn out_param_in_oneway_is_error_and_fix_changes_to_in() {
    let (src, d) = diags("oneway interface I { void a(out Bar b, inout Bar[] c); }\n");
    let o = with_code(&d, codes::ONEWAY_OUT_PARAM);
    assert_eq!(o.len(), 2, "{d:#?}");
    let (fixed, after) = apply_preferred(&src, &d, codes::ONEWAY_OUT_PARAM);
    assert!(fixed.contains("void a(in Bar b, inout Bar[] c);"), "{fixed}");
    assert_eq!(with_code(&after, codes::ONEWAY_OUT_PARAM).len(), 1);
}

#[test]
fn out_string_in_oneway_reports_one_diagnostic() {
    let (_, d) = diags("oneway interface I { void a(out String s); }\n");
    assert_eq!(d.len(), 1, "{d:#?}");
    assert_eq!(d[0].code, codes::INVALID_DIRECTION);
}

#[test]
fn reference_testcases_section_11() {
    // IDir: 3 errors, IOne: 2 errors (reference §11)
    let (_, d) = diags(
        "interface IDir { void a(Bar b); void b(out String s); void c(inout int x); }\n\
         oneway interface IOne { int a(); void b(out Bar b); }\n",
    );
    assert_eq!(with_code(&d, codes::MISSING_DIRECTION).len(), 1);
    assert_eq!(with_code(&d, codes::INVALID_DIRECTION).len(), 2);
    assert_eq!(with_code(&d, codes::ONEWAY_RETURN).len(), 1);
    assert_eq!(with_code(&d, codes::ONEWAY_OUT_PARAM).len(), 1);
    assert_eq!(d.len(), 5, "{d:#?}");
}

// ---- redundant-oneway -------------------------------------------------------

#[test]
fn redundant_oneway_is_warning() {
    let (src, d) = diags("oneway interface I { oneway void a(); }\n");
    let r = with_code(&d, codes::REDUNDANT_ONEWAY);
    assert_eq!(r.len(), 1);
    assert_eq!(r[0].severity, Severity::Warning);
    let (fixed, after) = apply_preferred(&src, &d, codes::REDUNDANT_ONEWAY);
    assert!(fixed.contains("oneway interface I { void a(); }"), "{fixed}");
    assert!(after.is_empty());
}

// ---- robustness -------------------------------------------------------------

#[test]
fn nested_types_resolve() {
    let (_, d) = diags("interface I { parcelable Inner { int a; } void a(Inner i); void b(in I.Inner j); }\n");
    let m = with_code(&d, codes::MISSING_DIRECTION);
    assert_eq!(m.len(), 1, "{d:#?}");
}

#[test]
fn checks_survive_every_prefix_of_broken_file() {
    let src = format!(
        "{HEADER}oneway interface IFoo {{\n  int send(Bar bar);\n  void ok(in Bar bar, out String s) = 3;\n  oneway @nullable Bar x(inout int[] a\n"
    );
    for i in 0..=src.len() {
        let p = parse(&src[..i]);
        assert_eq!(p.syntax().to_string(), &src[..i]);
        let _ = check(&p, &workspace);
        let _ = check(&p, &NoLookup);
    }
    let d = check(&parse(&src), &workspace);
    assert!(d.iter().any(|d| d.code == codes::SYNTAX));
    assert!(d.iter().any(|d| d.code == codes::ONEWAY_RETURN));
    assert!(d.iter().any(|d| d.code == codes::MISSING_DIRECTION));
    assert!(d.iter().any(|d| d.code == codes::INVALID_DIRECTION));
}

#[test]
fn closure_lookup_is_a_type_lookup() {
    let l: &dyn TypeLookup = &workspace;
    assert_eq!(l.lookup("com.example.Bar"), Some(DeclKind::StructuredParcelable));
}
