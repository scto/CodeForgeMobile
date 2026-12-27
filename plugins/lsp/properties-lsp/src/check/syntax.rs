//! Syntaxnahe Diagnosen: Escapes, Fortsetzungen, leere Keys, Nicht-Latin-1-Zeichen.

use crate::decode::EscapeProblem;
use crate::issue::{Edit, Fix, Issue, Severity};
use crate::lexer::Dangling;
use crate::parser::Parse;
use crate::profile::Profile;

pub const MALFORMED_UNICODE_ESCAPE: &str = "malformed-unicode-escape";
pub const USELESS_ESCAPE: &str = "useless-escape";
pub const ESCAPE_SPANS_LINES: &str = "escape-spans-lines";
pub const DANGLING_CONTINUATION: &str = "dangling-continuation";
pub const CONTINUATION_INTO_COMMENT: &str = "continuation-into-comment";
pub const EMPTY_KEY: &str = "empty-key";
pub const NON_LATIN1: &str = "non-latin1";

pub fn check(src: &str, parse: &Parse, profile: Profile, out: &mut Vec<Issue>) {
    for entry in &parse.entries {
        for esc in entry.key.issues.iter().chain(&entry.value.issues) {
            let issue = match esc.problem {
                EscapeProblem::MalformedUnicode => Issue::new(
                    esc.range.clone(),
                    Severity::Error,
                    MALFORMED_UNICODE_ESCAPE,
                    "Ungültiges `\\uXXXX`-Escape: Java bricht das Laden mit `IllegalArgumentException` ab",
                )
                .fix(Fix::new(
                    "Backslash verdoppeln (Text `\\u…` statt Escape)",
                    vec![Edit::new(esc.backslash..esc.backslash, "\\")],
                    true,
                )),
                EscapeProblem::Useless(c) => Issue::new(
                    esc.range.clone(),
                    Severity::Hint,
                    USELESS_ESCAPE,
                    format!("`\\{c}` ist kein Escape – Java verwirft den Backslash und liest nur `{c}`"),
                )
                .fix(Fix::new(
                    "Backslash verdoppeln (literaler `\\`)",
                    vec![Edit::new(esc.backslash..esc.backslash, "\\")],
                    true,
                ))
                .fix(Fix::new("Backslash entfernen", vec![Edit::new(esc.backslash..esc.backslash + 1, "")], false)),
                EscapeProblem::SpansLines => Issue::new(
                    esc.range.clone(),
                    Severity::Hint,
                    ESCAPE_SPANS_LINES,
                    "`\\u`-Escape läuft über eine Zeilenfortsetzung (gültig, aber schwer lesbar)",
                ),
            };
            out.push(issue);
        }

        if let Some((kind, backslash)) = entry.raw.dangling {
            let msg = match kind {
                Dangling::EndOfFile => "Zeilenfortsetzung am Dateiende – der Backslash wird ignoriert",
                Dangling::BlankLine => "Zeilenfortsetzung in eine Leerzeile – meist versehentlich",
            };
            out.push(
                Issue::new(backslash..backslash + 1, Severity::Warning, DANGLING_CONTINUATION, msg).fix(Fix::new(
                    "Fortsetzungs-Backslash entfernen",
                    vec![Edit::new(backslash..backslash + 1, "")],
                    true,
                )),
            );
        }

        for &hash in &entry.raw.continued_comments {
            out.push(Issue::new(
                hash..hash + 1,
                Severity::Hint,
                CONTINUATION_INTO_COMMENT,
                "Fortsetzungszeile ist kein Kommentar – sie gehört zum Wert der vorigen Zeile",
            ));
        }

        if entry.raw.key_len == 0 {
            let at = entry.raw.start;
            out.push(Issue::new(at..at + 1, Severity::Warning, EMPTY_KEY, "Leerer Key"));
        }

        if profile.is_latin1() {
            non_latin1(src, entry.range(), out);
        }
    }
}

/// Gradle und AGP lesen diese Dateien als ISO-8859-1: alles über U+00FF kommt als Mojibake an.
fn non_latin1(src: &str, range: std::ops::Range<usize>, out: &mut Vec<Issue>) {
    for (i, c) in src[range.clone()].char_indices() {
        if u32::from(c) <= 0xFF {
            continue;
        }
        let start = range.start + i;
        let end = start + c.len_utf8();
        let mut units = [0u16; 2];
        let escaped: String = c.encode_utf16(&mut units).iter().map(|u| format!("\\u{u:04X}")).collect();
        out.push(
            Issue::new(
                start..end,
                Severity::Hint,
                NON_LATIN1,
                format!("`{c}` liegt außerhalb von ISO-8859-1 – Gradle liest die Datei als Latin-1"),
            )
            .fix(Fix::new(format!("In `{escaped}` umwandeln"), vec![Edit::new(start..end, escaped)], true)),
        );
    }
}
