//! `oneway` rules (reference §4).
//!
//! * `oneway-return`    – return type ≠ `void` in a oneway method / oneway interface (error)
//! * `oneway-out-param` – `out`/`inout` parameter in a oneway method (error)
//! * `redundant-oneway` – `oneway` on a method inside a `oneway interface` (warning)

use super::Scope;
use super::direction::is_oneway;
use super::types::classify;
use crate::ast::{Method, SourceFile, range_with_trailing_ws};
use crate::diag::{Diag, Edit, Fix, Severity, codes};
use crate::syntax::SyntaxKind;

pub fn check(file: &SourceFile, scope: &Scope<'_>) -> Vec<Diag> {
    let mut out = Vec::new();
    for method in file.syntax().descendants().filter_map(Method::cast) {
        if !is_oneway(&method) {
            continue;
        }
        let iface_oneway = method.interface().and_then(|i| i.oneway_token());
        let method_oneway = method.oneway_token();
        let mname = method.name_token().map(|t| t.text().to_string()).unwrap_or_else(|| "?".into());

        // redundant `oneway` on the method
        if let (Some(_), Some(m)) = (&iface_oneway, &method_oneway) {
            out.push(Diag {
                range: m.text_range(),
                severity: Severity::Warning,
                code: codes::REDUNDANT_ONEWAY,
                message: format!("`oneway` an `{mname}` ist redundant – das Interface ist bereits `oneway`"),
                fixes: vec![Fix {
                    title: "redundantes `oneway` entfernen".into(),
                    edits: vec![Edit::delete(range_with_trailing_ws(m))],
                    preferred: true,
                }],
            });
        }

        // return type must be void
        if let Some(ret) = method.return_type()
            && !ret.base_name().is_empty()
            && !ret.is_void()
        {
            let mut fixes = vec![Fix {
                title: "Rückgabetyp durch `void` ersetzen".into(),
                edits: vec![Edit::replace(ret.full_range(), "void")],
                preferred: true,
            }];
            let message = match (&method_oneway, &iface_oneway) {
                (Some(m), None) => {
                    fixes.push(Fix {
                        title: format!("`oneway` von `{mname}` entfernen"),
                        edits: vec![Edit::delete(range_with_trailing_ws(m))],
                        preferred: false,
                    });
                    format!(
                        "`oneway`-Methode `{mname}` darf keinen Rückgabewert haben (Typ `{}`), nur `void`",
                        ret.base_name()
                    )
                }
                _ => format!(
                    "Methode `{mname}` im `oneway interface` darf keinen Rückgabewert haben (Typ `{}`), nur `void`; \
                     alternativ `oneway` am Interface entfernen",
                    ret.base_name()
                ),
            };
            out.push(Diag {
                range: ret.range(),
                severity: Severity::Error,
                code: codes::ONEWAY_RETURN,
                message,
                fixes,
            });
        }

        // only `in` parameters
        for param in method.params() {
            let Some(dir) = param.direction() else { continue };
            if dir.kind() == SyntaxKind::IN_KW {
                continue;
            }
            // `out String`, `out int`, … is already reported as invalid-direction:
            // one diagnostic (and one fix) per tag.
            if param.type_ref().is_some_and(|t| classify(&t, scope).in_only()) {
                continue;
            }
            let pname = param.name_token().map(|t| t.text().to_string()).unwrap_or_else(|| "?".into());
            out.push(Diag {
                range: dir.text_range(),
                severity: Severity::Error,
                code: codes::ONEWAY_OUT_PARAM,
                message: format!(
                    "`oneway`-Methode `{mname}`: Parameter `{pname}` darf nicht `{}` sein, nur `in`",
                    dir.text()
                ),
                fixes: vec![Fix {
                    title: format!("`{}` durch `in` ersetzen", dir.text()),
                    edits: vec![Edit::replace(dir.text_range(), "in")],
                    preferred: true,
                }],
            });
        }
    }
    out
}
