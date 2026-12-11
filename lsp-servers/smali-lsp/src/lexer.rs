//! Lexer (logos). Verlustfrei: jedes Byte landet in genau einem Token.

use logos::Logos;

use crate::syntax::SyntaxKind;

#[derive(Logos, Debug, Clone, Copy, PartialEq, Eq)]
enum Tok {
    #[regex(r"[ \t]+")]
    Whitespace,
    #[regex(r"\r\n|\n|\r")]
    Newline,
    #[regex(r"#[^\r\n]*", allow_greedy = true)]
    Comment,
    #[regex(r"\.[a-z][a-z0-9\-]*")]
    Directive,
    #[regex(r"[vp][0-9]+", priority = 20)]
    Register,
    #[regex(r":[A-Za-z0-9_$\-]+")]
    Label,
    /// `Lpkg/Name;` – Namen dürfen `$`, `-` und Unicode enthalten.
    #[regex(r#"L[^;\s(),{}#:<>\[\]"=]+;"#)]
    ClassType,
    #[regex(r#"\[+([ZBSCIJFD]|L[^;\s(),{}#:<>\[\]"=]+;)"#)]
    ArrayType,
    /// `name:Typ` (Feld-Deklaration, Feldreferenz)
    #[regex(r#"[A-Za-z_$<\u{80}-\u{10FFFF}][A-Za-z0-9_$<>\-\u{80}-\u{10FFFF}]*:\[*([ZBSCIJFD]|L[^;\s(),{}#:<>\[\]"=]+;)"#)]
    TypedName,
    /// `"name":Typ` (`.local`)
    #[regex(r#""([^"\\\r\n]|\\.)*":\[*([ZBSCIJFD]|L[^;\s(),{}#:<>\[\]"=]+;)"#)]
    TypedString,
    /// Parameterliste eines Prototyps inklusive Klammern: `(IJ[Ljava/lang/String;)`
    #[regex(r"\([^()\s]*\)")]
    Proto,
    #[regex(r#"[A-Za-z_$<\u{80}-\u{10FFFF}][A-Za-z0-9_$<>\-/\u{80}-\u{10FFFF}]*"#)]
    Ident,
    #[regex(r#""([^"\\\r\n]|\\.)*""#)]
    String,
    #[regex(r"'([^'\\\r\n]|\\[^'\r\n]*)'")]
    Char,
    #[regex(r"[+\-]?(0[xX][0-9a-fA-F]+|[0-9]+(\.[0-9]+)?([eE][+\-]?[0-9]+)?)[LlSsTtFfDd]?")]
    #[regex(r"[+\-](Infinity|NaN)[FfDd]?")]
    Number,
    #[token("->")]
    Arrow,
    #[token(",")]
    Comma,
    #[token("{")]
    LBrace,
    #[token("}")]
    RBrace,
    #[token("(")]
    LParen,
    #[token(")")]
    RParen,
    #[token("..")]
    DotDot,
    #[token("=")]
    Equals,
    #[token(":")]
    Colon,
}

fn map(tok: Tok) -> SyntaxKind {
    use SyntaxKind as K;
    match tok {
        Tok::Whitespace => K::WHITESPACE,
        Tok::Newline => K::NEWLINE,
        Tok::Comment => K::COMMENT,
        Tok::Directive => K::DIRECTIVE,
        Tok::Register => K::REGISTER,
        Tok::Label => K::LABEL,
        Tok::ClassType => K::CLASS_TYPE,
        Tok::ArrayType => K::ARRAY_TYPE,
        Tok::TypedName => K::TYPED_NAME,
        Tok::TypedString => K::TYPED_STRING,
        Tok::Proto => K::PROTO,
        Tok::Ident => K::IDENT,
        Tok::String => K::STRING,
        Tok::Char => K::CHAR,
        Tok::Number => K::NUMBER,
        Tok::Arrow => K::ARROW,
        Tok::Comma => K::COMMA,
        Tok::LBrace => K::LBRACE,
        Tok::RBrace => K::RBRACE,
        Tok::LParen => K::LPAREN,
        Tok::RParen => K::RPAREN,
        Tok::DotDot => K::DOTDOT,
        Tok::Equals => K::EQUALS,
        Tok::Colon => K::COLON,
    }
}

/// Zerlegt `text` in (Kind, Textstück). Unbekannte Zeichen werden zu `ERROR_TOKEN`.
pub fn lex(text: &str) -> Vec<(SyntaxKind, &str)> {
    let mut out: Vec<(SyntaxKind, &str)> = Vec::new();
    // BOM als Whitespace behandeln
    let body = match text.strip_prefix('\u{feff}') {
        Some(rest) => {
            out.push((SyntaxKind::WHITESPACE, &text[..3]));
            rest
        }
        None => text,
    };
    let base = text.len() - body.len();
    let mut lexer = Tok::lexer(body);
    while let Some(res) = lexer.next() {
        let span = lexer.span();
        let kind = match res {
            Ok(t) => map(t),
            Err(()) => SyntaxKind::ERROR_TOKEN,
        };
        // aufeinanderfolgende Fehlerzeichen zusammenfassen
        if kind == SyntaxKind::ERROR_TOKEN
            && let Some((SyntaxKind::ERROR_TOKEN, prev)) = out.last_mut()
        {
            let start = prev.as_ptr() as usize - text.as_ptr() as usize;
            *prev = &text[start..base + span.end];
            continue;
        }
        out.push((kind, &text[base + span.start..base + span.end]));
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;
    use SyntaxKind::*;

    fn kinds(s: &str) -> Vec<(SyntaxKind, &str)> {
        lex(s).into_iter().filter(|(k, _)| !k.is_trivia()).collect()
    }

    #[test]
    fn member_ref() {
        let t = kinds("invoke-virtual {p0, v1}, Lcom/example/Bar;->compute(IJ)[Ljava/lang/String;");
        assert_eq!(
            t,
            vec![
                (IDENT, "invoke-virtual"),
                (LBRACE, "{"),
                (REGISTER, "p0"),
                (COMMA, ","),
                (REGISTER, "v1"),
                (RBRACE, "}"),
                (COMMA, ","),
                (CLASS_TYPE, "Lcom/example/Bar;"),
                (ARROW, "->"),
                (IDENT, "compute"),
                (PROTO, "(IJ)"),
                (ARRAY_TYPE, "[Ljava/lang/String;"),
            ]
        );
    }

    #[test]
    fn field_ref_and_labels() {
        let t = kinds("iget v0, p0, Lcom/Foo;->count:I\n:cond_0\nconst/4 v0, -0x1");
        assert!(t.contains(&(TYPED_NAME, "count:I")));
        assert!(t.contains(&(LABEL, ":cond_0")));
        assert!(t.contains(&(IDENT, "const/4")));
        assert!(t.contains(&(NUMBER, "-0x1")));
    }

    #[test]
    fn lossless() {
        let s = "§ .class public Lä/ö;\r\n  # x\n\"a\\\"b\":I {v0 .. v3} '\\u0041'";
        let joined: String = lex(s).into_iter().map(|(_, t)| t).collect();
        assert_eq!(joined, s);
    }
}
