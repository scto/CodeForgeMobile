//! Editor features on top of the CST: outline, folding, hover, completion, formatting,
//! highlights and references. Pure functions – the server only converts in and out.

use ropey::Rope;
use tower_lsp_server::ls_types::{
    CompletionItem, CompletionItemKind, DocumentHighlight, DocumentHighlightKind, DocumentSymbol, FoldingRange,
    FoldingRangeKind, Hover, HoverContents, InsertTextFormat, MarkupContent, MarkupKind, Position, Range, SymbolKind,
    TextEdit,
};

use crate::ast::{DeclKind, InterfaceDecl, Method, SourceFile, TypeDecl, TypeRef, trimmed_range};
use crate::check::{Scope, TypeLookup};
use crate::line_index::{offset_to_position, range_to_lsp};
use crate::syntax::{SyntaxKind, SyntaxKind::*, SyntaxNode, SyntaxToken, TextRange, TextSize};

// ---------------------------------------------------------------- outline

fn direct_ident(node: &SyntaxNode) -> Option<SyntaxToken> {
    node.children_with_tokens().filter_map(|e| e.into_token()).find(|t| t.kind() == IDENT)
}

fn one_line(node: &SyntaxNode) -> String {
    let text = node.text().to_string();
    let mut out = String::new();
    for word in text.split_whitespace() {
        if !out.is_empty() {
            out.push(' ');
        }
        out.push_str(word);
    }
    out.trim_end_matches(';').trim().to_string()
}

#[allow(deprecated)] // DocumentSymbol::deprecated is a required field
fn symbol(rope: &Rope, node: &SyntaxNode, name_tok: &SyntaxToken, kind: SymbolKind, detail: Option<String>) -> DocumentSymbol {
    DocumentSymbol {
        name: name_tok.text().to_string(),
        detail,
        kind,
        tags: None,
        deprecated: None,
        range: range_to_lsp(rope, trimmed_range(node)),
        selection_range: range_to_lsp(rope, name_tok.text_range()),
        children: None,
    }
}

fn decl_symbol(rope: &Rope, decl: &TypeDecl) -> Option<DocumentSymbol> {
    let name = decl.name_token()?;
    let kind = match decl.kind() {
        DeclKind::Interface => SymbolKind::INTERFACE,
        DeclKind::Enum => SymbolKind::ENUM,
        DeclKind::Union | DeclKind::StructuredParcelable | DeclKind::UnstructuredParcelable => SymbolKind::STRUCT,
    };
    let detail = Some(
        match decl.kind() {
            DeclKind::Interface => "interface",
            DeclKind::Enum => "enum",
            DeclKind::Union => "union",
            DeclKind::StructuredParcelable => "parcelable",
            DeclKind::UnstructuredParcelable => "parcelable (forward)",
        }
        .to_string(),
    );
    let mut sym = symbol(rope, decl.syntax(), &name, kind, detail);
    let mut children = Vec::new();
    for child in decl.syntax().children() {
        if let Some(nested) = TypeDecl::cast(child.clone()) {
            children.extend(decl_symbol(rope, &nested));
            continue;
        }
        let (kind, detail) = match child.kind() {
            METHOD => (SymbolKind::METHOD, Method::cast(child.clone()).map(|m| signature(&m))),
            FIELD => (SymbolKind::FIELD, child.children().find_map(TypeRef::cast).map(|t| one_line(t.syntax()))),
            CONST_DECL => (SymbolKind::CONSTANT, Some(one_line(&child))),
            ENUMERATOR => (SymbolKind::ENUM_MEMBER, None),
            _ => continue,
        };
        let name_tok = if child.kind() == METHOD {
            Method::cast(child.clone()).and_then(|m| m.name_token())
        } else {
            direct_ident(&child)
        };
        if let Some(tok) = name_tok {
            children.push(symbol(rope, &child, &tok, kind, detail));
        }
    }
    if !children.is_empty() {
        sym.children = Some(children);
    }
    Some(sym)
}

pub fn document_symbols(root: &SyntaxNode, rope: &Rope) -> Vec<DocumentSymbol> {
    let Some(file) = SourceFile::cast(root.clone()) else { return Vec::new() };
    file.decls().filter_map(|d| decl_symbol(rope, &d)).collect()
}

/// `int send(in Bar bar, int flags)` – the method without trivia.
pub fn signature(m: &Method) -> String {
    let ret = m.return_type().map(|t| one_line(t.syntax())).unwrap_or_default();
    let name = m.name_token().map(|t| t.text().to_string()).unwrap_or_default();
    let params: Vec<String> = m.params().map(|p| one_line(p.syntax())).collect();
    let oneway = if m.oneway_token().is_some() { "oneway " } else { "" };
    format!("{oneway}{ret} {name}({})", params.join(", "))
}

// ---------------------------------------------------------------- folding

pub fn folding_ranges(root: &SyntaxNode, rope: &Rope) -> Vec<FoldingRange> {
    let mut out = Vec::new();
    let line = |off: TextSize| offset_to_position(rope, off).line;
    for node in root.descendants() {
        if !matches!(node.kind(), INTERFACE_DECL | PARCELABLE_DECL | UNION_DECL | ENUM_DECL) {
            continue;
        }
        let toks: Vec<SyntaxToken> = node.children_with_tokens().filter_map(|e| e.into_token()).collect();
        let open = toks.iter().find(|t| t.kind() == L_BRACE);
        let close = toks.iter().rev().find(|t| t.kind() == R_BRACE);
        if let (Some(o), Some(c)) = (open, close) {
            let (s, e) = (line(o.text_range().start()), line(c.text_range().start()));
            if e > s {
                out.push(FoldingRange { start_line: s, end_line: e.saturating_sub(1).max(s), ..Default::default() });
            }
        }
    }
    // block comments and runs of imports
    let mut import_run: Option<(u32, u32)> = None;
    for el in root.descendants_with_tokens() {
        match el {
            rowan::NodeOrToken::Token(t) if t.kind() == COMMENT && t.text().starts_with("/*") => {
                let (s, e) = (line(t.text_range().start()), line(t.text_range().end()));
                if e > s {
                    out.push(FoldingRange {
                        start_line: s,
                        end_line: e,
                        kind: Some(FoldingRangeKind::Comment),
                        ..Default::default()
                    });
                }
            }
            rowan::NodeOrToken::Node(n) if n.kind() == IMPORT_DECL => {
                let l = line(trimmed_range(&n).start());
                import_run = match import_run {
                    Some((s, e)) if l <= e + 1 => Some((s, l)),
                    Some((s, e)) => {
                        push_imports(&mut out, s, e);
                        Some((l, l))
                    }
                    None => Some((l, l)),
                };
            }
            _ => {}
        }
    }
    if let Some((s, e)) = import_run {
        push_imports(&mut out, s, e);
    }
    out
}

fn push_imports(out: &mut Vec<FoldingRange>, s: u32, e: u32) {
    if e > s {
        out.push(FoldingRange { start_line: s, end_line: e, kind: Some(FoldingRangeKind::Imports), ..Default::default() });
    }
}

// ---------------------------------------------------------------- hover

const BUILTINS: &[(&str, &str)] = &[
    ("void", "Kein Rückgabewert. In `oneway`-Methoden Pflicht."),
    ("boolean", "Wahrheitswert (Java `boolean`, C++ `bool`, NDK `bool`, Rust `bool`)."),
    ("byte", "8-Bit-Ganzzahl mit Vorzeichen (C++ `int8_t`)."),
    ("char", "16-Bit-UTF-16-Zeichen (C++ `char16_t`)."),
    ("int", "32-Bit-Ganzzahl (C++ `int32_t`)."),
    ("long", "64-Bit-Ganzzahl (C++ `int64_t`)."),
    ("float", "32-Bit-Gleitkommazahl."),
    ("double", "64-Bit-Gleitkommazahl."),
    ("String", "Zeichenkette (Java `String`, C++ `String16`, NDK `std::string`). Als Parameter immer `in`."),
    ("CharSequence", "Nur Java-Backend; als Parameter immer `in`."),
    ("IBinder", "Binder-Objekt (Interface ohne Typ). Wird per Referenz übergeben."),
    ("FileDescriptor", "Dateideskriptor, wird beim Transfer dupliziert."),
    ("ParcelFileDescriptor", "Dateideskriptor mit Besitzübergabe (empfohlen statt `FileDescriptor`)."),
    ("List", "`List<T>` – T muss String, IBinder, ParcelFileDescriptor, Parcelable oder Interface sein."),
    ("Map", "`Map` (nur Java-Backend, untypisiert). Für neue Interfaces besser eigene Parcelables."),
    ("ParcelableHolder", "Erweiterungsfeld in Parcelables (Stabilität über Versionen)."),
];

const KEYWORDS: &[(&str, &str)] = &[
    ("in", "Daten fließen nur vom Aufrufer zum Dienst (Standard für Primitive, String, Interfaces)."),
    ("out", "Daten fließen nur zurück zum Aufrufer; der Dienst füllt das Objekt. Nicht für Primitive/String."),
    ("inout", "Daten fließen in beide Richtungen – teuer, nur wenn nötig."),
    ("oneway", "Asynchroner Aufruf: kehrt sofort zurück, Rückgabe `void`, keine `out`/`inout`-Parameter."),
    ("parcelable", "Datentyp, der über Binder serialisiert wird (strukturiert mit `{ … }` oder vorwärts deklariert)."),
    ("interface", "Binder-Interface: Methoden werden über Prozessgrenzen aufgerufen."),
    ("union", "Genau eines der Felder ist gesetzt (Tagged Union)."),
    ("enum", "Aufzählung mit fester Basis (`@Backing(type=\"int\")`)."),
    ("const", "Konstante in Interface oder Parcelable (nur Primitive und String)."),
    ("import", "Macht einen Typ aus einem anderen Paket bekannt."),
    ("package", "Paket der Datei – muss zum Ordnerpfad passen."),
];

fn hover_md(rope: &Rope, range: TextRange, md: String) -> Hover {
    Hover {
        contents: HoverContents::Markup(MarkupContent { kind: MarkupKind::Markdown, value: md }),
        range: Some(range_to_lsp(rope, range)),
    }
}

fn kind_label(kind: DeclKind) -> &'static str {
    match kind {
        DeclKind::Interface => "interface",
        DeclKind::StructuredParcelable => "parcelable",
        DeclKind::UnstructuredParcelable => "parcelable (vorwärts deklariert)",
        DeclKind::Union => "union",
        DeclKind::Enum => "enum",
    }
}

pub fn hover(root: &SyntaxNode, rope: &Rope, offset: TextSize, lookup: &dyn TypeLookup) -> Option<Hover> {
    let tok = root.token_at_offset(offset).max_by_key(|t| (t.kind() == IDENT || t.kind().is_keyword()) as u8)?;
    let range = tok.text_range();
    if tok.kind().is_keyword() {
        let text = tok.text();
        if let Some((_, doc)) = KEYWORDS.iter().chain(BUILTINS).find(|(k, _)| *k == text) {
            return Some(hover_md(rope, range, format!("**`{text}`** – {doc}")));
        }
        return None;
    }
    if tok.kind() != IDENT {
        return None;
    }
    for node in tok.parent_ancestors() {
        if let Some(ty) = TypeRef::cast(node.clone()) {
            let name = ty.base_name();
            if let Some((_, doc)) = BUILTINS.iter().find(|(k, _)| *k == name) {
                return Some(hover_md(rope, range, format!("**`{name}`** (eingebaut) – {doc}")));
            }
            let file = SourceFile::cast(root.clone())?;
            let scope = Scope::new(&file, lookup);
            return Some(match scope.qualify(&name) {
                Some((q, kind)) => hover_md(rope, range, format!("```aidl\n{} {q}\n```", kind_label(kind))),
                None => hover_md(rope, range, format!("`{name}` – unbekannter Typ (Import fehlt?)")),
            });
        }
        if let Some(m) = Method::cast(node.clone()) {
            if m.name_token().as_ref() == Some(&tok) {
                let iface = m.interface().and_then(|i: InterfaceDecl| i.name()).unwrap_or_default();
                let oneway_iface = m.interface().and_then(|i| i.oneway_token()).is_some();
                let mut md = format!("```aidl\n{}\n```\nMethode von `{iface}`", signature(&m));
                if oneway_iface || m.oneway_token().is_some() {
                    md.push_str(" · asynchron (`oneway`)");
                }
                return Some(hover_md(rope, range, md));
            }
            break;
        }
        if let Some(decl) = TypeDecl::cast(node.clone()) {
            if decl.name_token().as_ref() == Some(&tok) {
                let file = SourceFile::cast(root.clone())?;
                let pkg = file.package().map(|p| format!("{p}.")).unwrap_or_default();
                return Some(hover_md(rope, range, format!("```aidl\n{} {pkg}{}\n```", kind_label(decl.kind()), tok.text())));
            }
            break;
        }
        if matches!(node.kind(), FIELD | CONST_DECL | ENUMERATOR) {
            return Some(hover_md(rope, range, format!("```aidl\n{}\n```", one_line(&node))));
        }
    }
    None
}

// ---------------------------------------------------------------- completion

/// Where the cursor is: decides which proposals make sense.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum Ctx {
    TopLevel,
    Interface,
    Body,
    Params,
    Import,
}

fn context(root: &SyntaxNode, offset: TextSize) -> Ctx {
    let tok = root.token_at_offset(offset).left_biased();
    let Some(tok) = tok else { return Ctx::TopLevel };
    for node in tok.parent_ancestors() {
        match node.kind() {
            IMPORT_DECL | PACKAGE_DECL => return Ctx::Import,
            PARAM_LIST | PARAM => return Ctx::Params,
            INTERFACE_DECL => {
                let inside = node
                    .children_with_tokens()
                    .filter_map(|e| e.into_token())
                    .any(|t| t.kind() == L_BRACE && t.text_range().end() <= offset);
                return if inside { Ctx::Interface } else { Ctx::TopLevel };
            }
            PARCELABLE_DECL | UNION_DECL | ENUM_DECL => {
                let inside = node
                    .children_with_tokens()
                    .filter_map(|e| e.into_token())
                    .any(|t| t.kind() == L_BRACE && t.text_range().end() <= offset);
                return if inside { Ctx::Body } else { Ctx::TopLevel };
            }
            _ => {}
        }
    }
    Ctx::TopLevel
}

fn keyword(label: &str, detail: &str) -> CompletionItem {
    CompletionItem {
        label: label.into(),
        kind: Some(CompletionItemKind::KEYWORD),
        detail: Some(detail.into()),
        ..Default::default()
    }
}

fn snippet(label: &str, body: &str, detail: &str) -> CompletionItem {
    CompletionItem {
        label: label.into(),
        kind: Some(CompletionItemKind::SNIPPET),
        detail: Some(detail.into()),
        insert_text: Some(body.into()),
        insert_text_format: Some(InsertTextFormat::SNIPPET),
        ..Default::default()
    }
}

/// Position right after the last import (or package) – where a new import goes.
fn import_insert_position(root: &SyntaxNode, rope: &Rope) -> Position {
    let last = root.children().filter(|n| matches!(n.kind(), IMPORT_DECL | PACKAGE_DECL)).last();
    match last {
        Some(n) => {
            let p = offset_to_position(rope, trimmed_range(&n).end());
            Position::new(p.line + 1, 0)
        }
        None => Position::new(0, 0),
    }
}

pub fn completion(
    root: &SyntaxNode,
    rope: &Rope,
    offset: TextSize,
    workspace_types: &[(String, DeclKind)],
) -> Vec<CompletionItem> {
    let ctx = context(root, offset);
    let file = SourceFile::cast(root.clone());
    let pkg = file.as_ref().and_then(|f| f.package()).unwrap_or_default();
    let imported: Vec<String> = file.as_ref().map(|f| f.imports().filter_map(|i| i.name()).collect()).unwrap_or_default();
    let mut out = Vec::new();

    if ctx == Ctx::Import {
        for (q, kind) in workspace_types {
            out.push(CompletionItem {
                label: q.clone(),
                kind: Some(kind_item(*kind)),
                detail: Some(kind_label(*kind).into()),
                ..Default::default()
            });
        }
        return out;
    }

    match ctx {
        Ctx::TopLevel => {
            for (k, d) in [("package", "Paket"), ("import", "Import"), ("oneway", "asynchrones Interface")] {
                out.push(keyword(k, d));
            }
            out.push(snippet("interface", "interface ${1:IName} {\n    $0\n}", "Binder-Interface"));
            out.push(snippet("parcelable", "parcelable ${1:Name} {\n    $0\n}", "strukturiertes Parcelable"));
            out.push(snippet("enum", "@Backing(type=\"${2:int}\")\nenum ${1:Name} {\n    $0\n}", "Aufzählung"));
            out.push(snippet("union", "union ${1:Name} {\n    $0\n}", "Tagged Union"));
            return out;
        }
        Ctx::Interface => {
            out.push(keyword("oneway", "asynchrone Methode"));
            out.push(keyword("const", "Konstante"));
            out.push(snippet("method", "${1:void} ${2:name}(${3});", "Methode"));
            out.push(snippet("oneway method", "oneway void ${1:name}(${2});", "asynchrone Methode"));
        }
        Ctx::Body => out.push(keyword("const", "Konstante")),
        Ctx::Params => {
            for (k, d) in KEYWORDS.iter().filter(|(k, _)| matches!(*k, "in" | "out" | "inout")) {
                out.push(CompletionItem {
                    label: (*k).into(),
                    kind: Some(CompletionItemKind::KEYWORD),
                    documentation: Some(tower_lsp_server::ls_types::Documentation::String((*d).into())),
                    ..Default::default()
                });
            }
        }
        Ctx::Import => unreachable!(),
    }
    for (name, doc) in BUILTINS {
        out.push(CompletionItem {
            label: (*name).into(),
            kind: Some(CompletionItemKind::CLASS),
            detail: Some("eingebaut".into()),
            documentation: Some(tower_lsp_server::ls_types::Documentation::String((*doc).into())),
            ..Default::default()
        });
    }
    for a in ["nullable", "utf8InCpp", "VintfStability", "JavaDerive(toString=true, equals=true)", "Backing(type=\"int\")"] {
        out.push(CompletionItem {
            label: format!("@{a}"),
            kind: Some(CompletionItemKind::PROPERTY),
            filter_text: Some(a.split('(').next().unwrap_or(a).to_string()),
            insert_text: Some(format!("@{a}")),
            detail: Some("Annotation".into()),
            ..Default::default()
        });
    }
    // types of this file
    if let Some(f) = &file {
        for d in f.decls() {
            if let Some(n) = d.name() {
                out.push(CompletionItem {
                    label: n,
                    kind: Some(kind_item(d.kind())),
                    detail: Some(kind_label(d.kind()).into()),
                    ..Default::default()
                });
            }
        }
    }
    // workspace types – with auto-import
    let at = import_insert_position(root, rope);
    for (q, kind) in workspace_types {
        let (owner_pkg, simple) = match q.rsplit_once('.') {
            Some((p, s)) => (p, s),
            None => ("", q.as_str()),
        };
        if out.iter().any(|c| c.label == simple) && owner_pkg == pkg {
            continue;
        }
        let needs_import = !owner_pkg.is_empty() && owner_pkg != pkg && !imported.iter().any(|i| i == q);
        out.push(CompletionItem {
            label: simple.to_string(),
            kind: Some(kind_item(*kind)),
            detail: Some(q.clone()),
            additional_text_edits: needs_import
                .then(|| vec![TextEdit { range: Range::new(at, at), new_text: format!("import {q};\n") }]),
            ..Default::default()
        });
    }
    out
}

fn kind_item(kind: DeclKind) -> CompletionItemKind {
    match kind {
        DeclKind::Interface => CompletionItemKind::INTERFACE,
        DeclKind::Enum => CompletionItemKind::ENUM,
        _ => CompletionItemKind::STRUCT,
    }
}

// ---------------------------------------------------------------- formatting

/// Re-indents by brace depth (4 spaces), trims trailing whitespace, collapses runs of
/// more than one empty line and ends the file with exactly one newline. Text inside
/// block comments and string literals is never touched beyond its indentation start.
pub fn format(root: &SyntaxNode, text: &str, indent: &str) -> String {
    // depth at the start of every byte offset is derived from the tokens
    let mut depth_at_line: Vec<i32> = Vec::new();
    let mut closes_first: Vec<bool> = Vec::new();
    let mut in_comment_line: Vec<bool> = Vec::new();
    let line_starts: Vec<usize> =
        std::iter::once(0).chain(text.match_indices('\n').map(|(i, _)| i + 1)).collect();
    let mut depth = 0i32;
    let mut tokens = root.descendants_with_tokens().filter_map(|e| e.into_token()).peekable();
    for (li, &start) in line_starts.iter().enumerate() {
        let end = line_starts.get(li + 1).copied().unwrap_or(text.len());
        // advance tokens fully before this line
        let mut first_non_ws: Option<SyntaxKind> = None;
        let mut inside_comment = false;
        while let Some(t) = tokens.peek() {
            let r = t.text_range();
            let (ts, te) = (usize::from(r.start()), usize::from(r.end()));
            if ts >= end {
                break;
            }
            if ts < start && te > start && t.kind() == COMMENT {
                inside_comment = true; // block comment continues on this line
            }
            if ts >= start && first_non_ws.is_none() && t.kind() != WHITESPACE {
                first_non_ws = Some(t.kind());
            }
            if te > end {
                break; // token spans into next line – handled there
            }
            let t = tokens.next().unwrap();
            match t.kind() {
                L_BRACE => depth += 1,
                R_BRACE => depth -= 1,
                _ => {}
            }
        }
        // a multi-line token starting on this line is consumed when its end is reached
        if let Some(t) = tokens.peek() {
            let r = t.text_range();
            if usize::from(r.start()) < end
                && usize::from(r.end()) > end
                && usize::from(r.start()) >= start
                && first_non_ws.is_none()
            {
                first_non_ws = Some(t.kind());
            }
        }
        depth_at_line.push(depth);
        closes_first.push(first_non_ws == Some(R_BRACE));
        in_comment_line.push(inside_comment);
    }
    // depth_at_line holds depth AFTER the line; we need depth BEFORE
    let mut out = String::with_capacity(text.len());
    let mut before = 0i32;
    let mut empty_run = 0;
    for (li, &start) in line_starts.iter().enumerate() {
        let end = line_starts.get(li + 1).copied().unwrap_or(text.len());
        let raw = text[start..end].trim_end_matches(['\n', '\r']);
        let content = raw.trim_end();
        let after = depth_at_line[li];
        if content.trim().is_empty() {
            empty_run += 1;
            if empty_run <= 1 && !out.is_empty() {
                out.push('\n');
            }
            before = after;
            continue;
        }
        empty_run = 0;
        if in_comment_line[li] {
            // keep continuation lines of block comments relative (` * …`)
            let level = before.max(0) as usize;
            let trimmed = content.trim_start();
            let lead = if trimmed.starts_with('*') { " " } else { "" };
            out.push_str(&indent.repeat(level));
            out.push_str(lead);
            out.push_str(trimmed);
        } else {
            let level = if closes_first[li] { before - 1 } else { before }.max(0) as usize;
            out.push_str(&indent.repeat(level));
            out.push_str(content.trim_start());
        }
        out.push('\n');
        before = after;
    }
    while out.ends_with("\n\n") {
        out.pop();
    }
    if out.is_empty() {
        return String::new();
    }
    out
}

// ---------------------------------------------------------------- highlights / references

/// Ranges of all identifier tokens with the same text as the one at `offset`.
pub fn same_ident_ranges(root: &SyntaxNode, offset: TextSize) -> Option<(String, Vec<TextRange>)> {
    let tok = root.token_at_offset(offset).find(|t| t.kind() == IDENT)?;
    let name = tok.text().to_string();
    let ranges = root
        .descendants_with_tokens()
        .filter_map(|e| e.into_token())
        .filter(|t| t.kind() == IDENT && t.text() == name)
        .map(|t| t.text_range())
        .collect();
    Some((name, ranges))
}

/// Identifier at `offset` that may be renamed: user-defined names only (no built-in types like `String`, `List`).
pub fn rename_target(root: &SyntaxNode, offset: TextSize) -> Option<(String, TextRange)> {
    let tok = root.token_at_offset(offset).find(|t| t.kind() == IDENT)?;
    let name = tok.text().to_string();
    if BUILTINS.iter().any(|(b, _)| *b == name) || KEYWORDS.iter().any(|(k, _)| *k == name) {
        return None;
    }
    Some((name, tok.text_range()))
}

/// `true` for a valid AIDL identifier (`[A-Za-z_][A-Za-z0-9_]*`, not a keyword or built-in type).
pub fn is_valid_identifier(name: &str) -> bool {
    let mut chars = name.chars();
    let first_ok = chars.next().is_some_and(|c| c.is_ascii_alphabetic() || c == '_');
    first_ok
        && chars.all(|c| c.is_ascii_alphanumeric() || c == '_')
        && !KEYWORDS.iter().chain(BUILTINS).any(|(k, _)| *k == name)
}

/// Ranges of every identifier token named `name` in `root`.
pub fn ident_ranges(root: &SyntaxNode, name: &str) -> Vec<TextRange> {
    root.descendants_with_tokens()
        .filter_map(|e| e.into_token())
        .filter(|t| t.kind() == IDENT && t.text() == name)
        .map(|t| t.text_range())
        .collect()
}

pub fn highlights(root: &SyntaxNode, rope: &Rope, offset: TextSize) -> Vec<DocumentHighlight> {
    let Some((_, ranges)) = same_ident_ranges(root, offset) else { return Vec::new() };
    ranges
        .into_iter()
        .map(|r| {
            let is_decl = root
                .token_at_offset(r.start())
                .right_biased()
                .and_then(|t| t.parent())
                .is_some_and(|p| {
                    matches!(p.kind(), INTERFACE_DECL | PARCELABLE_DECL | UNION_DECL | ENUM_DECL | METHOD | FIELD | CONST_DECL | ENUMERATOR | PARAM)
                });
            DocumentHighlight {
                range: range_to_lsp(rope, r),
                kind: Some(if is_decl { DocumentHighlightKind::WRITE } else { DocumentHighlightKind::READ }),
            }
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::check::NoLookup;
    use crate::parser::parse;

    const SRC: &str = "package a.b;\nimport x.Y;\nimport x.Z;\n\n/**\n * Doc\n */\ninterface IFoo {\nconst int A = 1;\n    void send(in Y y);\n  oneway void ping();\n}\n\n\n\nparcelable P {\n int a;\n}\n";

    #[test]
    fn outline_has_types_and_members() {
        let p = parse(SRC);
        let rope = Rope::from_str(SRC);
        let syms = document_symbols(&p.syntax(), &rope);
        assert_eq!(syms.len(), 2);
        let kids = syms[0].children.as_ref().unwrap();
        let names: Vec<&str> = kids.iter().map(|s| s.name.as_str()).collect();
        assert_eq!(names, ["A", "send", "ping"]);
        assert_eq!(kids[1].detail.as_deref(), Some("void send(in Y y)"));
    }

    #[test]
    fn folds_bodies_comments_and_imports() {
        let p = parse(SRC);
        let rope = Rope::from_str(SRC);
        let f = folding_ranges(&p.syntax(), &rope);
        assert!(f.iter().any(|r| r.kind == Some(FoldingRangeKind::Imports) && r.start_line == 1 && r.end_line == 2));
        assert!(f.iter().any(|r| r.kind == Some(FoldingRangeKind::Comment)));
        assert!(f.iter().any(|r| r.kind.is_none() && r.start_line == 7));
    }

    #[test]
    fn formats_indentation_and_blank_lines() {
        let p = parse(SRC);
        let out = format(&p.syntax(), SRC, "    ");
        assert!(out.contains("interface IFoo {\n    const int A = 1;\n    void send(in Y y);\n    oneway void ping();\n}\n"));
        assert!(out.contains("}\n\nparcelable P {\n    int a;\n}\n"));
        assert!(out.contains("/**\n * Doc\n */"));
        assert_eq!(format(&parse(&out).syntax(), &out, "    "), out, "idempotent");
    }

    #[test]
    fn hover_on_keyword_and_builtin() {
        let p = parse(SRC);
        let rope = Rope::from_str(SRC);
        let off = TextSize::from(SRC.find("oneway").unwrap() as u32);
        let h = hover(&p.syntax(), &rope, off, &NoLookup).unwrap();
        let HoverContents::Markup(m) = h.contents else { panic!() };
        assert!(m.value.contains("Asynchron"));
        let off = TextSize::from(SRC.find("int a").unwrap() as u32);
        assert!(hover(&p.syntax(), &rope, off, &NoLookup).is_some());
    }

    #[test]
    fn completion_offers_auto_import() {
        let src = "package a.b;\ninterface I {\n    void f(in );\n}\n";
        let p = parse(src);
        let rope = Rope::from_str(src);
        let off = TextSize::from(src.find("in )").unwrap() as u32 + 3);
        let ws = vec![("c.d.Thing".to_string(), DeclKind::StructuredParcelable)];
        let items = completion(&p.syntax(), &rope, off, &ws);
        let thing = items.iter().find(|c| c.label == "Thing").expect("Thing");
        assert!(thing.additional_text_edits.as_ref().unwrap()[0].new_text.contains("import c.d.Thing;"));
        assert!(items.iter().any(|c| c.label == "inout"));
    }

    #[test]
    fn highlights_same_identifier() {
        let p = parse(SRC);
        let rope = Rope::from_str(SRC);
        let off = TextSize::from(SRC.find("Y y").unwrap() as u32);
        assert_eq!(highlights(&p.syntax(), &rope, off).len(), 2);
    }
}
