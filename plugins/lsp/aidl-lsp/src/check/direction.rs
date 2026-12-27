//! Direction tags `in` / `out` / `inout` (reference §3).
//!
//! * `missing-direction`  – non-primitive parameter without tag (error)
//! * `invalid-direction`  – `out`/`inout` on primitives, enums, String, CharSequence,
//!   IBinder and interfaces (error)
//! * `void-param`         – `void` as parameter type (error)
//! * `direction-not-allowed` – tag on a parcelable/union field (error)
//!
//! `out`/`inout` in oneway methods is handled in `oneway.rs`.

use super::Scope;
use super::types::{TypeClass, classify};
use crate::ast::{Field, InterfaceDecl, Method, SourceFile, range_with_trailing_ws};
use crate::diag::{Diag, Edit, Fix, Severity, codes};
use crate::syntax::SyntaxKind;

pub fn check_params(file: &SourceFile, scope: &Scope<'_>) -> Vec<Diag> {
    let mut out = Vec::new();
    for method in file.syntax().descendants().filter_map(Method::cast) {
        let oneway = is_oneway(&method);
        for param in method.params() {
            let Some(ty) = param.type_ref() else { continue };
            let class = classify(&ty, scope);
            let pname = param.name_token().map(|t| t.text().to_string()).unwrap_or_else(|| "?".into());

            if class == TypeClass::Void {
                out.push(Diag {
                    range: ty.range(),
                    severity: Severity::Error,
                    code: codes::VOID_PARAM,
                    message: format!("Parameter `{pname}`: `void` ist als Parametertyp nicht erlaubt"),
                    fixes: Vec::new(),
                });
                continue;
            }

            match param.direction() {
                None if class.requires_direction() => {
                    let Some(first) = param.first_token() else { continue };
                    let at = first.text_range().start();
                    let mut fixes = vec![Fix {
                        title: "Richtung `in` einfügen".into(),
                        edits: vec![Edit::insert(at, "in ")],
                        preferred: true,
                    }];
                    // oneway methods only accept `in`
                    if !oneway {
                        for tag in ["out", "inout"] {
                            fixes.push(Fix {
                                title: format!("Richtung `{tag}` einfügen"),
                                edits: vec![Edit::insert(at, format!("{tag} "))],
                                preferred: false,
                            });
                        }
                    }
                    out.push(Diag {
                        range: ty.range(),
                        severity: Severity::Error,
                        code: codes::MISSING_DIRECTION,
                        message: format!(
                            "Parameter `{pname}` ({}, `{}`) braucht ein Richtungs-Tag `in`, `out` oder `inout`",
                            class.describe(),
                            ty.base_name()
                        ),
                        fixes,
                    });
                }
                Some(dir) if dir.kind() != SyntaxKind::IN_KW && class.in_only() => {
                    out.push(Diag {
                        range: dir.text_range(),
                        severity: Severity::Error,
                        code: codes::INVALID_DIRECTION,
                        message: format!(
                            "`{}` ist für Parameter `{pname}` ({}, `{}`) nicht erlaubt – nur `in` (implizit)",
                            dir.text(),
                            class.describe(),
                            ty.base_name()
                        ),
                        fixes: vec![Fix {
                            title: format!("Richtungs-Tag `{}` entfernen", dir.text()),
                            edits: vec![Edit::delete(range_with_trailing_ws(&dir))],
                            preferred: true,
                        }],
                    });
                }
                _ => {}
            }
        }
    }
    out
}

pub fn check_fields(file: &SourceFile) -> Vec<Diag> {
    file.syntax()
        .descendants()
        .filter_map(Field::cast)
        .filter_map(|f| f.direction())
        .map(|dir| Diag {
            range: dir.text_range(),
            severity: Severity::Error,
            code: codes::DIRECTION_NOT_ALLOWED,
            message: format!("Richtungs-Tag `{}` ist nur bei Methodenparametern erlaubt", dir.text()),
            fixes: vec![Fix {
                title: format!("`{}` entfernen", dir.text()),
                edits: vec![Edit::delete(range_with_trailing_ws(&dir))],
                preferred: true,
            }],
        })
        .collect()
}

/// `oneway` on the method or on the enclosing interface.
pub(super) fn is_oneway(method: &Method) -> bool {
    method.oneway_token().is_some() || method.interface().as_ref().and_then(InterfaceDecl::oneway_token).is_some()
}
