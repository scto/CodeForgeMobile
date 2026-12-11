//! Hover für NDK-Signale und -Codes (`SIGSEGV`, `SEGV_MAPERR`, …), Signalzeilen inkl. `fault addr`,
//! `Abort message:` und native Frames. Detailzerlegung nur der angefragten Zeile.

use tower_lsp_server::ls_types::{Hover, HoverContents, MarkupContent, MarkupKind, Position, Range};

use crate::classify::LineKind;
use crate::document::{Document, byte_to_utf16, utf16_to_byte};
use crate::signals::{self, explain, parse_signal_line};

fn markdown(value: String, line: u32, span: Option<(u32, u32)>) -> Hover {
    Hover {
        contents: HoverContents::Markup(MarkupContent { kind: MarkupKind::Markdown, value }),
        range: span.map(|(s, e)| Range::new(Position::new(line, s), Position::new(line, e))),
    }
}

/// Wort aus `[A-Z0-9_]` unter dem Byte-Offset.
fn word_at(line: &str, byte: usize) -> Option<(usize, usize)> {
    let b = line.as_bytes();
    let is_w = |c: u8| c.is_ascii_uppercase() || c.is_ascii_digit() || c == b'_';
    let mut s = byte.min(b.len());
    if s == b.len() || !is_w(b[s]) {
        if s > 0 && is_w(b[s - 1]) {
            s -= 1;
        } else {
            return None;
        }
    }
    let mut e = s;
    while s > 0 && is_w(b[s - 1]) {
        s -= 1;
    }
    while e < b.len() && is_w(b[e]) {
        e += 1;
    }
    Some((s, e))
}

pub fn compute(doc: &Document, pos: Position) -> Option<Hover> {
    let line_no = pos.line as usize;
    let text = doc.line_text(line_no)?;
    let kind = doc.analysis.kind(line_no);
    let byte = utf16_to_byte(&text, pos.character);
    let sl = parse_signal_line(&text);

    // 1. Signal-/Code-Name unter dem Cursor (auch außerhalb von Tombstones, z. B. `F libc: Fatal signal …`)
    if let Some((s, e)) = word_at(&text, byte) {
        let w = &text[s..e];
        let span = Some((byte_to_utf16(&text, s), byte_to_utf16(&text, e)));
        if signals::signal(w).is_some() {
            let code = sl.code.filter(|_| sl.signal == Some(w));
            return explain(Some(w), code, sl.fault_addr.filter(|_| code.is_some())).map(|v| markdown(v, pos.line, span));
        }
        if let Some((sig, _)) = signals::code(w) {
            let fault = sl.fault_addr.filter(|_| sl.code == Some(w));
            return explain(Some(sig.name), Some(w), fault).map(|v| markdown(v, pos.line, span));
        }
    }

    // 2. Ganze Zeile
    match kind {
        LineKind::Signal => explain(sl.signal, sl.code, sl.fault_addr).map(|v| markdown(v, pos.line, None)),
        LineKind::AbortMessage => {
            let mut v = explain(Some("SIGABRT"), None, None)?;
            v.insert_str(0, "**Abort message** – die vom Prozess selbst gemeldete Abbruchursache.\n\n");
            Some(markdown(v, pos.line, None))
        }
        LineKind::NativeFrame => {
            let app = text.contains("/data/app/");
            let v = format!(
                "### Nativer Frame\n\n{}\n\nAdresse relativ zur Bibliothek (`pc`). Für Datei und Zeile mit \
                 `ndk-stack -sym <obj/local/arm64-v8a>` oder `llvm-symbolizer --obj=<lib.so> <pc>` symbolisieren \
                 (unstripped `.so` aus `build/intermediates/merged_native_libs`).",
                if app { "**App-eigene Bibliothek** (`/data/app/…`)." } else { "System-/Framework-Bibliothek." }
            );
            Some(markdown(v, pos.line, None))
        }
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn hover_signal_and_code() {
        let d = Document::new(
            "12-10 22:33:02.000  5555  5560 F DEBUG   : signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0000000000000000\n",
            1,
        );
        let line = d.line_text(0).unwrap();
        let col = line.find("SEGV_MAPERR").unwrap() as u32 + 2;
        let h = compute(&d, Position::new(0, col)).unwrap();
        let HoverContents::Markup(m) = h.contents else { panic!() };
        assert!(m.value.contains("SIGSEGV") && m.value.contains("SEGV_MAPERR") && m.value.contains("nicht gemappt"));
        assert!(m.value.contains("Null-Pointer"));
        assert!(h.range.is_some());

        let col = line.find("SIGSEGV").unwrap() as u32;
        let HoverContents::Markup(m) = compute(&d, Position::new(0, col)).unwrap().contents else { panic!() };
        assert!(m.value.contains("Ungültiger Speicherzugriff"));
        // Zeile, Cursor auf "signal"
        let HoverContents::Markup(m) = compute(&d, Position::new(0, 45)).unwrap().contents else { panic!() };
        assert!(m.value.contains("SEGV_MAPERR"));
    }
}
