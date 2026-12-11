//! Zeichen-Automat nach `java.util.Properties.load`: natürliche Zeilen, logische Zeilen (Fortsetzungen),
//! Aufteilung in Key / Trenner / Wert. Kein naives Aufteilen am Gleichheitszeichen – Trenner sind `=`, `:` oder Leerraum, jeweils nur
//! unmaskiert, und ein Backslash am Zeilenende setzt nur bei ungerader Anzahl fort.

use std::ops::Range;

/// Leerraum im Sinne von `java.util.Properties`: Space, Tab, Formfeed.
pub fn is_ws(c: char) -> bool {
    matches!(c, ' ' | '\t' | '\x0c')
}

/// Eine natürliche (physische) Zeile.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct NaturalLine {
    pub start: usize,
    /// Ende des Inhalts, vor dem Zeilenumbruch.
    pub content_end: usize,
    /// Ende inklusive `\n`, `\r\n` oder `\r`.
    pub end: usize,
}

pub fn natural_lines(src: &str) -> Vec<NaturalLine> {
    let bytes = src.as_bytes();
    let mut lines = Vec::new();
    let mut start = 0;
    let mut i = 0;
    while i < bytes.len() {
        match bytes[i] {
            b'\n' => {
                lines.push(NaturalLine { start, content_end: i, end: i + 1 });
                i += 1;
                start = i;
            }
            b'\r' => {
                let end = if bytes.get(i + 1) == Some(&b'\n') { i + 2 } else { i + 1 };
                lines.push(NaturalLine { start, content_end: i, end });
                i = end;
                start = i;
            }
            _ => i += 1,
        }
    }
    if start < bytes.len() {
        lines.push(NaturalLine { start, content_end: bytes.len(), end: bytes.len() });
    }
    lines
}

/// Wie eine Fortsetzung endet, wenn sie keine Folgezeile mit Inhalt findet.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Dangling {
    /// Backslash in der letzten Zeile der Datei.
    EndOfFile,
    /// Folgezeile ist leer bzw. nur Leerraum – die logische Zeile endet dort.
    BlankLine,
}

/// Eine logische Zeile, die einen Eintrag bildet.
#[derive(Debug, Clone)]
pub struct RawEntry {
    /// Beginn der ersten natürlichen Zeile (inkl. führendem Leerraum).
    pub line_start: usize,
    /// Erstes Nicht-Leerraum-Zeichen.
    pub start: usize,
    /// Ende des Inhalts vor dem abschließenden Zeilenumbruch.
    pub content_end: usize,
    /// Ende inkl. Zeilenumbruch.
    pub end: usize,
    /// Verbundene Zeichen der logischen Zeile mit Byte-Offset in der Quelle (Fortsetzungs-Backslash entfernt).
    pub chars: Vec<(usize, char)>,
    /// Quellbereiche der Fortsetzungen: Backslash + Zeilenumbruch + führender Leerraum der Folgezeile.
    pub continuations: Vec<Range<usize>>,
    pub dangling: Option<(Dangling, usize)>,
    /// Fortsetzung in eine Zeile, die wie ein Kommentar aussieht (Offset des `#`/`!`).
    pub continued_comments: Vec<usize>,
    /// Java-Aufteilung auf `chars`.
    pub key_len: usize,
    pub value_start: usize,
    pub has_separator: bool,
}

impl RawEntry {
    /// Quell-Offset des `i`-ten verbundenen Zeichens bzw. `content_end`.
    pub fn src_offset(&self, i: usize) -> usize {
        self.chars.get(i).map_or(self.content_end, |&(o, _)| o)
    }

    /// Quell-Ende des Zeichenbereichs `[from, to)` der verbundenen Zeile.
    pub fn src_end(&self, from: usize, to: usize) -> usize {
        if to == 0 || to <= from {
            return self.src_offset(from);
        }
        let (o, c) = self.chars[to - 1];
        o + c.len_utf8()
    }

    pub fn key_range(&self) -> Range<usize> {
        self.start..self.src_offset(self.key_len)
    }

    pub fn separator_range(&self) -> Range<usize> {
        self.src_offset(self.key_len)..self.src_offset(self.value_start)
    }

    pub fn value_range(&self) -> Range<usize> {
        self.src_offset(self.value_start)..self.content_end
    }

    pub fn key_chars(&self) -> &[(usize, char)] {
        &self.chars[..self.key_len]
    }

    pub fn value_chars(&self) -> &[(usize, char)] {
        &self.chars[self.value_start..]
    }

    /// Unbearbeiteter (nicht dekodierter) Wert der logischen Zeile.
    pub fn raw_value(&self) -> String {
        self.value_chars().iter().map(|&(_, c)| c).collect()
    }

    pub fn raw_key(&self) -> String {
        self.key_chars().iter().map(|&(_, c)| c).collect()
    }

    pub fn value_has_continuation(&self) -> bool {
        let v = self.value_range();
        self.continuations.iter().any(|c| c.start >= v.start && c.start < v.end)
    }
}

#[derive(Debug, Clone)]
pub enum Item {
    /// Leerzeile: `line_start..end`.
    Blank { range: Range<usize>, content_end: usize },
    /// Kommentarzeile; `text_start` zeigt auf `#`/`!`.
    Comment { range: Range<usize>, text_start: usize, content_end: usize },
    Entry(RawEntry),
}

fn leading_ws(s: &str) -> usize {
    s.char_indices().find(|&(_, c)| !is_ws(c)).map_or(s.len(), |(i, _)| i)
}

fn trailing_backslashes(s: &str) -> usize {
    s.bytes().rev().take_while(|&b| b == b'\\').count()
}

pub fn lex(src: &str) -> Vec<Item> {
    let lines = natural_lines(src);
    let mut items = Vec::new();
    let mut i = 0;
    while i < lines.len() {
        let l = lines[i];
        let text = &src[l.start..l.content_end];
        let ws = leading_ws(text);
        if ws == text.len() {
            items.push(Item::Blank { range: l.start..l.end, content_end: l.content_end });
            i += 1;
            continue;
        }
        if matches!(text.as_bytes()[ws], b'#' | b'!') {
            items.push(Item::Comment {
                range: l.start..l.end,
                text_start: l.start + ws,
                content_end: l.content_end,
            });
            i += 1;
            continue;
        }

        let start = l.start + ws;
        let mut chars = Vec::new();
        let mut continuations = Vec::new();
        let mut continued_comments = Vec::new();
        let mut dangling = None;
        let mut seg_start = start;
        let mut cur = i;
        let (content_end, end) = loop {
            let line = lines[cur];
            let seg = &src[seg_start..line.content_end];
            let cont = trailing_backslashes(seg) % 2 == 1;
            let take = if cont { seg.len() - 1 } else { seg.len() };
            chars.extend(seg[..take].char_indices().map(|(o, c)| (seg_start + o, c)));
            if !cont {
                break (line.content_end, line.end);
            }
            let backslash = line.content_end - 1;
            let Some(next) = lines.get(cur + 1).copied() else {
                continuations.push(backslash..line.content_end);
                dangling = Some((Dangling::EndOfFile, backslash));
                break (line.content_end, line.end);
            };
            let next_text = &src[next.start..next.content_end];
            let nws = leading_ws(next_text);
            if nws == next_text.len() {
                // Leere Folgezeile beendet die logische Zeile (Java verwirft sie mit).
                continuations.push(backslash..next.content_end);
                dangling = Some((Dangling::BlankLine, backslash));
                cur += 1;
                break (next.content_end, next.end);
            }
            if matches!(next_text.as_bytes()[nws], b'#' | b'!') {
                continued_comments.push(next.start + nws);
            }
            continuations.push(backslash..next.start + nws);
            seg_start = next.start + nws;
            cur += 1;
        };

        let (key_len, value_start, has_separator) = split_key_value(&chars);
        items.push(Item::Entry(RawEntry {
            line_start: l.start,
            start,
            content_end,
            end,
            chars,
            continuations,
            dangling,
            continued_comments,
            key_len,
            value_start,
            has_separator,
        }));
        i = cur + 1;
    }
    items
}

/// Exakt der Algorithmus aus `Properties.load0`: Key endet am ersten unmaskierten `=`, `:` oder Leerraum;
/// danach Leerraum, höchstens ein `=`/`:`, wieder Leerraum.
pub fn split_key_value(chars: &[(usize, char)]) -> (usize, usize, bool) {
    let limit = chars.len();
    let mut key_len = 0;
    let mut value_start = limit;
    let mut has_sep = false;
    let mut preceding_backslash = false;
    while key_len < limit {
        let c = chars[key_len].1;
        if (c == '=' || c == ':') && !preceding_backslash {
            value_start = key_len + 1;
            has_sep = true;
            break;
        } else if is_ws(c) && !preceding_backslash {
            value_start = key_len + 1;
            break;
        }
        preceding_backslash = c == '\\' && !preceding_backslash;
        key_len += 1;
    }
    while value_start < limit {
        let c = chars[value_start].1;
        if !is_ws(c) {
            if !has_sep && (c == '=' || c == ':') {
                has_sep = true;
            } else {
                break;
            }
        }
        value_start += 1;
    }
    (key_len, value_start, has_sep)
}
