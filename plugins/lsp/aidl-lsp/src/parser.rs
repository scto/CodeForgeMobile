//! Error-tolerant recursive-descent parser producing a lossless rowan CST.
//!
//! The parser never aborts: unexpected tokens are wrapped in `ERROR_NODE`s and the
//! parser re-synchronises at `;`, `}` or the next declaration keyword. Every byte of
//! the input ends up in the tree (`parse(src).syntax().to_string() == src`).

use rowan::{Checkpoint, GreenNode, GreenNodeBuilder};

use crate::lexer::{self, Token};
use crate::syntax::{SyntaxKind, SyntaxKind::*, SyntaxNode, TextRange, TextSize};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SyntaxError {
    pub range: TextRange,
    pub message: String,
}

#[derive(Debug, Clone)]
pub struct Parse {
    green: GreenNode,
    pub errors: Vec<SyntaxError>,
}

impl Parse {
    pub fn syntax(&self) -> SyntaxNode {
        SyntaxNode::new_root(self.green.clone())
    }
}

pub fn parse(src: &str) -> Parse {
    let (tokens, lex_errors) = lexer::lex(src);
    let mut p = Parser {
        src,
        tokens,
        pos: 0,
        builder: GreenNodeBuilder::new(),
        errors: lex_errors.into_iter().map(|e| SyntaxError { range: e.range, message: e.message }).collect(),
        last_end: TextSize::from(0),
    };
    p.source_file();
    let mut errors = p.errors;
    errors.sort_by_key(|e| e.range.start());
    Parse { green: p.builder.finish(), errors }
}

struct Parser<'a> {
    src: &'a str,
    tokens: Vec<Token>,
    pos: usize,
    builder: GreenNodeBuilder<'static>,
    errors: Vec<SyntaxError>,
    /// End of the last significant (non-trivia) token, used to place "X expected".
    last_end: TextSize,
}

impl Parser<'_> {
    // ---- token access ---------------------------------------------------

    fn nth_index(&self, n: usize) -> Option<usize> {
        let mut seen = 0;
        for (i, t) in self.tokens.iter().enumerate().skip(self.pos) {
            if t.kind.is_trivia() {
                continue;
            }
            if seen == n {
                return Some(i);
            }
            seen += 1;
        }
        None
    }

    fn nth(&self, n: usize) -> Option<SyntaxKind> {
        self.nth_index(n).map(|i| self.tokens[i].kind)
    }

    fn current(&self) -> Option<SyntaxKind> {
        self.nth(0)
    }

    fn at(&self, kind: SyntaxKind) -> bool {
        self.current() == Some(kind)
    }

    fn current_text(&self) -> &str {
        match self.nth_index(0) {
            Some(i) => &self.src[self.tokens[i].range],
            None => "",
        }
    }

    fn current_range(&self) -> TextRange {
        match self.nth_index(0) {
            Some(i) => self.tokens[i].range,
            None => TextRange::empty(TextSize::of(self.src)),
        }
    }

    fn skip_trivia(&mut self) {
        while let Some(t) = self.tokens.get(self.pos) {
            if !t.kind.is_trivia() {
                break;
            }
            self.builder.token(t.kind.into(), &self.src[t.range]);
            self.pos += 1;
        }
    }

    fn bump(&mut self) {
        self.skip_trivia();
        if let Some(t) = self.tokens.get(self.pos) {
            self.builder.token(t.kind.into(), &self.src[t.range]);
            self.last_end = t.range.end();
            self.pos += 1;
        }
    }

    fn eat(&mut self, kind: SyntaxKind) -> bool {
        if self.at(kind) {
            self.bump();
            true
        } else {
            false
        }
    }

    fn expect(&mut self, kind: SyntaxKind, what: &str) -> bool {
        if self.eat(kind) {
            return true;
        }
        self.error_expected(what);
        false
    }

    fn error_expected(&mut self, what: &str) {
        let found = match self.current() {
            Some(_) => format!("`{}`", self.current_text()),
            None => "Dateiende".to_string(),
        };
        self.errors.push(SyntaxError {
            range: TextRange::empty(self.last_end),
            message: format!("{what} erwartet, gefunden: {found}"),
        });
    }

    fn error_at_current(&mut self, message: impl Into<String>) {
        let range = self.current_range();
        self.errors.push(SyntaxError { range, message: message.into() });
    }

    // ---- node helpers ---------------------------------------------------

    fn start(&mut self, kind: SyntaxKind) {
        self.skip_trivia();
        self.builder.start_node(kind.into());
    }

    fn finish(&mut self) {
        self.builder.finish_node();
    }

    fn checkpoint(&mut self) -> Checkpoint {
        self.skip_trivia();
        self.builder.checkpoint()
    }

    fn start_at(&mut self, cp: Checkpoint, kind: SyntaxKind) {
        self.builder.start_node_at(cp, kind.into());
    }

    /// Wraps tokens into an `ERROR_NODE` until a synchronisation point.
    /// Always consumes at least one token (if any is left) to guarantee progress.
    fn recover(&mut self, message: &str, stop_at_r_brace: bool) {
        self.error_at_current(message);
        self.start(ERROR_NODE);
        self.bump_until_sync(stop_at_r_brace, true);
        self.finish();
    }

    fn recover_at(&mut self, cp: Checkpoint, message: &str, stop_at_r_brace: bool) {
        self.error_at_current(message);
        self.start_at(cp, ERROR_NODE);
        self.bump_until_sync(stop_at_r_brace, false);
        self.finish();
    }

    fn bump_until_sync(&mut self, stop_at_r_brace: bool, force_first: bool) {
        let mut first = force_first;
        while let Some(k) = self.current() {
            if !first && (k.is_recovery_start() || (stop_at_r_brace && k == R_BRACE)) {
                break;
            }
            first = false;
            self.bump();
            if k == SEMICOLON {
                break;
            }
        }
    }

    // ---- grammar --------------------------------------------------------

    fn source_file(&mut self) {
        self.builder.start_node(SOURCE_FILE.into());
        while let Some(k) = self.current() {
            match k {
                PACKAGE_KW => self.package_or_import(PACKAGE_DECL),
                IMPORT_KW => self.package_or_import(IMPORT_DECL),
                AT | ONEWAY_KW | INTERFACE_KW | PARCELABLE_KW | UNION_KW | ENUM_KW => self.declaration(),
                _ => self.recover("unerwartetes Token, Deklaration erwartet", false),
            }
        }
        self.skip_trivia();
        self.finish();
    }

    fn package_or_import(&mut self, kind: SyntaxKind) {
        self.start(kind);
        self.bump(); // keyword
        self.qualified_name();
        self.expect(SEMICOLON, "`;`");
        self.finish();
    }

    fn qualified_name(&mut self) {
        self.start(QUALIFIED_NAME);
        if self.at(IDENT) || self.current().is_some_and(SyntaxKind::is_keyword) && self.nth(1) == Some(DOT) {
            self.bump();
            while self.at(DOT) && self.nth(1).is_some_and(|k| k == IDENT || k.is_keyword()) {
                self.bump();
                self.bump();
            }
            if self.at(DOT) {
                self.bump();
                self.error_expected("Name");
            }
        } else {
            self.error_expected("qualifizierter Name");
        }
        self.finish();
    }

    fn name(&mut self) {
        if !self.eat(IDENT) {
            self.error_expected("Name");
        }
    }

    fn annotations(&mut self) {
        while self.at(AT) {
            self.start(ANNOTATION);
            self.bump();
            if self.at(IDENT) {
                self.bump();
                while self.at(DOT) && self.nth(1) == Some(IDENT) {
                    self.bump();
                    self.bump();
                }
            } else {
                self.error_expected("Annotationsname");
            }
            if self.at(L_PAREN) {
                let mut depth = 0usize;
                while let Some(k) = self.current() {
                    match k {
                        L_PAREN => depth += 1,
                        R_PAREN => depth = depth.saturating_sub(1),
                        _ => {}
                    }
                    self.bump();
                    if depth == 0 {
                        break;
                    }
                }
                if depth != 0 {
                    self.error_expected("`)`");
                }
            }
            self.finish();
        }
    }

    fn declaration(&mut self) {
        let cp = self.checkpoint();
        self.annotations();
        self.declaration_at(cp);
    }

    fn declaration_at(&mut self, cp: Checkpoint) {
        match self.current() {
            Some(ONEWAY_KW | INTERFACE_KW) => self.interface(cp),
            Some(PARCELABLE_KW) => self.parcelable_or_union(cp, PARCELABLE_DECL),
            Some(UNION_KW) => self.parcelable_or_union(cp, UNION_DECL),
            Some(ENUM_KW) => self.enum_decl(cp),
            _ => self.recover_at(cp, "Deklaration (`interface`, `parcelable`, `union`, `enum`) erwartet", true),
        }
    }

    fn interface(&mut self, cp: Checkpoint) {
        self.start_at(cp, INTERFACE_DECL);
        self.eat(ONEWAY_KW);
        self.expect(INTERFACE_KW, "`interface`");
        self.name();
        self.body(Self::interface_item);
        self.finish();
    }

    /// `{ item* }` – tolerant to a missing closing brace.
    fn body(&mut self, item: fn(&mut Self)) {
        if !self.at(L_BRACE) {
            self.error_expected("`{`");
            return;
        }
        let open = self.current_range();
        self.bump();
        loop {
            match self.current() {
                None => {
                    self.errors.push(SyntaxError {
                        range: open,
                        message: "nicht geschlossene `{` – `}` erwartet".into(),
                    });
                    break;
                }
                Some(R_BRACE) => {
                    self.bump();
                    break;
                }
                Some(_) => {
                    let before = self.pos;
                    item(self);
                    if self.pos == before {
                        self.recover("unerwartetes Token", true);
                    }
                }
            }
        }
    }

    fn interface_item(&mut self) {
        let cp = self.checkpoint();
        self.annotations();
        match self.current() {
            Some(CONST_KW) => self.const_decl(cp),
            Some(INTERFACE_KW | PARCELABLE_KW | UNION_KW | ENUM_KW) => self.declaration_at(cp),
            Some(ONEWAY_KW) if self.nth(1) == Some(INTERFACE_KW) => self.declaration_at(cp),
            Some(ONEWAY_KW | IDENT | VOID_KW) => self.method(cp),
            _ => self.recover_at(cp, "Methode, Konstante oder Deklaration erwartet", true),
        }
    }

    fn method(&mut self, cp: Checkpoint) {
        self.start_at(cp, METHOD);
        self.eat(ONEWAY_KW);
        self.type_ref();
        self.name();
        self.param_list();
        if self.at(EQ) {
            self.start(METHOD_ID);
            self.bump();
            if !self.eat(INT_LIT) {
                self.error_expected("Transaktions-ID");
            }
            self.finish();
        }
        self.expect(SEMICOLON, "`;`");
        self.finish();
    }

    fn param_list(&mut self) {
        self.start(PARAM_LIST);
        if self.expect(L_PAREN, "`(`") {
            if !self.at(R_PAREN) {
                loop {
                    self.param();
                    if !self.eat(COMMA) {
                        break;
                    }
                }
            }
            self.expect(R_PAREN, "`)`");
        }
        self.finish();
    }

    fn param(&mut self) {
        self.start(PARAM);
        self.annotations();
        self.direction();
        self.type_ref();
        self.name();
        self.finish();
    }

    fn direction(&mut self) {
        if matches!(self.current(), Some(IN_KW | OUT_KW | INOUT_KW)) {
            self.start(DIRECTION);
            self.bump();
            self.finish();
        }
    }

    fn type_ref(&mut self) {
        self.start(TYPE);
        self.annotations();
        match self.current() {
            Some(VOID_KW) => self.bump(),
            Some(IDENT) => {
                self.bump();
                while self.at(DOT) && self.nth(1) == Some(IDENT) {
                    self.bump();
                    self.bump();
                }
                if self.at(L_ANGLE) {
                    self.start(TYPE_ARGS);
                    self.bump();
                    loop {
                        self.type_ref();
                        if !self.eat(COMMA) {
                            break;
                        }
                    }
                    self.expect(R_ANGLE, "`>`");
                    self.finish();
                }
            }
            _ => self.error_expected("Typ"),
        }
        while self.at(L_BRACK) {
            self.bump();
            if matches!(self.current(), Some(INT_LIT | IDENT)) {
                self.bump();
            }
            self.expect(R_BRACK, "`]`");
        }
        self.finish();
    }

    fn const_decl(&mut self, cp: Checkpoint) {
        self.start_at(cp, CONST_DECL);
        self.bump(); // const
        self.type_ref();
        self.name();
        if self.expect(EQ, "`=`") {
            self.expr();
        }
        self.expect(SEMICOLON, "`;`");
        self.finish();
    }

    /// Opaque constant expression: balanced tokens up to `;`, `,` or `}` at depth 0.
    fn expr(&mut self) {
        self.start(EXPR);
        let mut depth = 0usize;
        let mut any = false;
        while let Some(k) = self.current() {
            if depth == 0 && (matches!(k, SEMICOLON | COMMA | R_BRACE | R_PAREN) || k.is_recovery_start()) {
                break;
            }
            match k {
                L_PAREN | L_BRACE | L_BRACK => depth += 1,
                R_PAREN | R_BRACE | R_BRACK => depth = depth.saturating_sub(1),
                _ => {}
            }
            self.bump();
            any = true;
        }
        if !any {
            self.error_expected("Ausdruck");
        }
        self.finish();
    }

    fn parcelable_or_union(&mut self, cp: Checkpoint, kind: SyntaxKind) {
        self.start_at(cp, kind);
        self.bump(); // parcelable | union
        self.name();
        if self.at(L_ANGLE) {
            // generic parcelable `parcelable Foo<T, U>`
            self.start(TYPE_ARGS);
            self.bump();
            loop {
                self.name();
                if !self.eat(COMMA) {
                    break;
                }
            }
            self.expect(R_ANGLE, "`>`");
            self.finish();
        }
        if self.at(L_BRACE) {
            self.body(Self::field_item);
        } else {
            // unstructured parcelable: `parcelable Foo cpp_header "a.h";`
            while self.at(IDENT) && matches!(self.current_text(), "cpp_header" | "ndk_header" | "rust_type") {
                self.bump();
                if !self.eat(STRING_LIT) {
                    self.error_expected("Zeichenkette");
                }
            }
            self.expect(SEMICOLON, "`;` oder `{`");
        }
        self.finish();
    }

    fn field_item(&mut self) {
        let cp = self.checkpoint();
        self.annotations();
        match self.current() {
            Some(CONST_KW) => self.const_decl(cp),
            Some(PARCELABLE_KW | UNION_KW | ENUM_KW | INTERFACE_KW) => self.declaration_at(cp),
            Some(IDENT | IN_KW | OUT_KW | INOUT_KW) => {
                self.start_at(cp, FIELD);
                self.direction(); // not allowed – reported by the checker
                self.type_ref();
                self.name();
                if self.eat(EQ) {
                    self.expr();
                }
                self.expect(SEMICOLON, "`;`");
                self.finish();
            }
            _ => self.recover_at(cp, "Feld, Konstante oder Deklaration erwartet", true),
        }
    }

    fn enum_decl(&mut self, cp: Checkpoint) {
        self.start_at(cp, ENUM_DECL);
        self.bump(); // enum
        self.name();
        if !self.at(L_BRACE) {
            self.error_expected("`{`");
            self.finish();
            return;
        }
        let open = self.current_range();
        self.bump();
        loop {
            match self.current() {
                None => {
                    self.errors.push(SyntaxError { range: open, message: "nicht geschlossene `{` – `}` erwartet".into() });
                    break;
                }
                Some(R_BRACE) => {
                    self.bump();
                    break;
                }
                Some(IDENT | AT) => {
                    self.start(ENUMERATOR);
                    self.annotations();
                    self.name();
                    if self.eat(EQ) {
                        self.expr();
                    }
                    self.finish();
                    if !self.eat(COMMA) && !self.at(R_BRACE) {
                        self.error_expected("`,` oder `}`");
                        if !self.at(IDENT) {
                            self.recover("unerwartetes Token im Enum", true);
                        }
                    }
                }
                Some(_) => self.recover("Enumerator erwartet", true),
            }
        }
        self.finish();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn roundtrip_and_no_errors_for_valid_file() {
        let src = "package a.b;\nimport a.b.C;\n/** doc */\n@VintfStability\ninterface I {\n  const int X = 1 << 2;\n  void f(in C c, @nullable String s) = 3;\n  oneway void g(in int[] x);\n  parcelable Inner { int a = 1; List<String> l; }\n}\n";
        let p = parse(src);
        assert_eq!(p.syntax().to_string(), src);
        assert!(p.errors.is_empty(), "{:?}", p.errors);
    }

    #[test]
    fn broken_input_is_lossless_and_reports_errors() {
        let src = "package a;\noneway interface I {\n int f(Bar b)\n void g(;\n";
        let p = parse(src);
        assert_eq!(p.syntax().to_string(), src);
        assert!(!p.errors.is_empty());
        assert!(p.errors.iter().any(|e| e.message.contains("`}`")));
    }

    #[test]
    fn every_prefix_parses_without_panic() {
        let src = "package com.example;\nimport com.example.Bar;\n@Backing(type=\"byte\") enum E { A = 1, B }\nparcelable P cpp_header \"p.h\";\nunion U { int a; String b; }\noneway interface IFoo { int send(Bar bar); void ok(in Bar bar) = 2; }\n";
        for i in 0..=src.len() {
            if !src.is_char_boundary(i) {
                continue;
            }
            let p = parse(&src[..i]);
            assert_eq!(p.syntax().to_string(), &src[..i]);
        }
    }
}
