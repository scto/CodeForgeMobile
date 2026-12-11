//! Alle Prüfungen eines Dokuments: Syntax, Duplikate, profilspezifisches Schema.

pub mod duplicates;
pub mod schema;
pub mod syntax;

use crate::issue::Issue;
use crate::parser::Parse;
use crate::profile::{Context, Profile};

pub fn analyze(src: &str, parse: &Parse, profile: Profile, ctx: Context) -> Vec<Issue> {
    let mut issues = Vec::new();
    syntax::check(src, parse, profile, &mut issues);
    duplicates::check(src, parse, &mut issues);
    schema::check(src, parse, profile, ctx, &mut issues);

    // Ein unmaskierter Windows-Pfad erklärt alle `useless-escape`-Hinweise darin – nur eine Meldung zeigen.
    let paths: Vec<_> = issues
        .iter()
        .filter(|i| i.code == schema::UNESCAPED_WINDOWS_PATH)
        .map(|i| i.range.clone())
        .collect();
    issues.retain(|i| {
        i.code != syntax::USELESS_ESCAPE || !paths.iter().any(|p| p.start <= i.range.start && i.range.end <= p.end)
    });
    issues.sort_by_key(|i| (i.range.start, i.range.end));
    issues
}

/// Nullbasierte Zeile eines Byte-Offsets (`\n`, `\r\n`, `\r`).
pub fn line_of(src: &str, offset: usize) -> usize {
    let bytes = &src.as_bytes()[..offset.min(src.len())];
    let mut line = 0;
    let mut i = 0;
    while i < bytes.len() {
        match bytes[i] {
            b'\n' => line += 1,
            b'\r' if bytes.get(i + 1) != Some(&b'\n') => line += 1,
            _ => {}
        }
        i += 1;
    }
    line
}
