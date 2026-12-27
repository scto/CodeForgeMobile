//! Signale und Codes aus NDK-Tombstones (Hover-Texte), nach `references/android-log-formats.md` §6.

#[derive(Debug)]
pub struct SignalInfo {
    pub name: &'static str,
    pub number: i32,
    pub title: &'static str,
    pub text: &'static str,
    pub codes: &'static [CodeInfo],
}

#[derive(Debug)]
pub struct CodeInfo {
    pub name: &'static str,
    pub number: i32,
    pub text: &'static str,
}

pub static SIGNALS: &[SignalInfo] = &[
    SignalInfo {
        name: "SIGSEGV",
        number: 11,
        title: "Ungültiger Speicherzugriff (Segmentation Fault)",
        text: "Der Prozess hat auf Speicher zugegriffen, der nicht gemappt ist oder nicht zugreifbar ist – \
               typisch für Null-/Dangling-Pointer, Use-after-free, Pufferüberläufe oder Stack-Overflow.",
        codes: &[
            CodeInfo { name: "SEGV_MAPERR", number: 1, text: "Adresse nicht gemappt – meist Null-/Dangling-Pointer, Use-after-free oder Stack-Overflow." },
            CodeInfo { name: "SEGV_ACCERR", number: 2, text: "Zugriffsrechte verletzt – z. B. Schreiben in Read-only-Speicher oder Ausführen von Daten." },
            CodeInfo { name: "SEGV_MTEAERR", number: 8, text: "MTE-Tag-Fehler (asynchron) – Speicher-Tag passt nicht; Ort ungenau, oft Use-after-free/Überlauf." },
            CodeInfo { name: "SEGV_MTESERR", number: 9, text: "MTE-Tag-Fehler (synchron) – fehlerhafter Zugriff genau an dieser Stelle (Use-after-free/Überlauf)." },
        ],
    },
    SignalInfo {
        name: "SIGABRT",
        number: 6,
        title: "Prozess hat sich selbst abgebrochen",
        text: "Ausgelöst durch `abort()`, `__fortify_fail`, fehlgeschlagene `CHECK`s, unbehandelte C++-Exceptions oder \
               ART-`JNI DETECTED ERROR`. Die Zeile `Abort message:` nennt meist die eigentliche Ursache.",
        codes: &[
            CodeInfo { name: "SI_TKILL", number: -6, text: "Signal per `tgkill` an sich selbst gesendet (typisch für `abort()`)." },
            CodeInfo { name: "SI_QUEUE", number: -1, text: "Signal per `sigqueue` gesendet." },
        ],
    },
    SignalInfo {
        name: "SIGBUS",
        number: 7,
        title: "Bus-Fehler",
        text: "Speicherzugriff, den die Hardware nicht ausführen kann.",
        codes: &[
            CodeInfo { name: "BUS_ADRALN", number: 1, text: "Falsch ausgerichteter Zugriff (Alignment)." },
            CodeInfo { name: "BUS_ADRERR", number: 2, text: "Nicht existierende physische Adresse – oft eine gekürzte, per mmap eingeblendete Datei." },
            CodeInfo { name: "BUS_OBJERR", number: 3, text: "Objektspezifischer Hardware-Fehler." },
        ],
    },
    SignalInfo {
        name: "SIGILL",
        number: 4,
        title: "Ungültige Instruktion",
        text: "Falsche ABI/CPU-Features, `__builtin_trap()` oder korrupter Code-Speicher.",
        codes: &[
            CodeInfo { name: "ILL_ILLOPC", number: 1, text: "Ungültiger Opcode." },
            CodeInfo { name: "ILL_ILLOPN", number: 2, text: "Ungültiger Operand." },
        ],
    },
    SignalInfo {
        name: "SIGFPE",
        number: 8,
        title: "Arithmetikfehler",
        text: "Fehler bei einer arithmetischen Operation.",
        codes: &[
            CodeInfo { name: "FPE_INTDIV", number: 1, text: "Ganzzahl-Division durch 0." },
            CodeInfo { name: "FPE_FLTDIV", number: 3, text: "Gleitkomma-Division durch 0." },
        ],
    },
    SignalInfo {
        name: "SIGTRAP",
        number: 5,
        title: "Breakpoint/Trap",
        text: "Breakpoint oder `__builtin_trap()` – auf arm64 oft ein absichtlicher Abbruch.",
        codes: &[
            CodeInfo { name: "TRAP_BRKPT", number: 1, text: "Breakpoint erreicht." },
            CodeInfo { name: "TRAP_TRACE", number: 2, text: "Trace-Trap." },
        ],
    },
    SignalInfo {
        name: "SIGSYS",
        number: 31,
        title: "Verbotener Systemaufruf",
        text: "Der seccomp-Filter hat einen Systemaufruf blockiert.",
        codes: &[CodeInfo { name: "SYS_SECCOMP", number: 1, text: "Vom seccomp-Filter abgelehnt." }],
    },
    SignalInfo {
        name: "SIGKILL",
        number: 9,
        title: "Vom System beendet",
        text: "Low-Memory-Killer, `am force-stop` oder ANR – es entsteht kein Tombstone.",
        codes: &[],
    },
];

pub fn signal(name: &str) -> Option<&'static SignalInfo> {
    SIGNALS.iter().find(|s| s.name == name)
}

/// Code nach Name, mit zugehörigem Signal.
pub fn code(name: &str) -> Option<(&'static SignalInfo, &'static CodeInfo)> {
    SIGNALS.iter().find_map(|s| s.codes.iter().find(|c| c.name == name).map(|c| (s, c)))
}

/// Felder einer Signalzeile `signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0`.
#[derive(Debug, Default, PartialEq, Eq)]
pub struct SignalLine<'a> {
    pub signal: Option<&'a str>,
    pub code: Option<&'a str>,
    pub fault_addr: Option<&'a str>,
}

fn paren_after<'a>(s: &'a str, key: &str) -> Option<&'a str> {
    let i = s.find(key)? + key.len();
    let rest = &s[i..];
    let o = rest.find('(')?;
    // Zwischen Schlüssel und Klammer nur Zahl/Leerzeichen
    if !rest[..o].trim().chars().all(|c| c.is_ascii_digit() || c == '-') {
        return None;
    }
    let c = rest[o..].find(')')?;
    Some(&rest[o + 1..o + c])
}

pub fn parse_signal_line(line: &str) -> SignalLine<'_> {
    let fault_addr = line.find("fault addr ").map(|i| {
        let r = &line[i + "fault addr ".len()..];
        let e = r.find([' ', ',']).unwrap_or(r.len());
        &r[..e]
    });
    SignalLine { signal: paren_after(line, "signal "), code: paren_after(line, "code "), fault_addr }
}

/// Einordnung der Fault-Adresse.
pub fn classify_fault_addr(addr: &str) -> Option<&'static str> {
    if addr.starts_with("--------") {
        return Some("keine Speicheradresse – das Signal wurde gesendet, nicht durch einen Zugriff ausgelöst");
    }
    let hex = addr.strip_prefix("0x").unwrap_or(addr);
    let v = u64::from_str_radix(hex, 16).ok()?;
    Some(if v < 0x1000 {
        "Adresse in der ersten Speicherseite → Null-Pointer-Dereferenz (ggf. mit Feld-Offset)"
    } else if v >= 0xffff_0000_0000_0000 || (0x0100_0000_0000_0000..0xff00_0000_0000_0000).contains(&v) {
        "Adresse mit hohem Tag-/Top-Byte – evtl. Pointer-Tagging (MTE/HWASan) oder korrupter Pointer"
    } else {
        "gewöhnliche Adresse – Dangling-Pointer, Use-after-free oder Überlauf prüfen"
    })
}

const NEXT_STEP: &str = "**Nächster Schritt:** Backtrace symbolisieren, z. B. \
`adb logcat -d | ndk-stack -sym app/build/intermediates/merged_native_libs/<variant>/out/lib/arm64-v8a` \
oder `llvm-symbolizer --obj=libnative.so 0x4e8c0`.";

/// Markdown-Erklärung für Signal + optional Code + Fault-Adresse.
pub fn explain(sig: Option<&str>, code_name: Option<&str>, fault: Option<&str>) -> Option<String> {
    let s = sig.and_then(signal).or_else(|| code_name.and_then(code).map(|(s, _)| s))?;
    let mut out = format!("### {} ({}) – {}\n\n{}\n", s.name, s.number, s.title, s.text);
    if let Some(cn) = code_name {
        if let Some(c) = s.codes.iter().find(|c| c.name == cn) {
            out.push_str(&format!("\n**Code `{}` ({}):** {}\n", c.name, c.number, c.text));
        }
    }
    if let Some(f) = fault {
        if let Some(what) = classify_fault_addr(f) {
            out.push_str(&format!("\n**fault addr `{f}`:** {what}\n"));
        }
    }
    if s.name != "SIGKILL" {
        out.push('\n');
        out.push_str(NEXT_STEP);
    }
    Some(out)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parse_and_explain() {
        let l = "signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0000000000000000";
        let p = parse_signal_line(l);
        assert_eq!(p.signal, Some("SIGSEGV"));
        assert_eq!(p.code, Some("SEGV_MAPERR"));
        assert_eq!(p.fault_addr, Some("0x0000000000000000"));
        let t = explain(p.signal, p.code, p.fault_addr).unwrap();
        assert!(t.contains("SIGSEGV") && t.contains("SEGV_MAPERR") && t.contains("Null-Pointer"));
        assert_eq!(code("SEGV_ACCERR").unwrap().0.name, "SIGSEGV");
        let p = parse_signal_line("signal 6 (SIGABRT), code -6 (SI_TKILL), fault addr --------");
        assert_eq!((p.signal, p.code), (Some("SIGABRT"), Some("SI_TKILL")));
    }
}
