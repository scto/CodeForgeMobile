//! Zeilen-Index: Byte-Offsets der Zeilenanfänge (`memchr`) und 1 Byte Klassifizierung je Zeile.
//! Kein AST, keine `String`-Kopie je Zeile.

use aho_corasick::AhoCorasick;

use crate::classify::{LineKind, classify_with};

#[derive(Debug, Default, Clone)]
pub struct LineIndex {
    /// Byte-Offset jedes Zeilenanfangs. Logs > 4 GiB werden nicht unterstützt (u32).
    pub starts: Vec<u32>,
    /// Klasse je Zeile.
    pub kinds: Vec<LineKind>,
    /// Gesamtlänge in Bytes.
    pub len: u32,
}

impl LineIndex {
    pub fn build(text: &[u8], ac: &AhoCorasick) -> Self {
        let len = u32::try_from(text.len()).unwrap_or(u32::MAX);
        let mut starts = Vec::with_capacity(text.len() / 80 + 1);
        starts.push(0u32);
        starts.extend(memchr::memchr_iter(b'\n', text).map(|i| (i + 1) as u32));
        let mut kinds = Vec::with_capacity(starts.len());
        for i in 0..starts.len() {
            let (s, e) = line_bounds(&starts, len, i);
            kinds.push(classify_with(&text[s..e], ac).0);
        }
        Self { starts, kinds, len }
    }

    pub fn line_count(&self) -> usize {
        self.starts.len()
    }

    /// Byte-Bereich der Zeile `i` ohne `\n` und ohne abschließendes `\r`.
    pub fn line_range(&self, text: &[u8], i: usize) -> (usize, usize) {
        let (s, mut e) = line_bounds(&self.starts, self.len, i);
        if e > s && text.get(e - 1) == Some(&b'\r') {
            e -= 1;
        }
        (s, e)
    }

    /// Byte-Bereich der Zeile `i` ohne Text (für Zugriff über ropey); `\r` bleibt enthalten.
    pub fn raw_bounds(&self, i: usize) -> (usize, usize) {
        line_bounds(&self.starts, self.len, i)
    }

    pub fn kind(&self, i: usize) -> LineKind {
        self.kinds.get(i).copied().unwrap_or(LineKind::Plain)
    }

    /// Speicherbedarf des Index in Bytes (für Tests/Logging).
    pub fn heap_bytes(&self) -> usize {
        std::mem::size_of_val(&*self.starts) + self.kinds.len()
    }
}

#[inline]
fn line_bounds(starts: &[u32], len: u32, i: usize) -> (usize, usize) {
    let s = starts[i] as usize;
    let e = match starts.get(i + 1) {
        Some(n) => *n as usize - 1, // ohne '\n'
        None => len as usize,
    };
    (s, e.max(s))
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::classify::ANCHOR_AC;

    #[test]
    fn index_lines() {
        let text = b"a\r\n\tat x.Y.z(Y.kt:1)\n\nlast";
        let idx = LineIndex::build(text, &ANCHOR_AC);
        assert_eq!(idx.line_count(), 4);
        assert_eq!(idx.line_range(text, 0), (0, 1));
        assert_eq!(idx.kind(1), LineKind::Frame);
        assert_eq!(idx.kind(2), LineKind::Blank);
        assert_eq!(&text[idx.line_range(text, 3).0..idx.line_range(text, 3).1], b"last");
    }
}
