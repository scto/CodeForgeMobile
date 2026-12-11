//! Escape-Dekodierung wie `Properties.loadConvert` – auf der bereits verbundenen logischen Zeile, damit
//! `\u00\⏎  41` gültig bleibt. Fehler werden mit Quellbereich gesammelt statt abzubrechen.

use std::ops::Range;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum EscapeProblem {
    /// `\u` ohne genau vier Hex-Ziffern – Java wirft `IllegalArgumentException`.
    MalformedUnicode,
    /// `\x` mit unbekanntem Zeichen: der Backslash wird still verworfen.
    Useless(char),
    /// Escape läuft über eine Zeilenfortsetzung (gültig, aber schwer lesbar).
    SpansLines,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct EscapeIssue {
    pub problem: EscapeProblem,
    /// Quellbereich: Backslash bis Ende der untersuchten Zeichen.
    pub range: Range<usize>,
    /// Offset des einleitenden Backslashs.
    pub backslash: usize,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct Decoded {
    pub text: String,
    pub issues: Vec<EscapeIssue>,
}

fn end_of(chars: &[(usize, char)], idx: usize) -> usize {
    let (o, c) = chars[idx];
    o + c.len_utf8()
}

/// Zeichen, deren Maskierung sinnvoll ist (kein Hinweis `useless-escape`).
fn meaningful_escape(c: char) -> bool {
    matches!(c, 't' | 'n' | 'r' | 'f' | 'u' | '\\' | '=' | ':' | '#' | '!' | ' ' | '\t' | '\x0c')
}

pub fn decode(chars: &[(usize, char)]) -> Decoded {
    let mut out = Decoded::default();
    let mut units: Vec<u16> = Vec::new();
    let flush = |units: &mut Vec<u16>, text: &mut String| {
        if !units.is_empty() {
            text.extend(char::decode_utf16(units.drain(..)).map(|r| r.unwrap_or('\u{FFFD}')));
        }
    };
    let mut i = 0;
    while i < chars.len() {
        let (off, c) = chars[i];
        if c != '\\' {
            flush(&mut units, &mut out.text);
            out.text.push(c);
            i += 1;
            continue;
        }
        let Some(&(_, e)) = chars.get(i + 1) else {
            // Ungerader Backslash am Ende kann nur nach Fortsetzungs-Entfernung entstehen; Java ignoriert ihn.
            i += 1;
            continue;
        };
        if e == 'u' {
            let digits: Vec<char> = chars[i + 2..chars.len().min(i + 6)].iter().map(|&(_, c)| c).collect();
            let valid = digits.len() == 4 && digits.iter().all(char::is_ascii_hexdigit);
            let last = i + 1 + digits.len();
            let range = off..end_of(chars, last);
            if valid {
                let hex: String = digits.iter().collect();
                // Gültig geprüft: vier Hex-Ziffern passen immer in u16.
                units.push(u16::from_str_radix(&hex, 16).unwrap_or(0xFFFD));
                if chars[i..=last].windows(2).any(|w| w[0].0 + w[0].1.len_utf8() != w[1].0) {
                    out.issues.push(EscapeIssue { problem: EscapeProblem::SpansLines, range, backslash: off });
                }
                i = last + 1;
            } else {
                flush(&mut units, &mut out.text);
                out.issues.push(EscapeIssue { problem: EscapeProblem::MalformedUnicode, range, backslash: off });
                // Weiterlesen wie Text, damit der Rest dekodiert bleibt.
                out.text.push('u');
                i += 2;
            }
            continue;
        }
        flush(&mut units, &mut out.text);
        out.text.push(match e {
            't' => '\t',
            'n' => '\n',
            'r' => '\r',
            'f' => '\x0c',
            other => other,
        });
        if !meaningful_escape(e) {
            out.issues.push(EscapeIssue {
                problem: EscapeProblem::Useless(e),
                range: off..end_of(chars, i + 1),
                backslash: off,
            });
        }
        i += 2;
    }
    flush(&mut units, &mut out.text);
    out
}
