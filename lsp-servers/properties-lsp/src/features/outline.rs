//! Gliederung, Hover, Faltung und Formatierung.

use std::ops::Range;

use crate::parser::{Entry, Parse};
use crate::profile::Profile;
use crate::schema::{KeyDef, Schema, Status};

/// Ein Eintrag der Gliederung (Byte-Bereiche; die Umrechnung macht der Server).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Symbol {
    pub name: String,
    pub detail: Option<String>,
    pub range: Range<usize>,
    pub selection: Range<usize>,
    pub children: Vec<Symbol>,
}

fn short(value: &str) -> String {
    let v: String = value.chars().take(60).collect();
    if v.len() < value.len() { format!("{v}…") } else { v }
}

fn entry_symbol(e: &Entry, name: String) -> Symbol {
    Symbol {
        name,
        detail: (!e.value().is_empty()).then(|| short(e.value())),
        range: e.range(),
        selection: e.key_range(),
        children: Vec::new(),
    }
}

/// Keys gruppiert nach erstem Namensteil (`org.gradle.*` → „org“ ist zu grob: Gruppen über die ersten
/// zwei Teile, wenn es sie gibt, sonst den ersten). Gruppen mit nur einem Key bleiben flach.
pub fn symbols(parse: &Parse) -> Vec<Symbol> {
    fn group_of(key: &str) -> Option<String> {
        let parts: Vec<&str> = key.split('.').collect();
        match parts.len() {
            0 | 1 => None,
            2 => Some(parts[0].to_string()),
            _ => Some(format!("{}.{}", parts[0], parts[1])),
        }
    }
    let mut out: Vec<Symbol> = Vec::new();
    let mut groups: Vec<(String, usize)> = Vec::new(); // Gruppenname → Index in out
    for e in &parse.entries {
        let key = e.key().to_string();
        match group_of(&key) {
            Some(g) if parse.entries.iter().filter(|o| group_of(o.key()).as_deref() == Some(g.as_str())).count() > 1 => {
                let child = entry_symbol(e, key[g.len() + 1..].to_string());
                if let Some(&(_, i)) = groups.iter().find(|(n, _)| *n == g) {
                    let sym = &mut out[i];
                    sym.range.end = sym.range.end.max(child.range.end);
                    sym.children.push(child);
                } else {
                    groups.push((g.clone(), out.len()));
                    out.push(Symbol {
                        name: format!("{g}.*"),
                        detail: None,
                        range: child.range.clone(),
                        selection: child.selection.start..child.selection.start,
                        children: vec![child],
                    });
                }
            }
            _ => out.push(entry_symbol(e, key)),
        }
    }
    for s in &mut out {
        if !s.children.is_empty() {
            s.detail = Some(format!("{} Einträge", s.children.len()));
        }
    }
    out
}

pub fn key_doc(def: &KeyDef) -> String {
    let mut md = format!("**`{}`** · {}", def.key, def.ty.label());
    if let Some(d) = def.default {
        md.push_str(&format!(" · Standard `{d}`"));
    }
    md.push_str("\n\n");
    md.push_str(def.doc);
    match def.status {
        Status::Active => {}
        Status::Deprecated { replacement, note } => {
            md.push_str("\n\n**Veraltet.** ");
            md.push_str(note);
            if let Some(r) = replacement {
                md.push_str(&format!(" Ersatz: `{r}`."));
            }
        }
        Status::Removed { since_agp, note } => {
            md.push_str("\n\n**Entfernt");
            if let Some(v) = since_agp {
                md.push_str(&format!(" ab AGP {v}"));
            }
            md.push_str(".** ");
            md.push_str(note);
        }
    }
    md
}

/// Hover: Doku zum Key aus dem Profil; auf dem Wert der dekodierte Text, wenn er sich vom Quelltext
/// unterscheidet (Escapes, `\uXXXX`, Fortsetzungen). Liefert Markdown und Byte-Bereich.
pub fn hover(src: &str, parse: &Parse, profile: Profile, offset: usize) -> Option<(String, Range<usize>)> {
    let e = parse.entry_at(offset)?;
    let kr = e.key_range();
    let vr = e.value_range();
    if offset <= kr.end {
        let schema = Schema::for_profile(profile);
        let def = schema.and_then(|s| s.get(e.key()));
        let mut md = match def {
            Some(d) => key_doc(d),
            None => format!("**`{}`**", e.key()),
        };
        let dups = parse.entries.iter().filter(|o| o.key() == e.key()).count();
        if dups > 1 {
            md.push_str(&format!("\n\n{dups}× definiert – der letzte Eintrag gilt."));
        }
        if src.get(kr.clone()) != Some(e.key()) {
            md.push_str(&format!("\n\nDekodiert: `{}`", e.key()));
        }
        return Some((md, kr));
    }
    if vr.start <= offset && offset <= vr.end.max(vr.start) {
        let raw = src.get(vr.clone()).unwrap_or_default();
        if raw != e.value() {
            let shown = e.value().replace('`', "\\`");
            return Some((format!("Wert (dekodiert):\n```\n{shown}\n```"), vr));
        }
    }
    None
}

/// Faltbereiche in Zeilen: Kommentarblöcke (≥ 2 Zeilen) und Einträge mit Fortsetzungszeilen.
/// `line_of` rechnet Byte-Offsets in Zeilen um. Rückgabe: (Start, Ende, ist Kommentar).
pub fn folding(parse: &Parse, line_of: impl Fn(usize) -> u32) -> Vec<(u32, u32, bool)> {
    let mut out = Vec::new();
    let mut run: Option<(u32, u32)> = None;
    for c in &parse.comments {
        let l = line_of(c.start);
        run = match run {
            Some((s, e)) if l == e + 1 => Some((s, l)),
            Some((s, e)) => {
                if e > s {
                    out.push((s, e, true));
                }
                Some((l, l))
            }
            None => Some((l, l)),
        };
    }
    if let Some((s, e)) = run
        && e > s
    {
        out.push((s, e, true));
    }
    for e in &parse.entries {
        let (s, end) = (line_of(e.raw.start), line_of(e.raw.content_end));
        if end > s {
            out.push((s, end, false));
        }
    }
    out.sort();
    out
}

/// Formatierung ohne Bedeutungsänderung: führender Leerraum vor Keys und Kommentaren weg,
/// Trenner als `key=value` (Leerraum um den Trenner ist laut `java.util.Properties` bedeutungslos),
/// höchstens eine Leerzeile in Folge, genau ein Zeilenumbruch am Ende. Leerraum am Ende eines Werts
/// ist Teil des Werts und bleibt; Einträge mit Fortsetzungszeilen bleiben unverändert.
pub fn format(src: &str, parse: &Parse) -> String {
    let mut out = String::with_capacity(src.len());
    let mut pos = 0usize;
    let mut blank_run = 0usize;
    let mut entries = parse.entries.iter().peekable();
    let push_line = |out: &mut String, line: &str, blank_run: &mut usize| {
        if line.trim().is_empty() {
            *blank_run += 1;
            if *blank_run <= 1 && !out.is_empty() {
                out.push('\n');
            }
        } else {
            *blank_run = 0;
            out.push_str(line);
            out.push('\n');
        }
    };
    while pos < src.len() {
        if let Some(e) = entries.peek()
            && e.raw.line_start == pos
        {
            let e = entries.next().unwrap();
            let end = e.raw.end;
            if !e.raw.continuations.is_empty() {
                let body = src[e.raw.start..e.raw.content_end].to_string();
                push_line(&mut out, &body, &mut blank_run);
            } else {
                let key_src = &src[e.key_range()];
                let vr = e.value_range();
                let value_src = if vr.start < e.raw.content_end { &src[vr.start..e.raw.content_end] } else { "" };
                let line = if e.raw.has_separator || !value_src.is_empty() {
                    format!("{key_src}={value_src}")
                } else {
                    key_src.to_string()
                };
                push_line(&mut out, &line, &mut blank_run);
            }
            pos = end;
            continue;
        }
        let line_end = src[pos..].find('\n').map_or(src.len(), |i| pos + i + 1);
        let line = src[pos..line_end].trim_end_matches(['\n', '\r']);
        let trimmed = line.trim_start();
        // Kommentare: führenden Leerraum entfernen, Rest unverändert (inkl. Endleerraum egal → kürzen)
        push_line(&mut out, trimmed.trim_end(), &mut blank_run);
        pos = line_end;
    }
    while out.ends_with("\n\n") {
        out.pop();
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::parser::parse;

    const SRC: &str = "# Gradle\n# zweite Zeile\norg.gradle.jvmargs = -Xmx2g\n  org.gradle.parallel:true\n\n\n\nandroid.useAndroidX=true\nfoo bar\nmulti=a\\\n   b\nkey=wert mit Ende   \n";

    #[test]
    fn groups_symbols_by_namespace() {
        let p = parse(SRC);
        let s = symbols(&p);
        let names: Vec<&str> = s.iter().map(|x| x.name.as_str()).collect();
        assert_eq!(names, ["org.gradle.*", "android.useAndroidX", "foo", "multi", "key"]);
        assert_eq!(s[0].children.len(), 2);
        assert_eq!(s[0].children[0].name, "jvmargs");
    }

    #[test]
    fn formats_without_changing_values() {
        let p = parse(SRC);
        let out = format(SRC, &p);
        assert_eq!(
            out,
            "# Gradle\n# zweite Zeile\norg.gradle.jvmargs=-Xmx2g\norg.gradle.parallel=true\n\nandroid.useAndroidX=true\nfoo=bar\nmulti=a\\\n   b\nkey=wert mit Ende   \n"
        );
        let again = format(&out, &parse(&out));
        assert_eq!(again, out, "idempotent");
        // Werte identisch
        let a = parse(SRC);
        let b = parse(&out);
        let kv = |p: &Parse| p.entries.iter().map(|e| (e.key().to_string(), e.value().to_string())).collect::<Vec<_>>();
        assert_eq!(kv(&a), kv(&b));
    }

    #[test]
    fn folds_comments_and_continuations() {
        let p = parse(SRC);
        let line_of = |b: usize| SRC[..b].matches('\n').count() as u32;
        let f = folding(&p, line_of);
        assert!(f.contains(&(0, 1, true)));
        assert!(f.iter().any(|&(s, e, c)| !c && e == s + 1));
    }

    #[test]
    fn hover_shows_schema_doc_and_decoded_value() {
        let src = "org.gradle.parallel=true\nname=\\u00e4b\n";
        let p = parse(src);
        let (md, _) = hover(src, &p, Profile::Gradle, 3).unwrap();
        assert!(md.contains("org.gradle.parallel"));
        let off = src.find("\\u").unwrap() + 1;
        let (md, _) = hover(src, &p, Profile::Gradle, off).unwrap();
        assert!(md.contains("äb"));
    }
}
