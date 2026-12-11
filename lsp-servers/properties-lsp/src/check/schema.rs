//! Dateispezifische Schema-Prüfung für `gradle.properties` und `local.properties`.

use crate::issue::{Edit, Fix, Issue, Severity};
use crate::parser::{Entry, Parse};
use crate::profile::{Context, Profile};
use crate::schema::{KeyDef, Schema, Status, ValueRule, ValueType};

pub const UNKNOWN_KEY: &str = "unknown-key";
pub const INVALID_VALUE: &str = "invalid-value";
pub const DEPRECATED_KEY: &str = "deprecated-key";
pub const REMOVED_KEY: &str = "removed-key";
pub const DEPRECATED_VALUE: &str = "deprecated-value";
pub const DISCOURAGED_VALUE: &str = "discouraged-value";
pub const REDUNDANT_DEFAULT: &str = "redundant-default";
pub const UNESCAPED_WINDOWS_PATH: &str = "unescaped-windows-path";
pub const MISSING_KEY: &str = "missing-key";

const REMOVE_LINE: &str = "Zeile entfernen";

pub fn check(src: &str, parse: &Parse, profile: Profile, ctx: Context, out: &mut Vec<Issue>) {
    let Some(schema) = Schema::for_profile(profile) else { return };
    for entry in &parse.entries {
        match schema.get(entry.key()) {
            Some(def) => check_entry(entry, def, ctx, out),
            None => unknown_key(entry, &schema, out),
        }
    }
    if profile == Profile::Local && parse.entry("sdk.dir").is_none() {
        let insert = if src.is_empty() || src.ends_with(['\n', '\r']) {
            "sdk.dir=\n".to_owned()
        } else {
            "\nsdk.dir=\n".to_owned()
        };
        out.push(
            Issue::new(
                0..0,
                Severity::Information,
                MISSING_KEY,
                "`sdk.dir` fehlt – Builds ohne `ANDROID_HOME` finden das Android SDK nicht",
            )
            .fix(Fix::new("`sdk.dir=` anfügen", vec![Edit::new(src.len()..src.len(), insert)], true)),
        );
    }
}

fn unknown_key(entry: &Entry, schema: &Schema, out: &mut Vec<Issue>) {
    let Some(suggestion) = schema.suggest(entry.key()) else { return };
    out.push(
        Issue::new(
            entry.key_range(),
            Severity::Information,
            UNKNOWN_KEY,
            format!("Unbekannter Key `{}` – meintest du `{suggestion}`?", entry.key()),
        )
        .fix(Fix::new(format!("Durch `{suggestion}` ersetzen"), vec![Edit::new(entry.key_range(), suggestion)], true)),
    );
}

fn remove_line(entry: &Entry, preferred: bool) -> Fix {
    Fix::new(REMOVE_LINE, vec![Edit::new(entry.line_range(), "")], preferred)
}

fn check_entry(entry: &Entry, def: &KeyDef, ctx: Context, out: &mut Vec<Issue>) {
    match def.status {
        Status::Active => {}
        Status::Deprecated { replacement, note } => {
            let mut issue = Issue::new(
                entry.key_range(),
                Severity::Warning,
                DEPRECATED_KEY,
                format!("`{}` ist veraltet: {note}", def.key),
            )
            .deprecated();
            if let Some(new_key) = replacement {
                issue = issue.fix(Fix::new(
                    format!("Durch `{new_key}` ersetzen"),
                    vec![Edit::new(entry.key_range(), new_key)],
                    true,
                ));
            }
            out.push(issue.fix(remove_line(entry, replacement.is_none())));
        }
        Status::Removed { since_agp, note } => {
            let (severity, code, prefix) = match (since_agp, ctx.agp_major) {
                (None, _) => (Severity::Error, REMOVED_KEY, "entfernt".to_owned()),
                (Some(since), Some(agp)) if agp >= since => {
                    (Severity::Error, REMOVED_KEY, format!("in AGP {since} entfernt (Projekt nutzt AGP {agp})"))
                }
                (Some(since), Some(agp)) => {
                    (Severity::Warning, DEPRECATED_KEY, format!("wird mit AGP {since} entfernt (Projekt nutzt AGP {agp})"))
                }
                // AGP-Version unbekannt → nur Warnung statt Error.
                (Some(since), None) => (Severity::Warning, REMOVED_KEY, format!("in AGP {since} entfernt")),
            };
            out.push(
                Issue::new(entry.key_range(), severity, code, format!("`{}` ist {prefix}: {note}", def.key))
                    .deprecated()
                    .fix(remove_line(entry, true)),
            );
            return;
        }
    }

    if !check_value(entry, def, out) {
        return;
    }
    let value = entry.value().trim();
    for rule in def.rules {
        match *rule {
            ValueRule::RedundantDefault { value: v, since_agp } => {
                if value == v && ctx.agp_major.is_some_and(|agp| agp >= since_agp) {
                    out.push(
                        Issue::new(
                            entry.range(),
                            Severity::Hint,
                            REDUNDANT_DEFAULT,
                            format!("`{}={v}` ist seit AGP {since_agp} Standard – Eintrag ist redundant", def.key),
                        )
                        .unnecessary()
                        .fix(remove_line(entry, true)),
                    );
                }
            }
            ValueRule::DeprecatedOptOut { value: v, note } => {
                if value == v {
                    out.push(
                        Issue::new(entry.value_range(), Severity::Warning, DEPRECATED_VALUE, format!("`{}={v}`: {note}", def.key))
                            .deprecated()
                            .fix(remove_line(entry, true)),
                    );
                }
            }
            ValueRule::Discouraged { value: v, note } => {
                if value == v {
                    out.push(
                        Issue::new(entry.value_range(), Severity::Hint, DISCOURAGED_VALUE, format!("`{}={v}`: {note}", def.key))
                            .fix(remove_line(entry, true)),
                    );
                }
            }
        }
    }
}

fn set_value(entry: &Entry, value: &str, preferred: bool) -> Fix {
    let edit = if entry.raw.has_separator || !entry.raw.separator_range().is_empty() {
        Edit::new(entry.value_range(), value)
    } else {
        Edit::new(entry.value_range(), format!("={value}"))
    };
    Fix::new(format!("Auf `{value}` setzen"), vec![edit], preferred)
}

fn invalid(entry: &Entry, message: String) -> Issue {
    let range = if entry.value_range().is_empty() { entry.key_range() } else { entry.value_range() };
    Issue::new(range, Severity::Error, INVALID_VALUE, message)
}

/// Prüft Typ/Enum/Pfad. Rückgabe `true`, wenn der Wert gültig ist (dann greifen wertabhängige Regeln).
fn check_value(entry: &Entry, def: &KeyDef, out: &mut Vec<Issue>) -> bool {
    let value = entry.value().trim();
    match def.ty {
        ValueType::Bool => {
            if value.eq_ignore_ascii_case("true") || value.eq_ignore_ascii_case("false") {
                return true;
            }
            let prefer_false = matches!(
                value.to_ascii_lowercase().as_str(),
                "no" | "n" | "0" | "off" | "disabled" | "disable" | "falsch" | "nein"
            );
            out.push(
                invalid(entry, format!("`{}` erwartet `true` oder `false`, gefunden `{value}`", def.key))
                    .fix(set_value(entry, "true", !prefer_false))
                    .fix(set_value(entry, "false", prefer_false)),
            );
            false
        }
        ValueType::Int { min } => match value.parse::<i64>() {
            Ok(n) if n >= min => true,
            Ok(_) => {
                out.push(
                    invalid(entry, format!("`{}` muss ≥ {min} sein, gefunden `{value}`", def.key))
                        .fix(set_value(entry, &min.to_string(), true)),
                );
                false
            }
            Err(_) => {
                out.push(invalid(entry, format!("`{}` erwartet eine ganze Zahl, gefunden `{value}`", def.key)));
                false
            }
        },
        ValueType::Enum(values) => {
            if values.contains(&value) {
                return true;
            }
            let case_match = values.iter().find(|v| v.eq_ignore_ascii_case(value));
            let mut issue = invalid(
                entry,
                format!("`{}` erwartet einen von `{}`, gefunden `{value}`", def.key, values.join("`, `")),
            );
            for v in values {
                let preferred = match case_match {
                    Some(m) => m == v,
                    None => def.default == Some(*v),
                };
                issue = issue.fix(set_value(entry, v, preferred));
            }
            out.push(issue);
            false
        }
        ValueType::Path | ValueType::PathList => match windows_path(entry, def) {
            Some(issue) => {
                out.push(issue);
                false
            }
            None => true,
        },
        ValueType::Text | ValueType::JvmArgs => true,
    }
}

/// `C:\Users\me` wird von Java zu `C:Usersme`; `C:\users` bricht wegen `\u` sogar das Laden ab.
fn windows_path(entry: &Entry, def: &KeyDef) -> Option<Issue> {
    let raw = entry.raw.raw_value();
    if !raw.split(',').any(|p| looks_like_windows_path(p.trim_start())) || !has_unescaped_backslash(&raw) {
        return None;
    }
    let mut issue = Issue::new(
        entry.value_range(),
        Severity::Error,
        UNESCAPED_WINDOWS_PATH,
        format!(
            "Unmaskierter Windows-Pfad in `{}`: Java liest `{}` – Backslashes verdoppeln oder `/` verwenden",
            def.key,
            entry.value()
        ),
    );
    // Über Fortsetzungen hinweg lässt sich der Wert nicht token-genau ersetzen.
    if !entry.raw.value_has_continuation() {
        issue = issue
            .fix(Fix::new("Backslashes maskieren", vec![Edit::new(entry.value_range(), escape_path(&raw))], true))
            .fix(Fix::new("In `/` umschreiben", vec![Edit::new(entry.value_range(), slash_path(&raw))], false));
    }
    Some(issue)
}

fn looks_like_windows_path(s: &str) -> bool {
    let b = s.as_bytes();
    match b {
        [d, b':', ..] | [d, b'\\', b':', ..] if d.is_ascii_alphabetic() => true,
        [b'\\', b'\\', ..] => true,
        _ => false,
    }
}

/// Läufe von Backslashes: `(start, länge)` in Zeichen-Indizes.
fn backslash_runs(chars: &[char]) -> Vec<(usize, usize)> {
    let mut runs = Vec::new();
    let mut i = 0;
    while i < chars.len() {
        if chars[i] == '\\' {
            let start = i;
            while i < chars.len() && chars[i] == '\\' {
                i += 1;
            }
            runs.push((start, i - start));
        } else {
            i += 1;
        }
    }
    runs
}

/// Ungerade Backslash-Läufe, außer dem maskierten Laufwerks-Doppelpunkt `\:`.
fn has_unescaped_backslash(raw: &str) -> bool {
    let chars: Vec<char> = raw.chars().collect();
    backslash_runs(&chars)
        .into_iter()
        .any(|(start, len)| len % 2 == 1 && !(len == 1 && chars.get(start + 1) == Some(&':')))
}

fn is_part_start(chars: &[char], idx: usize) -> bool {
    chars[..idx].iter().rev().find(|c| **c != ' ').is_none_or(|c| *c == ',')
}

/// Wie Android Studio: `C\:\\Users\\me\\Sdk`.
pub fn escape_path(raw: &str) -> String {
    let chars: Vec<char> = raw.chars().collect();
    let mut out = String::with_capacity(raw.len() + 8);
    let mut i = 0;
    while i < chars.len() {
        let c = chars[i];
        if c == '\\' {
            let start = i;
            while i < chars.len() && chars[i] == '\\' {
                i += 1;
            }
            let len = i - start;
            let escaped_colon = len == 1 && chars.get(i) == Some(&':');
            let n = if len % 2 == 1 && !escaped_colon { len + 1 } else { len };
            out.extend(std::iter::repeat_n('\\', n));
            continue;
        }
        if c == ':' && i >= 1 && chars[i - 1].is_ascii_alphabetic() && is_part_start(&chars, i - 1) {
            out.push_str("\\:");
        } else {
            out.push(c);
        }
        i += 1;
    }
    out
}

/// `C:/Users/me/Sdk`.
pub fn slash_path(raw: &str) -> String {
    let chars: Vec<char> = raw.chars().collect();
    let mut out = String::with_capacity(raw.len());
    let mut i = 0;
    while i < chars.len() {
        if chars[i] != '\\' {
            out.push(chars[i]);
            i += 1;
            continue;
        }
        let start = i;
        while i < chars.len() && chars[i] == '\\' {
            i += 1;
        }
        let len = i - start;
        if len == 1 && chars.get(i) == Some(&':') {
            continue; // `\:` → `:`
        }
        out.push_str(if len >= 2 && is_part_start(&chars, start) { "//" } else { "/" });
    }
    out
}
