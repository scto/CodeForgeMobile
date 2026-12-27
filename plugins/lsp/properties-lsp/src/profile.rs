//! Dateiprofil aus dem Dateinamen und Projektkontext (AGP-Version) für die Schema-Prüfung.

use std::path::{Path, PathBuf};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Profile {
    /// `gradle.properties` (Projekt, Modul, `~/.gradle`) – offene Key-Menge.
    Gradle,
    /// `local.properties` – offene Key-Menge, Pfad-Keys.
    Local,
    /// Jede andere `.properties`-Datei: nur Syntaxprüfung.
    Generic,
}

impl Profile {
    pub fn from_file_name(name: &str) -> Self {
        match name {
            "gradle.properties" => Profile::Gradle,
            "local.properties" => Profile::Local,
            _ => Profile::Generic,
        }
    }

    pub fn from_uri(uri: &str) -> Self {
        uri_to_path(uri)
            .as_deref()
            .and_then(Path::file_name)
            .and_then(|n| n.to_str())
            .map_or(Profile::Generic, Profile::from_file_name)
    }

    /// Diese Dateien liest Gradle/AGP über `Properties.load(InputStream)` → ISO-8859-1.
    pub fn is_latin1(self) -> bool {
        matches!(self, Profile::Gradle | Profile::Local)
    }
}

/// Projektkontext für versionsabhängige Regeln.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq)]
pub struct Context {
    /// Hauptversion des Android Gradle Plugins, falls ermittelbar.
    pub agp_major: Option<u32>,
}

/// `file://`-URI → Pfad (Prozent-Dekodierung für Leerzeichen und Umlaute).
pub fn uri_to_path(uri: &str) -> Option<PathBuf> {
    let rest = uri.strip_prefix("file://")?;
    let path = rest.split(['?', '#']).next().unwrap_or(rest);
    let bytes = path.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'%' && i + 2 < bytes.len() {
            let hex = std::str::from_utf8(&bytes[i + 1..i + 3]).unwrap_or("");
            if let Ok(v) = u8::from_str_radix(hex, 16) {
                out.push(v);
                i += 3;
                continue;
            }
        }
        out.push(bytes[i]);
        i += 1;
    }
    let s = String::from_utf8(out).ok()?;
    // Windows-URIs: file:///C:/… → C:/…
    let s = match s.as_bytes() {
        [b'/', d, b':', ..] if d.is_ascii_alphabetic() => s[1..].to_owned(),
        _ => s,
    };
    Some(PathBuf::from(s))
}

/// Best effort: AGP-Hauptversion aus `gradle/libs.versions.toml` in einem der übergeordneten Ordner.
pub fn detect_agp_major(file: &Path) -> Option<u32> {
    let mut dir = file.parent();
    for _ in 0..4 {
        let d = dir?;
        if let Ok(toml) = std::fs::read_to_string(d.join("gradle").join("libs.versions.toml")) {
            return agp_from_version_catalog(&toml);
        }
        dir = d.parent();
    }
    None
}

/// Sucht im `[versions]`-Block nach `agp`/`androidGradlePlugin`/`android-gradle-plugin`.
pub fn agp_from_version_catalog(toml: &str) -> Option<u32> {
    let mut in_versions = false;
    for line in toml.lines() {
        let line = line.trim();
        if line.starts_with('[') {
            in_versions = line == "[versions]";
            continue;
        }
        if !in_versions {
            continue;
        }
        // TOML, nicht .properties: hier ist `=` der einzige Trenner.
        let Some(eq) = line.find('=') else { continue };
        let (name, value) = (line[..eq].trim(), &line[eq + 1..]);
        if matches!(name, "agp" | "androidGradlePlugin" | "android-gradle-plugin" | "androidGradle" | "android-gradle") {
            let v = value.trim().trim_matches('"');
            return v.split('.').next()?.parse().ok();
        }
    }
    None
}
