//! Zeilenorientierter, fehlertoleranter Parser → rowan-CST.
//!
//! FILE > CLASS_DIRECTIVE | FIELD | ANNOTATION | DIRECTIVE_LINE | METHOD | ERROR
//! METHOD > METHOD_HEADER, DIRECTIVE_LINE*, INSN*, LABEL_DEF*, CATCH*, PAYLOAD*, ANNOTATION*, METHOD_END?
//! PAYLOAD > DIRECTIVE_LINE, PAYLOAD_ENTRY*, DIRECTIVE_LINE(.end …)

use rowan::{GreenNode, GreenNodeBuilder, TextRange, TextSize};

use crate::lexer::lex;
use crate::syntax::SyntaxKind::{self, *};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SyntaxError {
    pub range: TextRange,
    pub message: String,
}

#[derive(Debug, Clone)]
pub struct Parse {
    pub green: GreenNode,
    pub errors: Vec<SyntaxError>,
}

impl Parse {
    pub fn syntax(&self) -> crate::syntax::SyntaxNode {
        crate::syntax::SyntaxNode::new_root(self.green.clone())
    }
}

enum Open {
    Method { header: TextRange },
    Annotation { start: TextRange },
    Payload { end: &'static str, start: TextRange },
}

struct Line<'a> {
    toks: &'a [(SyntaxKind, &'a str)],
    offs: &'a [usize],
}

impl Line<'_> {
    fn first(&self) -> Option<usize> {
        self.toks.iter().position(|(k, _)| !k.is_trivia())
    }

    /// Kopf der Zeile: Direktivname (`.end method` zusammengesetzt), sonst None.
    fn head(&self) -> Option<String> {
        let f = self.first()?;
        let (k, t) = self.toks[f];
        if k != DIRECTIVE {
            return None;
        }
        if t == ".end" {
            let next = self.toks[f + 1..].iter().find(|(k, _)| !k.is_trivia());
            if let Some((IDENT, w)) = next {
                return Some(format!(".end {w}"));
            }
        }
        Some(t.to_string())
    }

    /// Bereich ohne führende Leerzeichen und ohne Zeilenumbruch.
    fn content_range(&self) -> TextRange {
        let f = self.first().unwrap_or(0);
        let last = self
            .toks
            .iter()
            .rposition(|(k, _)| *k != NEWLINE)
            .unwrap_or(f);
        let start = self.offs[f];
        let end = self.offs[last] + self.toks[last].1.len();
        TextRange::new(TextSize::from(start as u32), TextSize::from(end as u32))
    }
}

struct Parser {
    b: GreenNodeBuilder<'static>,
    stack: Vec<Open>,
    errors: Vec<SyntaxError>,
}

impl Parser {
    fn tokens(&mut self, toks: &[(SyntaxKind, &str)]) {
        for (k, t) in toks {
            self.b.token((*k).into(), t);
        }
    }

    /// Eine Zeile als Knoten `kind` ausgeben (führende Leerzeichen und Umbruch außerhalb).
    fn line_node(&mut self, line: &Line<'_>, kind: SyntaxKind) {
        let Some(f) = line.first() else {
            self.tokens(line.toks);
            return;
        };
        let end = match line.toks.last() {
            Some((NEWLINE, _)) => line.toks.len() - 1,
            _ => line.toks.len(),
        };
        self.tokens(&line.toks[..f]);
        self.b.start_node(kind.into());
        self.tokens(&line.toks[f..end]);
        self.b.finish_node();
        self.tokens(&line.toks[end..]);
    }

    fn err(&mut self, range: TextRange, message: impl Into<String>) {
        self.errors.push(SyntaxError { range, message: message.into() });
    }

    fn close_top(&mut self, at_eof_or_recovery: bool) {
        if let Some(open) = self.stack.pop() {
            if at_eof_or_recovery {
                match &open {
                    Open::Method { header } => {
                        self.err(*header, "fehlendes `.end method`");
                    }
                    Open::Annotation { start } => {
                        self.err(*start, "fehlendes `.end annotation`");
                    }
                    Open::Payload { end, start } => {
                        self.err(*start, format!("fehlendes `{end}`"));
                    }
                }
            }
            self.b.finish_node();
        }
    }

    fn line(&mut self, line: &Line<'_>) {
        let Some(f) = line.first() else {
            self.tokens(line.toks);
            return;
        };
        let head = line.head();
        let h = head.as_deref().unwrap_or("");
        loop {
            match self.stack.last() {
                Some(Open::Annotation { .. }) => {
                    if h == ".end annotation" {
                        self.tokens(line.toks);
                        self.close_top(false);
                        return;
                    }
                    if h == ".method" || h == ".end method" || h == ".field" {
                        self.close_top(true);
                        continue;
                    }
                    self.tokens(line.toks);
                    return;
                }
                Some(Open::Payload { end, .. }) => {
                    if h == *end {
                        self.line_node(line, DIRECTIVE_LINE);
                        self.close_top(false);
                        return;
                    }
                    if h == ".method" || h == ".end method" || line.toks[f].0 == IDENT {
                        self.close_top(true);
                        continue;
                    }
                    self.line_node(line, PAYLOAD_ENTRY);
                    return;
                }
                Some(Open::Method { .. }) => {
                    match h {
                        ".end method" => {
                            self.line_node(line, METHOD_END);
                            self.close_top(false);
                        }
                        ".method" => {
                            self.close_top(true);
                            continue;
                        }
                        ".annotation" => self.open_annotation(line),
                        ".packed-switch" | ".sparse-switch" | ".array-data" => {
                            let end = match h {
                                ".packed-switch" => ".end packed-switch",
                                ".sparse-switch" => ".end sparse-switch",
                                _ => ".end array-data",
                            };
                            self.b.start_node(PAYLOAD.into());
                            self.stack.push(Open::Payload { end, start: line.content_range() });
                            self.line_node(line, DIRECTIVE_LINE);
                        }
                        ".catch" | ".catchall" => self.line_node(line, CATCH),
                        _ if head.is_some() => self.line_node(line, DIRECTIVE_LINE),
                        _ => match line.toks[f].0 {
                            LABEL => self.line_node(line, LABEL_DEF),
                            IDENT => self.line_node(line, INSN),
                            _ => {
                                self.err(line.content_range(), "unerwartetes Token am Zeilenanfang");
                                self.line_node(line, ERROR);
                            }
                        },
                    }
                    return;
                }
                None => {
                    match h {
                        ".class" | ".super" | ".source" | ".implements" | ".debug" => {
                            self.line_node(line, CLASS_DIRECTIVE)
                        }
                        ".field" => self.line_node(line, FIELD),
                        ".method" => {
                            self.b.start_node(METHOD.into());
                            self.stack.push(Open::Method { header: line.content_range() });
                            self.line_node(line, METHOD_HEADER);
                        }
                        ".annotation" => self.open_annotation(line),
                        ".end method" => {
                            self.err(line.content_range(), "`.end method` ohne `.method`");
                            self.line_node(line, ERROR);
                        }
                        _ if head.is_some() => self.line_node(line, DIRECTIVE_LINE),
                        _ => {
                            self.err(line.content_range(), "Anweisung außerhalb einer Methode");
                            self.line_node(line, ERROR);
                        }
                    }
                    return;
                }
            }
        }
    }

    fn open_annotation(&mut self, line: &Line<'_>) {
        self.b.start_node(ANNOTATION.into());
        self.stack.push(Open::Annotation { start: line.content_range() });
        self.tokens(line.toks);
    }
}

pub fn parse(text: &str) -> Parse {
    let toks = lex(text);
    let mut offs = Vec::with_capacity(toks.len());
    let mut o = 0usize;
    for (_, t) in &toks {
        offs.push(o);
        o += t.len();
    }

    let mut p = Parser { b: GreenNodeBuilder::new(), stack: Vec::new(), errors: Vec::new() };
    p.b.start_node(FILE.into());

    let mut start = 0;
    for i in 0..=toks.len() {
        let is_end = i == toks.len();
        if is_end || toks[i].0 == NEWLINE {
            let end = if is_end { i } else { i + 1 };
            if start < end {
                let line = Line { toks: &toks[start..end], offs: &offs[start..end] };
                p.line(&line);
            }
            start = end;
        }
    }
    while !p.stack.is_empty() {
        p.close_top(true);
    }
    p.b.finish_node();

    for (i, (k, t)) in toks.iter().enumerate() {
        if *k == ERROR_TOKEN {
            let r = TextRange::at(TextSize::from(offs[i] as u32), TextSize::from(t.len() as u32));
            p.errors.push(SyntaxError { range: r, message: format!("unerwartetes Zeichen `{t}`") });
        }
    }
    p.errors.sort_by_key(|e| e.range.start());
    Parse { green: p.b.finish(), errors: p.errors }
}

#[cfg(test)]
mod tests {
    use super::*;

    const SRC: &str = ".class public Lcom/example/Foo;\n.super Ljava/lang/Object;\n\n.method public run(I)V\n    .locals 1\n    if-eqz p1, :a\n    :a\n    return-void\n.end method\n";

    #[test]
    fn roundtrip_and_structure() {
        let p = parse(SRC);
        let root = p.syntax();
        assert_eq!(root.to_string(), SRC);
        assert!(p.errors.is_empty(), "{:?}", p.errors);
        let methods: Vec<_> = root.children().filter(|n| n.kind() == METHOD).collect();
        assert_eq!(methods.len(), 1);
        let kinds: Vec<_> = methods[0].children().map(|n| n.kind()).collect();
        assert_eq!(kinds, vec![METHOD_HEADER, DIRECTIVE_LINE, INSN, LABEL_DEF, INSN, METHOD_END]);
    }

    #[test]
    fn missing_end_method_recovers() {
        let src = ".method a()V\n.locals 0\nreturn-void\n.method b()V\n.locals 0\nreturn-void\n.end method\n";
        let p = parse(src);
        let root = p.syntax();
        assert_eq!(root.children().filter(|n| n.kind() == METHOD).count(), 2);
        assert_eq!(p.errors.len(), 1);
        assert!(p.errors[0].message.contains(".end method"));
    }
}
