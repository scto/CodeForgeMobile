//! Schema-Tabellen je Dateiprofil.

pub mod gradle;
pub mod local;

use crate::profile::Profile;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ValueType {
    Bool,
    Int { min: i64 },
    Enum(&'static [&'static str]),
    Text,
    /// JVM-Argumente (`-Xmx…`).
    JvmArgs,
    /// Dateisystempfad – Windows-Backslash-Falle prüfen.
    Path,
    /// Komma-getrennte Pfadliste.
    PathList,
}

impl ValueType {
    pub fn label(self) -> String {
        match self {
            ValueType::Bool => "bool".into(),
            ValueType::Int { min } => format!("int ≥ {min}"),
            ValueType::Enum(values) => values.join(" | "),
            ValueType::Text => "string".into(),
            ValueType::JvmArgs => "JVM-Argumente".into(),
            ValueType::Path => "Pfad".into(),
            ValueType::PathList => "Pfadliste (Komma)".into(),
        }
    }

    pub fn is_path(self) -> bool {
        matches!(self, ValueType::Path | ValueType::PathList)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Status {
    Active,
    /// Veraltet; optional mit Ersatz-Key (Quick-Fix „Key ersetzen“).
    Deprecated { replacement: Option<&'static str>, note: &'static str },
    /// Entfernt bzw. führt ab `since_agp` zum Build-Fehler. `None` = ohne Versionsbezug entfernt.
    Removed { since_agp: Option<u32>, note: &'static str },
}

/// Wertabhängiger Hinweis, z. B. `android.useAndroidX=true` ist ab AGP 9 Standard.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ValueRule {
    /// Wert `value` entspricht ab `since_agp` dem Standard → Eintrag redundant.
    RedundantDefault { value: &'static str, since_agp: u32 },
    /// Wert `value` ist ein veraltetes Opt-out.
    DeprecatedOptOut { value: &'static str, note: &'static str },
    /// Wert `value` ist erlaubt, aber meist ungünstig.
    Discouraged { value: &'static str, note: &'static str },
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct KeyDef {
    pub key: &'static str,
    pub ty: ValueType,
    pub default: Option<&'static str>,
    pub doc: &'static str,
    pub status: Status,
    pub rules: &'static [ValueRule],
}

impl KeyDef {
    pub const fn new(key: &'static str, ty: ValueType, doc: &'static str) -> Self {
        Self { key, ty, default: None, doc, status: Status::Active, rules: &[] }
    }

    pub const fn default(mut self, d: &'static str) -> Self {
        self.default = Some(d);
        self
    }

    pub const fn status(mut self, s: Status) -> Self {
        self.status = s;
        self
    }

    pub const fn rules(mut self, r: &'static [ValueRule]) -> Self {
        self.rules = r;
        self
    }

    pub fn is_deprecated(&self) -> bool {
        !matches!(self.status, Status::Active)
    }
}

/// Schema eines Profils.
#[derive(Debug, Clone, Copy)]
pub struct Schema {
    pub keys: &'static [KeyDef],
    /// Namensräume, in denen ein unbekannter Key mit kleinem Abstand als Tippfehler gilt.
    pub namespaces: &'static [&'static str],
}

impl Schema {
    pub fn for_profile(profile: Profile) -> Option<Schema> {
        match profile {
            Profile::Gradle => Some(gradle::SCHEMA),
            Profile::Local => Some(local::SCHEMA),
            Profile::Generic => None,
        }
    }

    pub fn get(&self, key: &str) -> Option<&'static KeyDef> {
        self.keys.iter().find(|d| d.key == key)
    }

    /// Länge des längsten Namensraums, mit dem `key` beginnt.
    pub fn namespace_len(&self, key: &str) -> usize {
        self.namespaces.iter().filter(|ns| key.starts_with(*ns)).map(|ns| ns.len()).max().unwrap_or(0)
    }

    /// Ähnlichster bekannter Key (Levenshtein ≤ 2, Groß-/Kleinschreibung ignoriert) für Keys in einem
    /// bekannten Namensraum.
    pub fn suggest(&self, key: &str) -> Option<&'static str> {
        let lower = key.to_ascii_lowercase();
        if !self.namespaces.iter().any(|ns| lower.starts_with(&ns.to_ascii_lowercase())) {
            return None;
        }
        self.keys
            .iter()
            .filter(|d| !matches!(d.status, Status::Removed { .. }))
            .map(|d| (levenshtein(&lower, &d.key.to_ascii_lowercase()), d.key))
            .filter(|&(dist, _)| dist <= 2)
            .min_by_key(|&(dist, _)| dist)
            .map(|(_, k)| k)
    }
}

pub fn levenshtein(a: &str, b: &str) -> usize {
    let b: Vec<char> = b.chars().collect();
    let mut prev: Vec<usize> = (0..=b.len()).collect();
    let mut cur = vec![0; b.len() + 1];
    for (i, ca) in a.chars().enumerate() {
        cur[0] = i + 1;
        for (j, &cb) in b.iter().enumerate() {
            let cost = usize::from(ca != cb);
            cur[j + 1] = (prev[j] + cost).min(prev[j + 1] + 1).min(cur[j] + 1);
        }
        std::mem::swap(&mut prev, &mut cur);
    }
    prev[b.len()]
}
