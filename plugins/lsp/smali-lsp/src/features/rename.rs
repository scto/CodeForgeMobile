//! Rename – nur Labels, strikt auf die umschließende `.method` begrenzt.

use rowan::{TextRange, TextSize};

use super::token_at;
use crate::document::Document;
use crate::syntax::SyntaxKind::*;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LabelTarget {
    /// Name ohne `:`
    pub name: String,
    /// Bereich des Namens (ohne `:`) unter dem Cursor
    pub range: TextRange,
    /// Bereich der umschließenden Methode
    pub method: TextRange,
}

fn name_range(token_range: TextRange) -> TextRange {
    TextRange::new(token_range.start() + TextSize::from(1), token_range.end())
}

/// `prepareRename`: nur auf einem Label innerhalb einer Methode.
pub fn prepare(doc: &Document, offset: TextSize) -> Option<LabelTarget> {
    let root = doc.root();
    let tok = token_at(&root, offset)?;
    if tok.kind() != LABEL || tok.parent()?.ancestors().any(|a| a.kind() == ANNOTATION) {
        return None;
    }
    let m = doc.model.method_at(offset)?;
    Some(LabelTarget { name: tok.text()[1..].to_string(), range: name_range(tok.text_range()), method: m.range })
}

pub fn is_valid_label(name: &str) -> bool {
    !name.is_empty() && name.chars().all(|c| c.is_ascii_alphanumeric() || matches!(c, '_' | '$' | '-'))
}

/// Liefert alle zu ersetzenden Namensbereiche (Definition + Verwendungen in derselben Methode).
pub fn rename(doc: &Document, offset: TextSize, new_name: &str) -> Result<Vec<TextRange>, String> {
    let target = prepare(doc, offset).ok_or("Nur Labels (`:name`) innerhalb einer Methode können umbenannt werden")?;
    let new_name = new_name.strip_prefix(':').unwrap_or(new_name);
    if !is_valid_label(new_name) {
        return Err(format!("ungültiger Labelname `{new_name}` – erlaubt: [A-Za-z0-9_$-]+"));
    }
    let m = doc
        .model
        .methods
        .iter()
        .find(|m| m.range == target.method)
        .ok_or("Methode nicht gefunden")?;
    if new_name != target.name && m.label_defs.iter().any(|(n, _)| n == new_name) {
        return Err(format!("Label `:{new_name}` existiert in `{}` bereits", m.name));
    }
    let mut ranges: Vec<TextRange> = m
        .label_defs
        .iter()
        .filter(|(n, _)| *n == target.name)
        .map(|(_, r)| name_range(*r))
        .chain(m.label_refs.iter().filter(|r| r.name == target.name).map(|r| name_range(r.range)))
        .collect();
    ranges.sort_by_key(|r| r.start());
    ranges.dedup();
    Ok(ranges)
}
