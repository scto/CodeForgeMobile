//! FoldingRanges: ganze Blöcke, Stacktrace-Läufe (`at …`/`... N more`) inkl. Kopfzeile
//! (Exception/`Caused by`), Tombstone-Abschnitte, native Backtraces, ANR-Threads, `> Task … FAILED`,
//! Gradle-Abschnitte (`* What went wrong:` …) und Ringbuffer-Abschnitte (`--------- beginning of …`).

use tower_lsp_server::ls_types::{FoldingRange, FoldingRangeKind};

use crate::blocks::{BlockKind, ChildKind};
use crate::classify::LineKind;
use crate::document::Analysis;

fn fold(start: u32, end: u32, text: impl Into<String>) -> FoldingRange {
    FoldingRange {
        start_line: start,
        start_character: None,
        end_line: end,
        end_character: None,
        kind: Some(FoldingRangeKind::Region),
        collapsed_text: Some(text.into()),
    }
}

/// Letzte nicht-leere Zeile in `start..=end`.
fn trim_blank(a: &Analysis, start: u32, mut end: u32) -> u32 {
    while end > start && a.kind(end as usize) == LineKind::Blank {
        end -= 1;
    }
    end
}

pub fn compute(a: &Analysis) -> Vec<FoldingRange> {
    let n = a.index.line_count();
    let mut out = Vec::new();

    // 1. Blöcke
    for b in &a.blocks {
        if b.end > b.start {
            let label = match b.kind {
                BlockKind::Crash | BlockKind::Tombstone | BlockKind::Anr if b.message != b.title => {
                    format!("{} – {}", b.title, b.message)
                }
                _ => b.title.to_string(),
            };
            out.push(fold(b.start, b.end, label));
        }
        // Abschnitte innerhalb eines Blocks: bis vor den nächsten Abschnitt bzw. Blockende
        let sections: Vec<_> =
            b.children.iter().filter(|c| matches!(c.kind, ChildKind::Section | ChildKind::Thread)).collect();
        for (k, c) in sections.iter().enumerate() {
            let next = sections.get(k + 1).map_or(b.end, |s| s.line.saturating_sub(1));
            let mut end = trim_blank(a, c.line, next);
            // Abschlusszeile des Blocks (`----- end -----`, `BUILD FAILED`) gehört nicht zum Abschnitt
            if end > c.line
                && matches!(a.kind(end as usize), LineKind::TombstoneEnd | LineKind::AnrTraceEnd | LineKind::BuildFailed)
            {
                end = trim_blank(a, c.line, end - 1);
            }
            if end > c.line {
                out.push(fold(c.line, end, c.name.to_string()));
            }
        }
    }

    // 2. Läufe: Java-Frames und native Frames
    let mut i = 0usize;
    while i < n {
        let k = a.kind(i);
        let java = matches!(k, LineKind::Frame | LineKind::More);
        if java || k == LineKind::NativeFrame {
            let first = i;
            while i + 1 < n && {
                let nk = a.kind(i + 1);
                if java { matches!(nk, LineKind::Frame | LineKind::More) } else { nk == LineKind::NativeFrame }
            } {
                i += 1;
            }
            let last = i;
            let frames = last - first + 1;
            let header = (first > 0
                && matches!(
                    a.kind(first - 1),
                    LineKind::Log
                        | LineKind::Plain
                        | LineKind::CausedBy
                        | LineKind::Suppressed
                        | LineKind::ExceptionInThread
                        | LineKind::TombstoneSection
                ))
            .then(|| first - 1);
            let start = header.unwrap_or(first);
            if last > start {
                let what = if java { "Frames" } else { "native Frames" };
                out.push(fold(start as u32, last as u32, format!("{frames} {what}")));
            }
        }
        i += 1;
    }

    // 3. Ringbuffer-Abschnitte
    let markers: Vec<u32> = (0..n).filter(|&i| a.kind(i) == LineKind::BufferMarker).map(|i| i as u32).collect();
    for (k, &m) in markers.iter().enumerate() {
        let next = markers.get(k + 1).map_or(n.saturating_sub(1) as u32, |x| x.saturating_sub(1));
        let end = trim_blank(a, m, next);
        if end > m {
            out.push(fold(m, end, "Log-Puffer"));
        }
    }

    // Gleiche Startzeile: die äußere (längste) Range behalten – Clients falten je Zeile nur eine.
    out.sort_by_key(|f| (f.start_line, std::cmp::Reverse(f.end_line)));
    out.dedup_by_key(|f| f.start_line);
    out
}
