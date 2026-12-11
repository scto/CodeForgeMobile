//! Go-to-Definition: Klassendeskriptoren und Member workspace-weit (Index), Labels methodenlokal.

use rowan::{TextRange, TextSize};
use tower_lsp_server::ls_types::{Location, Uri};

use super::{MemberKind, member_ref_at, token_at, type_at};
use crate::dalvik::descriptor::class_part;
use crate::document::Document;
use crate::index::WorkspaceIndex;
use crate::line_index;
use crate::syntax::SyntaxKind::*;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Target {
    /// Label in derselben Methode
    Local(TextRange),
    Class(String),
    Method { class: String, name: String, proto: String },
    Field { class: String, name: String },
}

/// Was liegt unter dem Cursor?
pub fn target_at(doc: &Document, offset: TextSize) -> Option<Target> {
    let root = doc.root();
    let tok = token_at(&root, offset)?;

    if tok.kind() == LABEL {
        let m = doc.model.method_at(offset)?;
        let name = &tok.text()[1..];
        return m.label_defs.iter().find(|(n, _)| n == name).map(|(_, r)| Target::Local(*r));
    }

    if let Some(mr) = member_ref_at(&tok) {
        let on_member = tok.kind() == ARROW || mr.name_range.contains_inclusive(offset);
        if on_member {
            let class = class_part(&mr.owner)?.to_string();
            return Some(match mr.kind {
                MemberKind::Method { proto } => Target::Method { class, name: mr.name, proto },
                MemberKind::Field { .. } => Target::Field { class, name: mr.name },
            });
        }
    }

    let t = type_at(&tok, offset)?;
    class_part(&t.desc).map(|c| Target::Class(c.to_string()))
}

/// Löst ein Ziel zu einer Location auf. Die eigene Datei wird ohne Index aufgelöst.
pub fn resolve(doc: &Document, uri: &Uri, target: &Target, index: &WorkspaceIndex) -> Option<Location> {
    let own = doc.model.class.as_ref().map(|c| c.desc.as_str());
    match target {
        Target::Local(r) => Some(Location::new(uri.clone(), line_index::range(&doc.rope, *r))),
        Target::Class(c) => {
            if own == Some(c.as_str()) {
                let r = doc.model.class.as_ref()?.range;
                return Some(Location::new(uri.clone(), line_index::range(&doc.rope, r)));
            }
            index.get(c).map(|e| e.location())
        }
        Target::Method { class, name, proto } => {
            if own == Some(class.as_str()) {
                let m = doc
                    .model
                    .methods
                    .iter()
                    .find(|m| &m.name == name && &m.proto == proto)
                    .or_else(|| doc.model.methods.iter().find(|m| &m.name == name))?;
                return Some(Location::new(uri.clone(), line_index::range(&doc.rope, m.name_range)));
            }
            index.method(class, name, proto).or_else(|| index.get(class).map(|e| e.location()))
        }
        Target::Field { class, name } => {
            if own == Some(class.as_str()) {
                let f = doc.model.fields.iter().find(|f| &f.name == name)?;
                return Some(Location::new(uri.clone(), line_index::range(&doc.rope, f.name_range)));
            }
            index.field(class, name).or_else(|| index.get(class).map(|e| e.location()))
        }
    }
}
