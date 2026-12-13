//! Workspace-Index: `Lcom/…;` → Datei + Range der `.class`-Zeile, Member → Range.
//!
//! Klassenname kommt aus der `.class`-Zeile (nicht aus dem Pfad). Offene Dokumente haben Vorrang
//! vor dem Stand auf der Festplatte.

use std::path::{Path, PathBuf};

use dashmap::{DashMap, DashSet};
use ropey::Rope;
use tower_lsp_server::ls_types::{Location, Range, Uri};

use crate::ast::FileModel;
use crate::line_index;
use crate::parser::parse;

#[derive(Debug, Clone)]
pub struct MemberEntry {
    pub name: String,
    /// Prototyp (Methode) bzw. Typ (Feld)
    pub sig: String,
    pub range: Range,
}

#[derive(Debug, Clone)]
pub struct ClassEntry {
    pub uri: Uri,
    pub range: Range,
    pub methods: Vec<MemberEntry>,
    pub fields: Vec<MemberEntry>,
}

impl ClassEntry {
    pub fn location(&self) -> Location {
        Location::new(self.uri.clone(), self.range)
    }
}

#[derive(Debug, Default)]
pub struct WorkspaceIndex {
    classes: DashMap<String, ClassEntry>,
    by_file: DashMap<Uri, Vec<String>>,
    open: DashSet<Uri>,
}

pub fn entry_from_model(uri: &Uri, model: &FileModel, rope: &Rope) -> Option<(String, ClassEntry)> {
    let class = model.class.as_ref()?;
    let methods = model
        .methods
        .iter()
        .map(|m| MemberEntry { name: m.name.clone(), sig: m.proto.clone(), range: line_index::range(rope, m.name_range) })
        .collect();
    let fields = model
        .fields
        .iter()
        .map(|f| MemberEntry { name: f.name.clone(), sig: f.ty.clone(), range: line_index::range(rope, f.name_range) })
        .collect();
    Some((
        class.desc.clone(),
        ClassEntry { uri: uri.clone(), range: line_index::range(rope, class.range), methods, fields },
    ))
}

impl WorkspaceIndex {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn len(&self) -> usize {
        self.classes.len()
    }

    pub fn is_empty(&self) -> bool {
        self.classes.is_empty()
    }

    /// Alle bekannten Klassendeskriptoren, sortiert.
    pub fn class_names(&self) -> Vec<String> {
        let mut v: Vec<String> = self.classes.iter().map(|e| e.key().clone()).collect();
        v.sort();
        v
    }

    pub fn get(&self, desc: &str) -> Option<ClassEntry> {
        self.classes.get(desc).map(|e| e.value().clone())
    }

    pub fn set_open(&self, uri: &Uri, open: bool) {
        if open {
            self.open.insert(uri.clone());
        } else {
            self.open.remove(uri);
        }
    }

    pub fn is_open(&self, uri: &Uri) -> bool {
        self.open.contains(uri)
    }

    pub fn remove_file(&self, uri: &Uri) {
        if let Some((_, old)) = self.by_file.remove(uri) {
            for desc in old {
                self.classes.remove_if(&desc, |_, e| e.uri == *uri);
            }
        }
    }

    /// Datei aus einem bereits geparsten Modell eintragen (offene Dokumente).
    pub fn update_from_model(&self, uri: &Uri, model: &FileModel, rope: &Rope) {
        self.remove_file(uri);
        if let Some((desc, entry)) = entry_from_model(uri, model, rope) {
            self.classes.insert(desc.clone(), entry);
            self.by_file.insert(uri.clone(), vec![desc]);
        }
    }

    /// Datei vom Datenträger eintragen; offene Dokumente werden nicht überschrieben.
    pub fn update_from_disk(&self, uri: &Uri, text: &str) {
        if self.is_open(uri) {
            return;
        }
        let p = parse(text);
        let model = FileModel::build(&p.syntax());
        let rope = Rope::from_str(text);
        // Eine Klasse aus einem offenen Dokument hat Vorrang.
        if let Some(desc) = model.class.as_ref().map(|c| c.desc.clone())
            && let Some(existing) = self.classes.get(&desc).map(|e| e.uri.clone())
            && existing != *uri
            && self.is_open(&existing)
        {
            return;
        }
        self.update_from_model(uri, &model, &rope);
    }

    /// Methode `name+proto` einer Klasse.
    pub fn method(&self, class: &str, name: &str, proto: &str) -> Option<Location> {
        let e = self.classes.get(class)?;
        let m = e
            .methods
            .iter()
            .find(|m| m.name == name && m.sig == proto)
            .or_else(|| e.methods.iter().find(|m| m.name == name))?;
        Some(Location::new(e.uri.clone(), m.range))
    }

    pub fn field(&self, class: &str, name: &str) -> Option<Location> {
        let e = self.classes.get(class)?;
        let f = e.fields.iter().find(|f| f.name == name)?;
        Some(Location::new(e.uri.clone(), f.range))
    }
}

const SKIP_DIRS: &[&str] = &["target", "node_modules", "build", "original"];

/// Alle `.smali`-Dateien unterhalb der Wurzeln (blockierend; in `spawn_blocking` aufrufen).
pub fn find_smali_files(roots: &[PathBuf]) -> Vec<PathBuf> {
    let mut out = Vec::new();
    let mut stack: Vec<PathBuf> = roots.to_vec();
    while let Some(dir) = stack.pop() {
        let Ok(rd) = std::fs::read_dir(&dir) else { continue };
        for entry in rd.flatten() {
            let path = entry.path();
            let name = entry.file_name();
            let name = name.to_string_lossy();
            let Ok(ft) = entry.file_type() else { continue };
            if ft.is_dir() {
                if !name.starts_with('.') && !SKIP_DIRS.contains(&name.as_ref()) {
                    stack.push(path);
                }
            } else if ft.is_file() && has_smali_ext(&path) {
                out.push(path);
            }
        }
    }
    out
}

pub fn has_smali_ext(p: &Path) -> bool {
    p.extension().is_some_and(|e| e.eq_ignore_ascii_case("smali"))
}

/// Indexiert alle Dateien unter `roots` (blockierend). Liefert die Anzahl gelesener Dateien.
pub fn scan(index: &WorkspaceIndex, roots: &[PathBuf]) -> usize {
    let files = find_smali_files(roots);
    let mut n = 0;
    for path in files {
        let Ok(text) = std::fs::read_to_string(&path) else { continue };
        let Some(uri) = Uri::from_file_path(&path) else { continue };
        index.update_from_disk(&uri, &text);
        n += 1;
    }
    n
}
