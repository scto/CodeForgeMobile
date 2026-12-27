//! Key- und Value-Completion aus dem Profil-Schema.

use crate::issue::Edit;
use crate::lexer::is_ws;
use crate::parser::Parse;
use crate::profile::Profile;
use crate::schema::{KeyDef, Schema, Status, ValueType};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum CandidateKind {
    Key,
    Value,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Candidate {
    pub label: String,
    pub kind: CandidateKind,
    pub detail: Option<String>,
    pub documentation: Option<String>,
    pub edit: Edit,
    pub deprecated: bool,
    pub sort_text: String,
}

const JVM_OPTIONS: &[(&str, &str)] = &[
    ("-Xmx2048m", "Maximaler Heap (2 GB)"),
    ("-Xmx4g", "Maximaler Heap (4 GB)"),
    ("-Xms512m", "Start-Heap"),
    ("-XX:MaxMetaspaceSize=512m", "Obergrenze für Metaspace"),
    ("-XX:+UseParallelGC", "Parallel-GC (schnellere Builds)"),
    ("-XX:+HeapDumpOnOutOfMemoryError", "Heap-Dump bei OOM"),
    ("-Dfile.encoding=UTF-8", "Standard-Zeichensatz UTF-8"),
];

pub fn complete(src: &str, parse: &Parse, profile: Profile, offset: usize) -> Vec<Candidate> {
    let Some(schema) = Schema::for_profile(profile) else { return Vec::new() };
    let offset = offset.min(src.len());
    if parse.in_comment(offset) {
        return Vec::new();
    }
    let Some(entry) = parse.entry_at(offset) else {
        // Leere Zeile: alle Keys, eingefügt an der Cursorposition.
        return key_candidates(&schema, parse, "", offset..offset, true);
    };
    let key_range = entry.key_range();
    if offset <= key_range.end {
        let prefix = &src[key_range.start..offset];
        let needs_separator = entry.raw.separator_range().is_empty() && entry.value_range().is_empty();
        return key_candidates(&schema, parse, prefix, key_range, needs_separator);
    }
    let Some(def) = schema.get(entry.key()) else { return Vec::new() };
    let value_range = entry.value_range();
    if offset < value_range.start {
        // Cursor im Trenner: nur hinter `=`/`:` sinnvoll.
        if !src[key_range.end..offset].contains(['=', ':']) {
            return Vec::new();
        }
        return value_candidates(def, "", offset..offset);
    }
    match def.ty {
        ValueType::JvmArgs => {
            let word_start = src[value_range.start..offset]
                .char_indices()
                .rev()
                .find(|&(_, c)| is_ws(c))
                .map_or(value_range.start, |(i, c)| value_range.start + i + c.len_utf8());
            let word_end = src[offset..value_range.end]
                .char_indices()
                .find(|&(_, c)| is_ws(c))
                .map_or(value_range.end, |(i, _)| offset + i);
            value_candidates(def, &src[word_start..offset], word_start..word_end)
        }
        _ => value_candidates(def, &src[value_range.start..offset], value_range),
    }
}

fn key_detail(def: &KeyDef) -> String {
    match def.default {
        Some(d) => format!("{} · Standard: {d}", def.ty.label()),
        None => def.ty.label(),
    }
}

fn key_doc(def: &KeyDef) -> String {
    let status = match def.status {
        Status::Active => String::new(),
        Status::Deprecated { replacement: Some(r), note } => format!("\n\n**Veraltet** ({note}) – Ersatz: `{r}`"),
        Status::Deprecated { replacement: None, note } => format!("\n\n**Veraltet**: {note}"),
        Status::Removed { note, .. } => format!("\n\n**Entfernt**: {note}"),
    };
    format!("`{}` ({})\n\n{}{status}", def.key, key_detail(def), def.doc)
}

fn key_candidates(
    schema: &Schema,
    parse: &Parse,
    prefix: &str,
    range: std::ops::Range<usize>,
    needs_separator: bool,
) -> Vec<Candidate> {
    let lower = prefix.to_ascii_lowercase();
    schema
        .keys
        .iter()
        .filter(|d| d.key.to_ascii_lowercase().starts_with(&lower))
        .filter(|d| match d.status {
            Status::Active => true,
            // Entfernte Keys nie anbieten, veraltete nur bei eindeutigem Präfix über den Namensraum hinaus.
            Status::Removed { .. } => false,
            Status::Deprecated { .. } => prefix.len() > schema.namespace_len(d.key),
        })
        .map(|d| {
            let present = parse.entry(d.key).is_some();
            let rank = match (d.is_deprecated(), present) {
                (false, false) => '0',
                (false, true) => '1',
                (true, _) => '9',
            };
            Candidate {
                label: d.key.to_owned(),
                kind: CandidateKind::Key,
                detail: Some(if present { format!("{} · bereits gesetzt", key_detail(d)) } else { key_detail(d) }),
                documentation: Some(key_doc(d)),
                edit: Edit::new(range.clone(), if needs_separator { format!("{}=", d.key) } else { d.key.to_owned() }),
                deprecated: d.is_deprecated(),
                sort_text: format!("{rank}{}", d.key),
            }
        })
        .collect()
}

fn value_candidates(def: &KeyDef, prefix: &str, range: std::ops::Range<usize>) -> Vec<Candidate> {
    let values: Vec<(&str, Option<&str>)> = match def.ty {
        ValueType::Bool => vec![("true", None), ("false", None)],
        ValueType::Enum(values) => values.iter().map(|v| (*v, None)).collect(),
        ValueType::JvmArgs => JVM_OPTIONS.iter().map(|(v, d)| (*v, Some(*d))).collect(),
        ValueType::Int { .. } | ValueType::Text | ValueType::Path | ValueType::PathList => Vec::new(),
    };
    let lower = prefix.to_ascii_lowercase();
    values
        .into_iter()
        .enumerate()
        .filter(|(_, (v, _))| v.to_ascii_lowercase().starts_with(&lower))
        .map(|(i, (v, doc))| {
            let is_default = def.default.is_some_and(|d| d.split_whitespace().next() == Some(v));
            Candidate {
                label: v.to_owned(),
                kind: CandidateKind::Value,
                detail: Some(if is_default { format!("{} · Standard", def.key) } else { def.key.to_owned() }),
                documentation: doc.map(str::to_owned),
                edit: Edit::new(range.clone(), v),
                deprecated: false,
                sort_text: format!("{i:02}"),
            }
        })
        .collect()
}
