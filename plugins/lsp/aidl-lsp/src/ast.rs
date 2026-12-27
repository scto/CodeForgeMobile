//! Typed views over the untyped CST. All accessors are total: a missing piece of a
//! half-written declaration simply yields `None`.

use crate::syntax::{SyntaxKind, SyntaxKind::*, SyntaxNode, SyntaxToken, TextRange};

macro_rules! ast_node {
    ($name:ident, $kind:ident) => {
        #[derive(Debug, Clone, PartialEq, Eq, Hash)]
        pub struct $name(SyntaxNode);

        impl $name {
            pub fn cast(node: SyntaxNode) -> Option<Self> {
                (node.kind() == $kind).then(|| Self(node))
            }

            pub fn syntax(&self) -> &SyntaxNode {
                &self.0
            }
        }
    };
}

ast_node!(SourceFile, SOURCE_FILE);
ast_node!(PackageDecl, PACKAGE_DECL);
ast_node!(ImportDecl, IMPORT_DECL);
ast_node!(InterfaceDecl, INTERFACE_DECL);
ast_node!(Method, METHOD);
ast_node!(Param, PARAM);
ast_node!(TypeRef, TYPE);
ast_node!(Field, FIELD);

fn token(node: &SyntaxNode, kind: SyntaxKind) -> Option<SyntaxToken> {
    node.children_with_tokens().filter_map(|e| e.into_token()).find(|t| t.kind() == kind)
}

fn child<N>(node: &SyntaxNode, cast: fn(SyntaxNode) -> Option<N>) -> Option<N> {
    node.children().find_map(cast)
}

/// Range of the node without leading/trailing trivia.
pub fn trimmed_range(node: &SyntaxNode) -> TextRange {
    let mut toks = node.descendants_with_tokens().filter_map(|e| e.into_token()).filter(|t| !t.kind().is_trivia());
    match toks.next() {
        Some(first) => {
            let last = toks.last().unwrap_or_else(|| first.clone());
            TextRange::new(first.text_range().start(), last.text_range().end())
        }
        None => TextRange::empty(node.text_range().start()),
    }
}

/// Range of `tok` plus the whitespace following it (for "remove keyword" fixes).
pub fn range_with_trailing_ws(tok: &SyntaxToken) -> TextRange {
    let mut end = tok.text_range().end();
    let mut next = tok.next_token();
    while let Some(t) = next {
        if t.kind() != WHITESPACE {
            break;
        }
        end = t.text_range().end();
        next = t.next_token();
    }
    TextRange::new(tok.text_range().start(), end)
}

fn qualified_text(node: &SyntaxNode) -> String {
    node.children_with_tokens()
        .filter_map(|e| e.into_token())
        .filter(|t| !t.kind().is_trivia())
        .map(|t| t.text().to_string())
        .collect()
}

impl SourceFile {
    pub fn package(&self) -> Option<String> {
        child(&self.0, PackageDecl::cast).and_then(|p| p.name())
    }

    pub fn imports(&self) -> impl Iterator<Item = ImportDecl> + '_ {
        self.0.children().filter_map(ImportDecl::cast)
    }

    /// Top-level type declarations.
    pub fn decls(&self) -> impl Iterator<Item = TypeDecl> + '_ {
        self.0.children().filter_map(TypeDecl::cast)
    }
}

impl PackageDecl {
    pub fn name(&self) -> Option<String> {
        let q = self.0.children().find(|n| n.kind() == QUALIFIED_NAME)?;
        let s = qualified_text(&q);
        (!s.is_empty()).then_some(s)
    }
}

impl ImportDecl {
    pub fn name(&self) -> Option<String> {
        let q = self.0.children().find(|n| n.kind() == QUALIFIED_NAME)?;
        let s = qualified_text(&q);
        (!s.is_empty()).then_some(s)
    }

    pub fn name_range(&self) -> Option<TextRange> {
        self.0.children().find(|n| n.kind() == QUALIFIED_NAME).map(|q| trimmed_range(&q))
    }
}

/// Kind of a user-defined type declaration.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum DeclKind {
    Interface,
    /// `parcelable X { … }`
    StructuredParcelable,
    /// `parcelable X;` (forward declaration of a Java/C++ class)
    UnstructuredParcelable,
    Union,
    Enum,
}

/// Any type declaration (`interface`, `parcelable`, `union`, `enum`).
#[derive(Debug, Clone, PartialEq, Eq, Hash)]
pub struct TypeDecl(SyntaxNode);

impl TypeDecl {
    pub fn cast(node: SyntaxNode) -> Option<Self> {
        matches!(node.kind(), INTERFACE_DECL | PARCELABLE_DECL | UNION_DECL | ENUM_DECL).then(|| Self(node))
    }

    pub fn syntax(&self) -> &SyntaxNode {
        &self.0
    }

    pub fn kind(&self) -> DeclKind {
        match self.0.kind() {
            INTERFACE_DECL => DeclKind::Interface,
            UNION_DECL => DeclKind::Union,
            ENUM_DECL => DeclKind::Enum,
            _ if token(&self.0, L_BRACE).is_some() => DeclKind::StructuredParcelable,
            _ => DeclKind::UnstructuredParcelable,
        }
    }

    pub fn name_token(&self) -> Option<SyntaxToken> {
        token(&self.0, IDENT)
    }

    pub fn name(&self) -> Option<String> {
        self.name_token().map(|t| t.text().to_string())
    }

    /// Directly nested type declarations.
    pub fn nested(&self) -> impl Iterator<Item = TypeDecl> + '_ {
        self.0.children().filter_map(TypeDecl::cast)
    }
}

impl InterfaceDecl {
    pub fn oneway_token(&self) -> Option<SyntaxToken> {
        token(&self.0, ONEWAY_KW)
    }

    pub fn name(&self) -> Option<String> {
        token(&self.0, IDENT).map(|t| t.text().to_string())
    }

    pub fn methods(&self) -> impl Iterator<Item = Method> + '_ {
        self.0.children().filter_map(Method::cast)
    }
}

impl Method {
    pub fn oneway_token(&self) -> Option<SyntaxToken> {
        token(&self.0, ONEWAY_KW)
    }

    pub fn return_type(&self) -> Option<TypeRef> {
        child(&self.0, TypeRef::cast)
    }

    pub fn name_token(&self) -> Option<SyntaxToken> {
        token(&self.0, IDENT)
    }

    pub fn params(&self) -> impl Iterator<Item = Param> + '_ {
        self.0
            .children()
            .find(|n| n.kind() == PARAM_LIST)
            .into_iter()
            .flat_map(|pl| pl.children().filter_map(Param::cast))
    }

    /// The interface that declares this method.
    pub fn interface(&self) -> Option<InterfaceDecl> {
        self.0.parent().and_then(InterfaceDecl::cast)
    }
}

impl Param {
    /// The `in`/`out`/`inout` keyword token, if present.
    pub fn direction(&self) -> Option<SyntaxToken> {
        direction_token(&self.0)
    }

    pub fn type_ref(&self) -> Option<TypeRef> {
        child(&self.0, TypeRef::cast)
    }

    pub fn name_token(&self) -> Option<SyntaxToken> {
        token(&self.0, IDENT)
    }

    /// Start of the parameter (before annotations) – where a direction tag goes.
    pub fn first_token(&self) -> Option<SyntaxToken> {
        self.0.descendants_with_tokens().filter_map(|e| e.into_token()).find(|t| !t.kind().is_trivia())
    }
}

impl Field {
    pub fn direction(&self) -> Option<SyntaxToken> {
        direction_token(&self.0)
    }
}

fn direction_token(node: &SyntaxNode) -> Option<SyntaxToken> {
    node.children()
        .find(|n| n.kind() == DIRECTION)
        .and_then(|d| d.children_with_tokens().filter_map(|e| e.into_token()).find(|t| !t.kind().is_trivia()))
}

impl TypeRef {
    /// Base type name without type arguments / array brackets, e.g. `List`, `com.example.Bar`.
    pub fn base_name(&self) -> String {
        self.0
            .children_with_tokens()
            .filter_map(|e| e.into_token())
            .take_while(|t| t.kind() != L_BRACK)
            .filter(|t| matches!(t.kind(), IDENT | DOT | VOID_KW))
            .map(|t| t.text().to_string())
            .collect()
    }

    pub fn is_void(&self) -> bool {
        token(&self.0, VOID_KW).is_some() && !self.is_array()
    }

    pub fn is_array(&self) -> bool {
        token(&self.0, L_BRACK).is_some()
    }

    pub fn type_args(&self) -> impl Iterator<Item = TypeRef> + '_ {
        self.0
            .children()
            .find(|n| n.kind() == TYPE_ARGS)
            .into_iter()
            .flat_map(|ta| ta.children().filter_map(TypeRef::cast))
    }

    /// Range of the type without its annotations and trivia (`Bar`, `int[]`, `List<Foo>`).
    pub fn range(&self) -> TextRange {
        let mut toks = self
            .0
            .children_with_tokens()
            .filter(|e| e.kind() != ANNOTATION && !e.kind().is_trivia())
            .map(|e| e.text_range());
        match toks.next() {
            Some(first) => {
                let last = toks.last().unwrap_or(first);
                TextRange::new(first.start(), last.end())
            }
            None => TextRange::empty(self.0.text_range().start()),
        }
    }

    /// Range including annotations such as `@nullable`.
    pub fn full_range(&self) -> TextRange {
        trimmed_range(&self.0)
    }
}
