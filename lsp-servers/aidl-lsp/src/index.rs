//! Workspace index: fully qualified type name → declaration (Uri, name range, kind).
//!
//! Files are indexed by the `package` they declare (reference §8, fallback rule:
//! root derived from `package`), so Gradle (`src/<set>/aidl`) and AOSP layouts both
//! work without evaluating build files. Open editor documents take precedence over
//! the files on disk.

use std::path::Path;

use dashmap::{DashMap, DashSet};
use ropey::Rope;
use tower_lsp_server::ls_types::{Range, Uri};

use crate::ast::{DeclKind, SourceFile, TypeDecl};
use crate::check::TypeLookup;
use crate::line_index::range_to_lsp;
use crate::parser::parse;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct IndexEntry {
    pub uri: Uri,
    pub range: Range,
    pub kind: DeclKind,
}

#[derive(Default)]
pub struct WorkspaceIndex {
    by_name: DashMap<String, IndexEntry>,
    by_uri: DashMap<Uri, Vec<String>>,
    open: DashSet<Uri>,
}

const SKIP_DIRS: &[&str] = &["build", ".gradle", ".git", "node_modules", "out", "target", ".idea"];

impl WorkspaceIndex {
    pub fn new() -> Self {
        Self::default()
    }

    /// (Re-)indexes the content of one file, replacing its previous entries.
    pub fn index_text(&self, uri: &Uri, text: &str) {
        let parse = parse(text);
        let rope = Rope::from_str(text);
        let mut names = Vec::new();
        if let Some(file) = SourceFile::cast(parse.syntax()) {
            let pkg = file.package();
            fn walk(decl: &TypeDecl, prefix: &str, rope: &Rope, uri: &Uri, out: &mut Vec<(String, IndexEntry)>) {
                let Some(tok) = decl.name_token() else { return };
                let q = if prefix.is_empty() { tok.text().to_string() } else { format!("{prefix}.{}", tok.text()) };
                out.push((
                    q.clone(),
                    IndexEntry { uri: uri.clone(), range: range_to_lsp(rope, tok.text_range()), kind: decl.kind() },
                ));
                for n in decl.nested() {
                    walk(&n, &q, rope, uri, out);
                }
            }
            let mut entries = Vec::new();
            for d in file.decls() {
                walk(&d, pkg.as_deref().unwrap_or(""), &rope, uri, &mut entries);
            }
            for (q, e) in entries {
                names.push(q.clone());
                self.by_name.insert(q, e);
            }
        }
        if let Some((_, old)) = self.by_uri.remove(uri) {
            for q in old {
                if !names.contains(&q) {
                    self.by_name.remove_if(&q, |_, e| &e.uri == uri);
                }
            }
        }
        self.by_uri.insert(uri.clone(), names);
    }

    /// Indexes a file from disk unless the editor has it open (unsaved edits win).
    pub fn index_disk_file(&self, path: &Path) {
        let Some(uri) = Uri::from_file_path(path) else { return };
        if self.open.contains(&uri) {
            return;
        }
        match std::fs::read_to_string(path) {
            Ok(text) => self.index_text(&uri, &text),
            Err(err) => tracing::warn!("cannot read {}: {err}", path.display()),
        }
    }

    /// Scans a workspace folder for `.aidl` files. Blocking – call from `spawn_blocking`.
    pub fn scan_root(&self, root: &Path) -> usize {
        let mut count = 0;
        let walker = walkdir::WalkDir::new(root).follow_links(false).into_iter().filter_entry(|e| {
            !(e.file_type().is_dir()
                && e.depth() > 0
                && e.file_name().to_str().is_some_and(|n| SKIP_DIRS.contains(&n)))
        });
        for entry in walker.flatten() {
            if entry.file_type().is_file() && entry.path().extension().is_some_and(|e| e == "aidl") {
                self.index_disk_file(entry.path());
                count += 1;
            }
        }
        count
    }

    pub fn mark_open(&self, uri: &Uri, text: &str) {
        self.open.insert(uri.clone());
        self.index_text(uri, text);
    }

    /// Document closed: fall back to the file on disk (or drop it).
    pub fn mark_closed(&self, uri: &Uri) {
        self.open.remove(uri);
        match uri.to_file_path() {
            Some(path) if path.exists() => self.index_disk_file(&path),
            _ => {
                if let Some((_, old)) = self.by_uri.remove(uri) {
                    for q in old {
                        self.by_name.remove_if(&q, |_, e| &e.uri == uri);
                    }
                }
            }
        }
    }

    pub fn get(&self, qualified: &str) -> Option<IndexEntry> {
        self.by_name.get(qualified).map(|e| e.value().clone())
    }

    /// All indexed types: (qualified name, kind), sorted by name.
    pub fn types(&self) -> Vec<(String, DeclKind)> {
        let mut v: Vec<(String, DeclKind)> = self.by_name.iter().map(|e| (e.key().clone(), e.value().kind)).collect();
        v.sort_by(|a, b| a.0.cmp(&b.0));
        v
    }

    /// All indexed files (open documents and files from the workspace scan).
    pub fn uris(&self) -> Vec<Uri> {
        self.by_uri.iter().map(|e| e.key().clone()).collect()
    }

    pub fn len(&self) -> usize {
        self.by_name.len()
    }

    pub fn is_empty(&self) -> bool {
        self.by_name.is_empty()
    }
}

impl TypeLookup for WorkspaceIndex {
    fn lookup(&self, qualified: &str) -> Option<DeclKind> {
        self.by_name.get(qualified).map(|e| e.kind)
    }
}
