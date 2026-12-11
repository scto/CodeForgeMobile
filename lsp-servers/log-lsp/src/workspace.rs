//! Workspace-Index (Basename → Pfade) und Auflösung von Stack-Frames/Build-Pfaden auf Dateien.

use std::collections::HashMap;
use std::path::{Component, Path, PathBuf};

use crate::classify::LineKind;
use crate::frames::{parse_build_path, parse_java_frame};

const SKIP_DIRS: &[&str] = &["build", ".gradle", ".idea", ".git", ".cxx", "node_modules", "target", ".kotlin"];
const EXTENSIONS: &[&str] = &["kt", "java", "kts", "xml", "gradle", "c", "cc", "cpp", "h", "hpp"];
const MAX_FILES: usize = 200_000;

#[derive(Debug, Default)]
pub struct WorkspaceIndex {
    by_name: HashMap<Box<str>, Vec<PathBuf>>,
    files: usize,
}

impl WorkspaceIndex {
    /// Durchsucht die Wurzeln (blockierend → im Server per `spawn_blocking`).
    pub fn build(roots: &[PathBuf]) -> Self {
        let mut idx = Self::default();
        let mut stack: Vec<PathBuf> = roots.to_vec();
        while let Some(dir) = stack.pop() {
            let Ok(rd) = std::fs::read_dir(&dir) else { continue };
            for entry in rd.flatten() {
                let Ok(ft) = entry.file_type() else { continue };
                let name = entry.file_name();
                let name = name.to_string_lossy();
                if ft.is_dir() {
                    if !SKIP_DIRS.contains(&name.as_ref()) {
                        stack.push(entry.path());
                    }
                } else if ft.is_file() {
                    let ext = name.rsplit_once('.').map(|(_, e)| e).unwrap_or("");
                    if EXTENSIONS.contains(&ext) {
                        idx.by_name.entry(name.as_ref().into()).or_default().push(entry.path());
                        idx.files += 1;
                        if idx.files >= MAX_FILES {
                            return idx;
                        }
                    }
                }
            }
        }
        for v in idx.by_name.values_mut() {
            v.sort();
        }
        idx
    }

    pub fn file_count(&self) -> usize {
        self.files
    }

    pub fn by_basename(&self, name: &str) -> &[PathBuf] {
        self.by_name.get(name).map_or(&[], Vec::as_slice)
    }

    /// Frame-Datei + Paket → Kandidaten. Paketpfad bevorzugt, sonst alle gleichnamigen Dateien.
    pub fn resolve_frame(&self, file: &str, package: &str) -> Vec<PathBuf> {
        let all = self.by_basename(file);
        if package.is_empty() || all.len() <= 1 {
            return all.to_vec();
        }
        let pkg: PathBuf = package.split('.').collect();
        let preferred: Vec<PathBuf> =
            all.iter().filter(|p| p.parent().is_some_and(|d| d.ends_with(&pkg))).cloned().collect();
        if preferred.is_empty() { all.to_vec() } else { preferred }
    }

    /// Absoluter Pfad aus Build-Ausgaben: existiert er, direkt; sonst längstes passendes Pfadsuffix
    /// (Build lief auf einem anderen Rechner/CI).
    pub fn resolve_path(&self, raw: &str) -> Vec<PathBuf> {
        let p = Path::new(raw);
        if p.is_absolute() && p.is_file() {
            return vec![p.to_path_buf()];
        }
        let Some(name) = p.file_name().and_then(|n| n.to_str()) else { return Vec::new() };
        let comps: Vec<Component<'_>> = p.components().collect();
        let mut best = 0usize;
        let mut out = Vec::new();
        for cand in self.by_basename(name) {
            let score = cand.components().rev().zip(comps.iter().rev()).take_while(|(a, b)| a == *b).count();
            if score > best {
                best = score;
                out.clear();
            }
            if score == best {
                out.push(cand.clone());
            }
        }
        out
    }
}

/// Ein verlinkbarer Verweis in einer Logzeile.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LineRef {
    /// Byte-Bereich in der Zeile.
    pub span: (usize, usize),
    /// Anzeige, z. B. `MainActivity.kt:42`.
    pub label: String,
    /// 0-basierte Zielzeile und -spalte.
    pub line0: u32,
    pub col0: u32,
    pub target: RefTarget,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum RefTarget {
    Frame { file: String, package: String },
    Path(String),
}

/// Zerlegt eine schon klassifizierte Zeile in einen Verweis (Frames, `e:`/javac/AAPT2-Pfade).
pub fn line_ref(kind: LineKind, line: &str) -> Option<LineRef> {
    match kind {
        LineKind::Frame => {
            let f = parse_java_frame(line)?;
            if !f.is_linkable() {
                return None;
            }
            let ln = f.line?;
            Some(LineRef {
                span: f.span,
                label: line[f.span.0..f.span.1].to_string(),
                line0: ln.saturating_sub(1),
                col0: 0,
                target: RefTarget::Frame { file: f.file.to_string(), package: f.package().to_string() },
            })
        }
        k if k.is_build_error() => {
            let p = parse_build_path(line)?;
            Some(LineRef {
                span: p.span,
                label: line[p.span.0..p.span.1].to_string(),
                line0: p.line.saturating_sub(1),
                col0: p.col.map_or(0, |c| c.saturating_sub(1)),
                target: RefTarget::Path(p.path.to_string()),
            })
        }
        _ => None,
    }
}

/// Löst einen Verweis über den Workspace-Index auf.
pub fn resolve(ws: &WorkspaceIndex, r: &LineRef) -> Vec<PathBuf> {
    match &r.target {
        RefTarget::Frame { file, package } => ws.resolve_frame(file, package),
        RefTarget::Path(p) => ws.resolve_path(p),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn resolve_by_package_and_suffix() {
        let root = std::env::temp_dir().join(format!("log-lsp-ws-{}", std::process::id()));
        let a = root.join("app/src/main/java/com/example/app");
        let b = root.join("lib/src/main/java/com/other");
        let skip = root.join("app/build/generated/com/example/app");
        for d in [&a, &b, &skip] {
            std::fs::create_dir_all(d).unwrap();
        }
        std::fs::write(a.join("MainActivity.kt"), "x").unwrap();
        std::fs::write(b.join("MainActivity.kt"), "x").unwrap();
        std::fs::write(skip.join("MainActivity.kt"), "x").unwrap();
        let ws = WorkspaceIndex::build(std::slice::from_ref(&root));
        assert_eq!(ws.by_basename("MainActivity.kt").len(), 2);
        assert_eq!(ws.resolve_frame("MainActivity.kt", "com.example.app"), vec![a.join("MainActivity.kt")]);
        assert_eq!(ws.resolve_frame("MainActivity.kt", "org.unknown").len(), 2);
        let r = ws.resolve_path("/ci/work/app/src/main/java/com/example/app/MainActivity.kt");
        assert_eq!(r, vec![a.join("MainActivity.kt")]);
        std::fs::remove_dir_all(&root).unwrap();
    }
}
