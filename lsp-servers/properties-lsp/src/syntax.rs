//! Knoten- und Token-Arten des verlustfreien CST.

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash)]
#[repr(u16)]
pub enum SyntaxKind {
    // Tokens
    Whitespace = 0,
    Newline,
    CommentText,
    KeyText,
    SeparatorText,
    ValueText,
    /// Backslash + Zeilenumbruch + führender Leerraum der Folgezeile.
    ContinuationToken,
    // Knoten
    File,
    Entry,
    Key,
    Separator,
    Value,
    Comment,
    Blank,
}

impl SyntaxKind {
    const LAST: u16 = SyntaxKind::Blank as u16;

    fn from_raw(raw: u16) -> Self {
        use SyntaxKind::*;
        const ALL: [SyntaxKind; SyntaxKind::LAST as usize + 1] = [
            Whitespace,
            Newline,
            CommentText,
            KeyText,
            SeparatorText,
            ValueText,
            ContinuationToken,
            File,
            Entry,
            Key,
            Separator,
            Value,
            Comment,
            Blank,
        ];
        ALL[usize::from(raw.min(Self::LAST))]
    }
}

impl From<SyntaxKind> for rowan::SyntaxKind {
    fn from(kind: SyntaxKind) -> Self {
        Self(kind as u16)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash)]
pub enum PropertiesLang {}

impl rowan::Language for PropertiesLang {
    type Kind = SyntaxKind;

    fn kind_from_raw(raw: rowan::SyntaxKind) -> Self::Kind {
        SyntaxKind::from_raw(raw.0)
    }

    fn kind_to_raw(kind: Self::Kind) -> rowan::SyntaxKind {
        kind.into()
    }
}

pub type SyntaxNode = rowan::SyntaxNode<PropertiesLang>;
pub type SyntaxToken = rowan::SyntaxToken<PropertiesLang>;
