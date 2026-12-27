//! SyntaxKind und rowan-Sprache für Smali.

#[allow(non_camel_case_types, clippy::upper_case_acronyms)]
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, PartialOrd, Ord)]
#[repr(u16)]
pub enum SyntaxKind {
    // Tokens
    WHITESPACE = 0,
    NEWLINE,
    COMMENT,
    DIRECTIVE,
    IDENT,
    REGISTER,
    LABEL,
    CLASS_TYPE,
    ARRAY_TYPE,
    TYPED_NAME,
    TYPED_STRING,
    PROTO,
    STRING,
    CHAR,
    NUMBER,
    ARROW,
    COMMA,
    LBRACE,
    RBRACE,
    LPAREN,
    RPAREN,
    DOTDOT,
    EQUALS,
    COLON,
    ERROR_TOKEN,
    // Knoten
    FILE,
    CLASS_DIRECTIVE,
    FIELD,
    METHOD,
    METHOD_HEADER,
    METHOD_END,
    DIRECTIVE_LINE,
    INSN,
    LABEL_DEF,
    CATCH,
    PAYLOAD,
    PAYLOAD_ENTRY,
    ANNOTATION,
    ERROR,
}

use SyntaxKind::*;

const ALL: [SyntaxKind; 39] = [
    WHITESPACE, NEWLINE, COMMENT, DIRECTIVE, IDENT, REGISTER, LABEL, CLASS_TYPE, ARRAY_TYPE, TYPED_NAME,
    TYPED_STRING, PROTO, STRING, CHAR, NUMBER, ARROW, COMMA, LBRACE, RBRACE, LPAREN, RPAREN, DOTDOT, EQUALS,
    COLON, ERROR_TOKEN, FILE, CLASS_DIRECTIVE, FIELD, METHOD, METHOD_HEADER, METHOD_END, DIRECTIVE_LINE, INSN,
    LABEL_DEF, CATCH, PAYLOAD, PAYLOAD_ENTRY, ANNOTATION, ERROR,
];

impl SyntaxKind {
    pub fn is_trivia(self) -> bool {
        matches!(self, WHITESPACE | NEWLINE | COMMENT)
    }
}

impl From<SyntaxKind> for rowan::SyntaxKind {
    fn from(kind: SyntaxKind) -> Self {
        rowan::SyntaxKind(kind as u16)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, PartialOrd, Ord)]
pub enum SmaliLanguage {}

impl rowan::Language for SmaliLanguage {
    type Kind = SyntaxKind;

    fn kind_from_raw(raw: rowan::SyntaxKind) -> SyntaxKind {
        ALL.get(raw.0 as usize).copied().unwrap_or(ERROR)
    }

    fn kind_to_raw(kind: SyntaxKind) -> rowan::SyntaxKind {
        kind.into()
    }
}

pub type SyntaxNode = rowan::SyntaxNode<SmaliLanguage>;
pub type SyntaxToken = rowan::SyntaxToken<SmaliLanguage>;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn all_table_matches_discriminants() {
        for (i, k) in ALL.iter().enumerate() {
            assert_eq!(*k as usize, i);
        }
    }
}
