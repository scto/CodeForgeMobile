//! Hierarchische DocumentSymbols: ein Top-Level-Symbol je Block, Kinder für `Caused by`,
//! Tombstone-Abschnitte, ANR-Threads, Gradle-Abschnitte und Build-Fehler innerhalb eines Tasks.

use tower_lsp_server::ls_types::{DocumentSymbol, Position, Range, SymbolKind};

use super::line_range;
use crate::blocks::{Block, BlockKind, ChildKind};
use crate::document::Analysis;

fn kind(b: BlockKind) -> SymbolKind {
    match b {
        BlockKind::Crash | BlockKind::Tombstone | BlockKind::Anr => SymbolKind::EVENT,
        BlockKind::AnrTrace => SymbolKind::NAMESPACE,
        BlockKind::TaskFailed | BlockKind::BuildFailure => SymbolKind::MODULE,
        BlockKind::BuildError | BlockKind::BuildWarning => SymbolKind::KEY,
    }
}

#[allow(deprecated)]
fn symbol(name: String, detail: Option<String>, kind: SymbolKind, range: Range) -> DocumentSymbol {
    DocumentSymbol {
        name: if name.is_empty() { "(leer)".into() } else { name },
        detail,
        kind,
        tags: None,
        deprecated: None,
        range,
        selection_range: Range::new(range.start, range.start),
        children: None,
    }
}

fn block_symbol(b: &Block) -> DocumentSymbol {
    let name = match b.kind {
        BlockKind::Crash | BlockKind::Anr | BlockKind::Tombstone if b.message != b.title => {
            format!("{} – {}", b.title, b.message)
        }
        _ => b.title.to_string(),
    };
    let mut s = symbol(name, b.process.as_deref().map(str::to_string), kind(b.kind), line_range(b.start, b.end, b.end_col));
    if !b.children.is_empty() {
        s.children = Some(
            b.children
                .iter()
                .map(|c| {
                    let end = if c.line < b.end { Position::new(c.line + 1, 0) } else { Position::new(b.end, b.end_col) };
                    let k = match c.kind {
                        ChildKind::CausedBy | ChildKind::Suppressed => SymbolKind::OBJECT,
                        ChildKind::Section => SymbolKind::FIELD,
                        ChildKind::Thread => SymbolKind::CLASS,
                    };
                    symbol(c.name.to_string(), None, k, Range::new(Position::new(c.line, 0), end))
                })
                .collect(),
        );
    }
    s
}

pub fn compute(a: &Analysis) -> Vec<DocumentSymbol> {
    let mut out: Vec<DocumentSymbol> = Vec::new();
    let mut task: Option<(usize, u32)> = None; // (Index in out, Ende)
    for b in &a.blocks {
        let s = block_symbol(b);
        if matches!(b.kind, BlockKind::BuildError | BlockKind::BuildWarning) {
            if let Some((ti, end)) = task {
                if b.start <= end {
                    out[ti].children.get_or_insert_with(Vec::new).push(s);
                    continue;
                }
            }
        }
        if b.kind == BlockKind::TaskFailed {
            task = Some((out.len(), b.end));
        }
        out.push(s);
    }
    out
}
