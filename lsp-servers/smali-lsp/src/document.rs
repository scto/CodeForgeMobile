//! Offenes Dokument: Rope (inkrementelle Edits), CST (GreenNode, `Send`) und Modell.

use ropey::Rope;
use rowan::GreenNode;
use tower_lsp_server::ls_types::TextDocumentContentChangeEvent;

use crate::ast::FileModel;
use crate::line_index;
use crate::parser::{SyntaxError, parse};
use crate::syntax::SyntaxNode;

#[derive(Debug, Clone)]
pub struct Document {
    pub rope: Rope,
    pub text: String,
    pub version: i32,
    pub green: GreenNode,
    pub errors: Vec<SyntaxError>,
    pub model: FileModel,
}

impl Document {
    pub fn new(text: &str, version: i32) -> Self {
        let parse = parse(text);
        let model = FileModel::build(&parse.syntax());
        Self {
            rope: Rope::from_str(text),
            text: text.to_string(),
            version,
            green: parse.green,
            errors: parse.errors,
            model,
        }
    }

    pub fn apply_changes(&mut self, changes: Vec<TextDocumentContentChangeEvent>, version: i32) {
        for ch in changes {
            match ch.range {
                Some(r) => {
                    let len = self.rope.len_chars();
                    let start = line_index::char_index(&self.rope, r.start).unwrap_or(len);
                    let end = line_index::char_index(&self.rope, r.end).unwrap_or(len).max(start);
                    self.rope.remove(start..end);
                    self.rope.insert(start, &ch.text);
                }
                None => self.rope = Rope::from_str(&ch.text),
            }
        }
        self.version = version;
        self.reparse();
    }

    fn reparse(&mut self) {
        self.text = self.rope.to_string();
        let parse = parse(&self.text);
        self.model = FileModel::build(&parse.syntax());
        self.green = parse.green;
        self.errors = parse.errors;
    }

    pub fn root(&self) -> SyntaxNode {
        SyntaxNode::new_root(self.green.clone())
    }
}
