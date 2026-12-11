//! Semantic checks. Every rule is a pure function `(&SourceFile, &Scope) -> Vec<Diag>`,
//! so rules are testable without an LSP round-trip.

mod direction;
mod oneway;
pub mod types;

use std::collections::HashMap;

use crate::ast::{DeclKind, SourceFile, TypeDecl};
use crate::diag::{Diag, Severity, codes};
use crate::parser::Parse;

pub use types::TypeClass;

/// Lookup of fully qualified type names outside the current file (workspace index).
pub trait TypeLookup {
    fn lookup(&self, qualified: &str) -> Option<DeclKind>;
}

/// No workspace knowledge – only built-ins and declarations of the current file.
pub struct NoLookup;

impl TypeLookup for NoLookup {
    fn lookup(&self, _: &str) -> Option<DeclKind> {
        None
    }
}

impl<F: Fn(&str) -> Option<DeclKind>> TypeLookup for F {
    fn lookup(&self, qualified: &str) -> Option<DeclKind> {
        self(qualified)
    }
}

/// Name resolution context of one file (reference §8).
pub struct Scope<'a> {
    pub package: Option<String>,
    imports: Vec<String>,
    /// Declarations of this file, keyed by their name relative to the package
    /// (`Outer`, `Outer.Inner`).
    local: HashMap<String, DeclKind>,
    workspace: &'a dyn TypeLookup,
}

impl<'a> Scope<'a> {
    pub fn new(file: &SourceFile, workspace: &'a dyn TypeLookup) -> Self {
        let mut local = HashMap::new();
        fn collect(decl: &TypeDecl, prefix: &str, out: &mut HashMap<String, DeclKind>) {
            let Some(name) = decl.name() else { return };
            let full = if prefix.is_empty() { name } else { format!("{prefix}.{name}") };
            out.insert(full.clone(), decl.kind());
            for n in decl.nested() {
                collect(&n, &full, out);
            }
        }
        for d in file.decls() {
            collect(&d, "", &mut local);
        }
        Self { package: file.package(), imports: file.imports().filter_map(|i| i.name()).collect(), local, workspace }
    }

    /// Resolves a user-defined type name to its declaration kind.
    pub fn resolve(&self, name: &str) -> Option<DeclKind> {
        self.qualify(name).map(|(_, k)| k)
    }

    fn local_qualified(&self, rel: &str) -> String {
        match &self.package {
            Some(p) => format!("{p}.{rel}"),
            None => rel.to_string(),
        }
    }

    /// Resolves a type name to its fully qualified name and declaration kind
    /// (order of reference §8).
    pub fn qualify(&self, name: &str) -> Option<(String, DeclKind)> {
        let first = name.split('.').next().unwrap_or(name);
        // declared in this file (also nested `Outer.Inner`)
        if let Some(k) = self.local.get(name) {
            return Some((self.local_qualified(name), *k));
        }
        // import whose last segment matches the first segment of `name`
        for imp in &self.imports {
            if imp.rsplit('.').next() == Some(first) {
                let q = format!("{imp}{}", &name[first.len()..]);
                if let Some(k) = self.workspace.lookup(&q) {
                    return Some((q, k));
                }
            }
        }
        // same package
        if let Some(pkg) = &self.package {
            let q = format!("{pkg}.{name}");
            if let Some(k) = self.workspace.lookup(&q) {
                return Some((q, k));
            }
        }
        // fully qualified name
        if name.contains('.')
            && let Some(k) = self.workspace.lookup(name)
        {
            return Some((name.to_string(), k));
        }
        // nested type of a declaration in this file, referenced by its simple name
        self.local
            .iter()
            .filter(|(k, _)| k.rsplit('.').next() == Some(name))
            .min_by_key(|(k, _)| k.len())
            .map(|(k, v)| (self.local_qualified(k), *v))
    }
}

/// All diagnostics of a parsed file: syntax errors + semantic rules.
pub fn check(parse: &Parse, workspace: &dyn TypeLookup) -> Vec<Diag> {
    let mut out: Vec<Diag> = parse
        .errors
        .iter()
        .map(|e| Diag {
            range: e.range,
            severity: Severity::Error,
            code: codes::SYNTAX,
            message: e.message.clone(),
            fixes: Vec::new(),
        })
        .collect();
    if let Some(file) = SourceFile::cast(parse.syntax()) {
        out.extend(check_semantics(&file, workspace));
    }
    out
}

/// Only the semantic rules.
pub fn check_semantics(file: &SourceFile, workspace: &dyn TypeLookup) -> Vec<Diag> {
    let scope = Scope::new(file, workspace);
    let mut out = Vec::new();
    out.extend(direction::check_params(file, &scope));
    out.extend(direction::check_fields(file));
    out.extend(oneway::check(file, &scope));
    out.sort_by_key(|d| d.range.start());
    out
}
