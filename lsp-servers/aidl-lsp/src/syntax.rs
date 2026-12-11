//! Syntax kinds and the rowan language definition for AIDL.

#[allow(non_camel_case_types)]
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash)]
#[repr(u16)]
pub enum SyntaxKind {
    // ---- trivia -------------------------------------------------------
    WHITESPACE = 0,
    COMMENT,

    // ---- literals / names ---------------------------------------------
    IDENT,
    INT_LIT,
    FLOAT_LIT,
    STRING_LIT,
    CHAR_LIT,

    // ---- keywords -----------------------------------------------------
    PACKAGE_KW,
    IMPORT_KW,
    INTERFACE_KW,
    ONEWAY_KW,
    PARCELABLE_KW,
    UNION_KW,
    ENUM_KW,
    CONST_KW,
    IN_KW,
    OUT_KW,
    INOUT_KW,
    VOID_KW,

    // ---- punctuation --------------------------------------------------
    L_BRACE,
    R_BRACE,
    L_PAREN,
    R_PAREN,
    L_BRACK,
    R_BRACK,
    L_ANGLE,
    R_ANGLE,
    SEMICOLON,
    COMMA,
    DOT,
    EQ,
    AT,
    /// Operators only used inside constant expressions (`+ - * / % | & ^ ~ ! ? :`).
    OPERATOR,

    /// Unknown / unlexable input.
    ERROR,

    // ---- nodes --------------------------------------------------------
    SOURCE_FILE,
    PACKAGE_DECL,
    IMPORT_DECL,
    QUALIFIED_NAME,
    INTERFACE_DECL,
    PARCELABLE_DECL,
    UNION_DECL,
    ENUM_DECL,
    ENUMERATOR,
    METHOD,
    PARAM_LIST,
    PARAM,
    DIRECTION,
    TYPE,
    TYPE_ARGS,
    ANNOTATION,
    FIELD,
    CONST_DECL,
    EXPR,
    METHOD_ID,
    ERROR_NODE,
}

use SyntaxKind::*;

impl SyntaxKind {
    pub fn is_trivia(self) -> bool {
        matches!(self, WHITESPACE | COMMENT)
    }

    pub fn is_keyword(self) -> bool {
        (PACKAGE_KW as u16..=VOID_KW as u16).contains(&(self as u16))
    }

    /// Tokens that start a top-level declaration or a new item: the parser
    /// re-synchronises on them after an error.
    pub fn is_recovery_start(self) -> bool {
        matches!(
            self,
            PACKAGE_KW | IMPORT_KW | INTERFACE_KW | PARCELABLE_KW | UNION_KW | ENUM_KW | ONEWAY_KW
        )
    }

    fn from_raw(raw: u16) -> Self {
        assert!(raw <= ERROR_NODE as u16, "invalid raw SyntaxKind {raw}");
        // SAFETY: `SyntaxKind` is `repr(u16)`, its discriminants are contiguous
        // from 0 to ERROR_NODE and `raw` was checked to be in range.
        unsafe { std::mem::transmute::<u16, SyntaxKind>(raw) }
    }
}

impl From<SyntaxKind> for rowan::SyntaxKind {
    fn from(kind: SyntaxKind) -> Self {
        Self(kind as u16)
    }
}

#[derive(Debug, Copy, Clone, PartialEq, Eq, PartialOrd, Ord, Hash)]
pub enum AidlLanguage {}

impl rowan::Language for AidlLanguage {
    type Kind = SyntaxKind;

    fn kind_from_raw(raw: rowan::SyntaxKind) -> Self::Kind {
        SyntaxKind::from_raw(raw.0)
    }

    fn kind_to_raw(kind: Self::Kind) -> rowan::SyntaxKind {
        kind.into()
    }
}

pub type SyntaxNode = rowan::SyntaxNode<AidlLanguage>;
pub type SyntaxToken = rowan::SyntaxToken<AidlLanguage>;
pub type SyntaxElement = rowan::SyntaxElement<AidlLanguage>;
pub use rowan::{TextRange, TextSize};
