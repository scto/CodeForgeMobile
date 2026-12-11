//! Doppelte Keys – verglichen auf dem dekodierten Key; Java behält den letzten Wert.

use std::collections::HashMap;

use super::line_of;
use crate::issue::{Edit, Fix, Issue, Severity};
use crate::parser::Parse;

pub const DUPLICATE_KEY: &str = "duplicate-key";

pub fn check(src: &str, parse: &Parse, out: &mut Vec<Issue>) {
    let mut first: HashMap<&str, usize> = HashMap::new();
    for (idx, entry) in parse.entries.iter().enumerate() {
        let Some(&first_idx) = first.get(entry.key()) else {
            first.insert(entry.key(), idx);
            continue;
        };
        let original = &parse.entries[first_idx];
        let line = line_of(src, original.raw.start) + 1;
        out.push(
            Issue::new(
                entry.key_range(),
                Severity::Warning,
                DUPLICATE_KEY,
                format!("Key `{}` doppelt (zuerst in Zeile {line}) – der letzte Wert gewinnt", entry.key()),
            )
            .related(original.key_range(), format!("zuerst definiert in Zeile {line}"))
            .fix(Fix::new("Diese Definition entfernen", vec![Edit::new(entry.line_range(), "")], true))
            .fix(Fix::new(
                format!("Frühere Definition (Zeile {line}) entfernen"),
                vec![Edit::new(original.line_range(), "")],
                false,
            )),
        );
    }
}
