//! Hervorhebung in Logcat-Zeilen: gleicher Tag oder gleiche PID wie unter dem Cursor.
//! Bei großen Logs wird nach [`MAX_HITS`] Treffern abgebrochen.

use tower_lsp_server::ls_types::{DocumentHighlight, DocumentHighlightKind, Position, Range};

use crate::classify::parse_prefix;
use crate::document::{Document, byte_to_utf16, utf16_to_byte};

pub const MAX_HITS: usize = 5000;

#[derive(Debug, Clone, PartialEq, Eq)]
enum Key {
    Tag(String),
    Pid(String),
}

/// Byte-Bereich der PID im Präfix (erstes eigenständiges Vorkommen vor dem Tag).
fn pid_range(line: &str, pid: u32, before: usize) -> Option<(usize, usize)> {
    let pid = pid.to_string();
    let hay = &line[..before.min(line.len())];
    let mut from = 0;
    while let Some(i) = hay[from..].find(&pid) {
        let s = from + i;
        let e = s + pid.len();
        let left_ok = s == 0 || !hay.as_bytes()[s - 1].is_ascii_digit();
        let right_ok = e >= hay.len() || !hay.as_bytes()[e].is_ascii_digit();
        if left_ok && right_ok {
            return Some((s, e));
        }
        from = e;
    }
    None
}

fn key_at(line: &str, byte: usize) -> Option<(Key, (usize, usize))> {
    let p = parse_prefix(line.as_bytes());
    if !p.has_logcat() {
        return None;
    }
    let (ts, te) = p.tag;
    if te > ts && byte >= ts && byte <= te {
        return Some((Key::Tag(line[ts..te].to_string()), (ts, te)));
    }
    if p.pid != 0
        && let Some((s, e)) = pid_range(line, p.pid, ts.max(p.msg.min(line.len())))
        && byte >= s
        && byte <= e
    {
        return Some((Key::Pid(line[s..e].to_string()), (s, e)));
    }
    None
}

fn matches(line: &str, key: &Key) -> Option<(usize, usize)> {
    let p = parse_prefix(line.as_bytes());
    if !p.has_logcat() {
        return None;
    }
    match key {
        Key::Tag(t) => {
            let (s, e) = p.tag;
            (e > s && &line[s..e] == t).then_some((s, e))
        }
        Key::Pid(pid) => {
            (p.pid.to_string() == *pid).then(|| pid_range(line, p.pid, p.tag.0.max(p.msg.min(line.len()))))?
        }
    }
}

pub fn highlights(doc: &Document, pos: Position) -> Vec<DocumentHighlight> {
    let Some(line) = doc.line_text(pos.line as usize) else { return Vec::new() };
    let byte = utf16_to_byte(&line, pos.character);
    let Some((key, _)) = key_at(&line, byte) else { return Vec::new() };
    let mut out = Vec::new();
    for i in 0..doc.analysis.index.line_count() {
        let Some(text) = doc.line_text(i) else { break };
        if let Some((s, e)) = matches(&text, &key) {
            out.push(DocumentHighlight {
                range: Range::new(
                    Position::new(i as u32, byte_to_utf16(&text, s)),
                    Position::new(i as u32, byte_to_utf16(&text, e)),
                ),
                kind: Some(DocumentHighlightKind::TEXT),
            });
            if out.len() >= MAX_HITS {
                break;
            }
        }
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    const LOG: &str = "12-13 02:27:58.084 29432 29432 D WindowOnBackDispatcher: a\n\
12-13 02:27:58.085 29432 29499 I Surface: b\n\
12-13 02:27:58.086 7360 7360 W login: c\n\
12-13 02:27:58.087 29432 29432 D WindowOnBackDispatcher: d\n";

    #[test]
    fn same_tag_and_same_pid() {
        let doc = Document::new(LOG, 1);
        let tag_col = LOG.lines().next().unwrap().find("Window").unwrap() as u32 + 2;
        let h = highlights(&doc, Position::new(0, tag_col));
        assert_eq!(h.iter().map(|x| x.range.start.line).collect::<Vec<_>>(), [0, 3]);
        let pid_col = LOG.lines().next().unwrap().find("29432").unwrap() as u32 + 1;
        let h = highlights(&doc, Position::new(0, pid_col));
        assert_eq!(h.iter().map(|x| x.range.start.line).collect::<Vec<_>>(), [0, 1, 3]);
        assert!(highlights(&doc, Position::new(0, 60)).is_empty(), "Nachricht → nichts");
    }
}
