//! Diagnosen je Block, aggregiert (gleiche Exception + oberster App-Frame) und auf 250 gedrosselt.

use std::collections::HashMap;

use tower_lsp_server::ls_types::{
    Diagnostic, DiagnosticRelatedInformation, DiagnosticSeverity, Location, Position, Range, Uri,
};

use super::line_range;
use crate::blocks::{Block, BlockKind};
use crate::document::Analysis;

pub const MAX_DIAGNOSTICS: usize = 250;
const MAX_RELATED: usize = 20;

fn severity(k: BlockKind) -> DiagnosticSeverity {
    match k {
        BlockKind::BuildWarning => DiagnosticSeverity::WARNING,
        BlockKind::AnrTrace => DiagnosticSeverity::INFORMATION,
        _ => DiagnosticSeverity::ERROR,
    }
}

fn message(b: &Block, count: usize) -> String {
    let mut m = String::new();
    if count > 1 {
        m.push_str(&format!("{count}× "));
    }
    match b.kind {
        BlockKind::Crash | BlockKind::Tombstone | BlockKind::Anr => {
            m.push_str(&b.title);
            if b.message != b.title {
                m.push_str(" – ");
                m.push_str(&b.message);
            }
            if let Some(f) = &b.frame_text {
                m.push_str(" in ");
                m.push_str(f);
            }
            if let Some(p) = &b.process {
                m.push_str(&format!(" ({p})"));
            }
        }
        _ => m.push_str(&b.message),
    }
    m
}

/// Berechnet höchstens `max` Diagnosen (inkl. Hinweis auf ausgeblendete Blöcke).
pub fn compute(a: &Analysis, uri: &Uri, max: usize) -> Vec<Diagnostic> {
    let max = max.max(1);
    // Gruppen: erste Fundstelle + weitere Vorkommen
    let mut groups: Vec<(usize, Vec<usize>)> = Vec::new();
    let mut by_key: HashMap<(BlockKind, &str, &str), usize> = HashMap::new();
    for (i, b) in a.blocks.iter().enumerate() {
        match b.kind {
            BlockKind::AnrTrace => continue,
            // TaskFailed nur, wenn kein eigener Fehler darin steht
            BlockKind::TaskFailed
                if a.blocks[i + 1..]
                    .iter()
                    .take_while(|e| e.start <= b.end)
                    .any(|e| e.kind == BlockKind::BuildError) =>
            {
                continue;
            }
            BlockKind::Crash | BlockKind::Tombstone | BlockKind::Anr => {
                let key = b.aggregate_key();
                if let Some(&g) = by_key.get(&key) {
                    groups[g].1.push(i);
                    continue;
                }
                by_key.insert(key, groups.len());
            }
            _ => {}
        }
        groups.push((i, Vec::new()));
    }
    groups.sort_by_key(|(i, _)| (a.blocks[*i].kind.rank(), a.blocks[*i].start));
    let hidden = groups.len().saturating_sub(max);
    let keep = if hidden > 0 { max - 1 } else { groups.len() };
    let hidden = groups.len() - keep;

    let mut out = Vec::with_capacity(keep + 1);
    if hidden > 0 {
        out.push(Diagnostic {
            range: Range::new(Position::new(0, 0), Position::new(0, 0)),
            severity: Some(DiagnosticSeverity::INFORMATION),
            source: Some("log-lsp".into()),
            message: format!("{hidden} weitere Fehlerblöcke ausgeblendet (Limit {max} Diagnosen)"),
            ..Diagnostic::default()
        });
    }
    for (i, others) in groups.into_iter().take(keep) {
        let b = &a.blocks[i];
        let related = (!others.is_empty()).then(|| {
            others
                .iter()
                .take(MAX_RELATED)
                .map(|&o| {
                    let ob = &a.blocks[o];
                    DiagnosticRelatedInformation {
                        location: Location::new(uri.clone(), line_range(ob.start, ob.start, 0)),
                        message: format!("weiteres Vorkommen (Zeile {})", ob.start + 1),
                    }
                })
                .collect()
        });
        out.push(Diagnostic {
            range: line_range(b.start, b.end, b.end_col),
            severity: Some(severity(b.kind)),
            source: Some("log-lsp".into()),
            message: message(b, others.len() + 1),
            related_information: related,
            ..Diagnostic::default()
        });
    }
    out
}
