//! logos based lexer. Never fails: unknown input becomes `ERROR` tokens, trivia
//! (whitespace and comments) is kept so the tree stays lossless.

use logos::Logos;

use crate::syntax::{SyntaxKind, TextRange, TextSize};

#[derive(Logos, Debug, Clone, Copy, PartialEq, Eq)]
enum Tok {
    #[regex(r"[ \t\r\n\x0C]+")]
    Whitespace,
    #[token("//", line_comment)]
    LineComment,
    #[token("/*", block_comment)]
    BlockComment,

    #[token("package")]
    Package,
    #[token("import")]
    Import,
    #[token("interface")]
    Interface,
    #[token("oneway")]
    Oneway,
    #[token("parcelable")]
    Parcelable,
    #[token("union")]
    Union,
    #[token("enum")]
    Enum,
    #[token("const")]
    Const,
    #[token("in")]
    In,
    #[token("out")]
    Out,
    #[token("inout")]
    Inout,
    #[token("void")]
    Void,

    #[regex(r"[A-Za-z_][A-Za-z0-9_]*")]
    Ident,
    #[regex(r"0[xX][0-9a-fA-F]+[lL]?|[0-9]+[lL]?")]
    Int,
    #[regex(r"[0-9]+\.[0-9]*([eE][+-]?[0-9]+)?[fFdD]?|[0-9]+[eE][+-]?[0-9]+[fFdD]?|[0-9]+[fFdD]")]
    Float,
    #[regex(r#""([^"\\\n]|\\.)*""#)]
    Str,
    #[regex(r"'([^'\\\n]|\\.)'")]
    Char,

    #[token("{")]
    LBrace,
    #[token("}")]
    RBrace,
    #[token("(")]
    LParen,
    #[token(")")]
    RParen,
    #[token("[")]
    LBrack,
    #[token("]")]
    RBrack,
    #[token("<")]
    LAngle,
    #[token(">")]
    RAngle,
    #[token(";")]
    Semi,
    #[token(",")]
    Comma,
    #[token(".")]
    Dot,
    #[token("=")]
    Eq,
    #[token("@")]
    At,
    #[regex(r"[-+*/%|&^~!?:]")]
    Op,
}

fn line_comment(lex: &mut logos::Lexer<Tok>) {
    let rest = lex.remainder();
    let len = rest.find('\n').unwrap_or(rest.len());
    lex.bump(len);
}

fn block_comment(lex: &mut logos::Lexer<Tok>) {
    let rest = lex.remainder();
    // Unterminated comments run to the end of the file; the parser reports them.
    let len = rest.find("*/").map(|i| i + 2).unwrap_or(rest.len());
    lex.bump(len);
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Token {
    pub kind: SyntaxKind,
    pub range: TextRange,
}

/// Lexer-level problem (unterminated comment, stray character …).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LexError {
    pub range: TextRange,
    pub message: String,
}

pub fn lex(src: &str) -> (Vec<Token>, Vec<LexError>) {
    let mut tokens = Vec::new();
    let mut errors = Vec::new();
    let mut lexer = Tok::lexer(src);
    while let Some(res) = lexer.next() {
        let span = lexer.span();
        let range = TextRange::new(TextSize::from(span.start as u32), TextSize::from(span.end as u32));
        let kind = match res {
            Ok(tok) => map(tok),
            Err(()) => {
                errors.push(LexError { range, message: format!("unerwartetes Zeichen `{}`", &src[span.clone()]) });
                SyntaxKind::ERROR
            }
        };
        if kind == SyntaxKind::COMMENT && src[span.clone()].starts_with("/*") && !src[span.clone()][2..].ends_with("*/") {
            errors.push(LexError { range, message: "nicht geschlossener Kommentar `/*`".into() });
        }
        tokens.push(Token { kind, range });
    }
    (tokens, errors)
}

fn map(tok: Tok) -> SyntaxKind {
    use SyntaxKind as K;
    match tok {
        Tok::Whitespace => K::WHITESPACE,
        Tok::LineComment | Tok::BlockComment => K::COMMENT,
        Tok::Package => K::PACKAGE_KW,
        Tok::Import => K::IMPORT_KW,
        Tok::Interface => K::INTERFACE_KW,
        Tok::Oneway => K::ONEWAY_KW,
        Tok::Parcelable => K::PARCELABLE_KW,
        Tok::Union => K::UNION_KW,
        Tok::Enum => K::ENUM_KW,
        Tok::Const => K::CONST_KW,
        Tok::In => K::IN_KW,
        Tok::Out => K::OUT_KW,
        Tok::Inout => K::INOUT_KW,
        Tok::Void => K::VOID_KW,
        Tok::Ident => K::IDENT,
        Tok::Int => K::INT_LIT,
        Tok::Float => K::FLOAT_LIT,
        Tok::Str => K::STRING_LIT,
        Tok::Char => K::CHAR_LIT,
        Tok::LBrace => K::L_BRACE,
        Tok::RBrace => K::R_BRACE,
        Tok::LParen => K::L_PAREN,
        Tok::RParen => K::R_PAREN,
        Tok::LBrack => K::L_BRACK,
        Tok::RBrack => K::R_BRACK,
        Tok::LAngle => K::L_ANGLE,
        Tok::RAngle => K::R_ANGLE,
        Tok::Semi => K::SEMICOLON,
        Tok::Comma => K::COMMA,
        Tok::Dot => K::DOT,
        Tok::Eq => K::EQ,
        Tok::At => K::AT,
        Tok::Op => K::OPERATOR,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn keywords_and_trivia() {
        let (toks, errs) = lex("oneway interface I { // c\n void a(in int[] x); }");
        assert!(errs.is_empty());
        let kinds: Vec<_> = toks.iter().map(|t| t.kind).filter(|k| !k.is_trivia()).collect();
        use SyntaxKind::*;
        assert_eq!(
            kinds,
            vec![
                ONEWAY_KW, INTERFACE_KW, IDENT, L_BRACE, VOID_KW, IDENT, L_PAREN, IN_KW, IDENT, L_BRACK, R_BRACK,
                IDENT, R_PAREN, SEMICOLON, R_BRACE
            ]
        );
        assert!(toks.iter().any(|t| t.kind == COMMENT));
    }

    #[test]
    fn errors_become_tokens() {
        let (toks, errs) = lex("interface # I /* open");
        assert_eq!(errs.len(), 2);
        assert!(toks.iter().any(|t| t.kind == SyntaxKind::ERROR));
        let total: u32 = toks.iter().map(|t| u32::from(t.range.len())).sum();
        assert_eq!(total as usize, "interface # I /* open".len());
    }

    #[test]
    fn identifier_prefixed_by_keyword() {
        let (toks, _) = lex("input inout");
        assert_eq!(toks[0].kind, SyntaxKind::IDENT);
        assert_eq!(toks[2].kind, SyntaxKind::INOUT_KW);
    }
}
