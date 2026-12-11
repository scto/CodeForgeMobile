//! Zeilenformat erkennen (threadtime/year/uid/Studio, time, brief, tag, roh) und jede Zeile in ein
//! [`LineKind`] einordnen. Je Zeile O(Länge), ohne Allokation und ohne Regex: Präfix-Checks, `memchr`
//! und ein gemeinsamer Aho-Corasick-Automat für alle Anker.

use std::sync::LazyLock;

use aho_corasick::{AhoCorasick, AhoCorasickBuilder, MatchKind};
use memchr::memmem;

/// Klasse einer Zeile, 1 Byte je Zeile im Index.
#[repr(u8)]
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum LineKind {
    /// Rohtext ohne Logcat-Präfix und ohne Anker.
    Plain = 0,
    /// Leerzeile.
    Blank,
    /// Gewöhnliche Logcat-Zeile ohne Anker.
    Log,
    /// `--------- beginning of main|crash|…`
    BufferMarker,
    /// `FATAL EXCEPTION: main`
    FatalException,
    /// `Exception in thread "main" …` (Stacktrace ohne Logcat)
    ExceptionInThread,
    /// `Process: com.example.app, PID: 4321`
    Process,
    /// `Caused by: …`
    CausedBy,
    /// `Suppressed: …`
    Suppressed,
    /// `at a.b.C.m(File.kt:42)`
    Frame,
    /// `... 12 more`
    More,
    /// `*** *** *** …`
    TombstoneStart,
    /// `pid: N, tid: N, name: X  >>> proc <<<`
    TombstonePid,
    /// `signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), …` bzw. `Fatal signal 11 (SIGSEGV) …`
    Signal,
    /// `Abort message: '…'`
    AbortMessage,
    /// `backtrace:`, `stack:`, `memory map (…)`, `memory near x0:`, `code around pc:`, `open files:`, `--- --- ---`
    TombstoneSection,
    /// `#00 pc 000000000004e8c0  /…/libnative.so (sym+24)`
    NativeFrame,
    /// `----- end -----` (Tombstone)
    TombstoneEnd,
    /// `ANR in com.example.app`
    AnrIn,
    /// `----- pid 4321 at … -----` (ANR-Trace-Datei)
    AnrTraceStart,
    /// `----- end 4321 -----`
    AnrTraceEnd,
    /// `"main" prio=5 tid=1 Blocked`
    AnrThread,
    /// `> Task :app:foo` (ohne FAILED)
    TaskHeader,
    /// `> Task :app:foo FAILED`
    TaskFailed,
    /// `FAILURE: Build failed with an exception.`
    BuildFailure,
    /// `BUILD FAILED in 12s`
    BuildFailed,
    /// `BUILD SUCCESSFUL in 3s`
    BuildSuccessful,
    /// `* What went wrong:` / `* Try:` / `* Exception is:` / `* Get more help at …`
    GradleSection,
    /// `e: file:///…/File.kt:12:5 …`
    KotlinError,
    /// `w: file:///…/File.kt:12:5 …`
    KotlinWarning,
    /// `/abs/File.java:12: error: …` / `error: [Dagger/…]`
    JavacError,
    /// `… AAPT: error: …`
    AaptError,
    /// `ERROR: R8: …`
    R8Error,
    /// `Force finishing activity …`
    ForceFinishing,
}

impl LineKind {
    /// Zeilen, die einen Java/Kotlin-Stacktrace fortsetzen.
    pub fn is_trace_continuation(self) -> bool {
        matches!(self, Self::Frame | Self::More | Self::CausedBy | Self::Suppressed | Self::Process)
    }

    /// Zeilen mit einem verlinkbaren Build-Pfad.
    pub fn is_build_error(self) -> bool {
        matches!(self, Self::KotlinError | Self::KotlinWarning | Self::JavacError | Self::AaptError | Self::R8Error)
    }
}

/// Ergebnis der Präfix-Zerlegung einer Logcat-Zeile.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct Prefix {
    /// Byte-Offset der Nachricht in der Zeile.
    pub msg: usize,
    /// PID (0 = keine Logcat-Zeile).
    pub pid: u32,
    /// Byte-Bereich des Tags in der Zeile (ohne Leerzeichen am Ende).
    pub tag: (usize, usize),
    /// Level-Buchstabe (`b'E'` …), 0 wenn unbekannt.
    pub level: u8,
}

impl Prefix {
    pub fn has_logcat(&self) -> bool {
        self.pid != 0 || self.level != 0
    }
}

#[inline]
fn dig(b: u8) -> bool {
    b.is_ascii_digit()
}

#[inline]
fn is_level(b: u8) -> bool {
    matches!(b, b'V' | b'D' | b'I' | b'W' | b'E' | b'F' | b'A')
}

fn skip_spaces(l: &[u8], mut i: usize) -> usize {
    while i < l.len() && l[i] == b' ' {
        i += 1;
    }
    i
}

fn parse_num(l: &[u8], mut i: usize) -> (u32, usize) {
    let mut n: u32 = 0;
    while i < l.len() && dig(l[i]) {
        n = n.saturating_mul(10).saturating_add(u32::from(l[i] - b'0'));
        i += 1;
    }
    (n, i)
}

fn trim_end(l: &[u8], start: usize, mut end: usize) -> usize {
    while end > start && l[end - 1] == b' ' {
        end -= 1;
    }
    end
}

/// `L/TAG(  PID): msg` (brief/time) oder `L/TAG: msg` (tag); `i` zeigt auf den Level-Buchstaben.
fn parse_brief(l: &[u8], i: usize) -> Option<Prefix> {
    let level = l[i];
    let tag_start = i + 2;
    let rest = &l[tag_start..];
    let colon = memmem::find(rest, b": ");
    let paren = memchr::memchr(b'(', rest);
    if let Some(p) = paren {
        if colon.is_none_or(|c| p < c) {
            let j = skip_spaces(l, tag_start + p + 1);
            let (pid, k) = parse_num(l, j);
            if k > j && l.get(k) == Some(&b')') {
                let msg = if l.get(k + 1) == Some(&b':') { skip_one_space(l, k + 2) } else { k + 1 };
                return Some(Prefix { msg, pid, tag: (tag_start, trim_end(l, tag_start, tag_start + p)), level });
            }
        }
    }
    let c = colon?;
    Some(Prefix { msg: tag_start + c + 2, pid: 0, tag: (tag_start, trim_end(l, tag_start, tag_start + c)), level })
}

fn skip_one_space(l: &[u8], i: usize) -> usize {
    if l.get(i) == Some(&b' ') { i + 1 } else { i }
}

/// Zerlegt das Logcat-Präfix. Rohzeilen liefern `Prefix { msg: 0, pid: 0, .. }`.
pub fn parse_prefix(l: &[u8]) -> Prefix {
    let n = l.len();
    let ts = if n >= 18 && dig(l[0]) && dig(l[1]) && l[2] == b'-' && dig(l[3]) && l[5] == b' ' && l[8] == b':' {
        18
    } else if n >= 23 && dig(l[0]) && dig(l[3]) && l[4] == b'-' && l[7] == b'-' && l[10] == b' ' && l[13] == b':' {
        23
    } else {
        0
    };
    if ts == 0 {
        if n >= 3 && is_level(l[0]) && l[1] == b'/' {
            return parse_brief(l, 0).unwrap_or_default();
        }
        return Prefix::default();
    }
    // Zeitstempel kann länger sein (-v usec/nsec, Zeitzone): bis zum Leerzeichen.
    let mut i = ts;
    while i < n && l[i] != b' ' {
        i += 1;
    }
    i = skip_spaces(l, i);
    if i + 1 < n && is_level(l[i]) && l[i + 1] == b'/' {
        return parse_brief(l, i).unwrap_or(Prefix { msg: i, ..Prefix::default() });
    }
    // -v uid: Token vor der PID, das nicht mit einer Ziffer beginnt (u0_a123, root, system).
    if i < n && !dig(l[i]) {
        while i < n && l[i] != b' ' {
            i += 1;
        }
        i = skip_spaces(l, i);
    }
    let (pid, j) = parse_num(l, i);
    if j == i {
        return Prefix { msg: i, ..Prefix::default() };
    }
    i = j;
    if l.get(i) == Some(&b'-') {
        // Android Studio: PID-TID  TAG  package  L  msg
        let (_, k) = parse_num(l, i + 1);
        let tag_s = skip_spaces(l, k);
        let mut tag_e = tag_s;
        while tag_e < n && l[tag_e] != b' ' {
            tag_e += 1;
        }
        let mut p = skip_spaces(l, tag_e);
        // Paket (kann fehlen): Token, das kein einzelner Level-Buchstabe ist.
        if !(p + 1 < n && is_level(l[p]) && l[p + 1] == b' ') {
            while p < n && l[p] != b' ' {
                p += 1;
            }
            p = skip_spaces(l, p);
        }
        let level = if p < n && is_level(l[p]) { l[p] } else { 0 };
        let msg = skip_spaces(l, (p + 1).min(n));
        return Prefix { msg, pid: pid.max(1), tag: (tag_s, tag_e), level };
    }
    // threadtime: PID TID L TAG: msg
    i = skip_spaces(l, i);
    let (_, k) = parse_num(l, i);
    i = skip_spaces(l, k);
    if i + 1 >= n || !is_level(l[i]) || l[i + 1] != b' ' {
        return Prefix { msg: i.min(n), pid, ..Prefix::default() };
    }
    let level = l[i];
    let tag_s = i + 2;
    match memmem::find(&l[tag_s..], b": ") {
        Some(c) => Prefix { msg: tag_s + c + 2, pid: pid.max(1), tag: (tag_s, trim_end(l, tag_s, tag_s + c)), level },
        None => Prefix { msg: tag_s, pid: pid.max(1), tag: (tag_s, tag_s), level },
    }
}

/// Anker, Reihenfolge = Priorität bei gleicher Startposition (LeftmostFirst).
const ANCHORS: &[&str] = &[
    "FATAL EXCEPTION",                                                     // 0
    "Exception in thread \"",                                              // 1
    "Caused by: ",                                                         // 2
    "Suppressed: ",                                                        // 3
    "at ",                                                                 // 4
    "... ",                                                                // 5
    "Process: ",                                                           // 6
    "*** *** *** *** *** *** *** *** *** *** *** *** *** *** *** ***",     // 7
    "Fatal signal ",                                                       // 8
    "signal ",                                                             // 9
    "Abort message: ",                                                     // 10
    "backtrace:",                                                          // 11
    "stack:",                                                              // 12
    "memory near ",                                                        // 13
    "code around ",                                                        // 14
    "memory map (",                                                        // 15
    "open files:",                                                         // 16
    "--- --- ---",                                                         // 17
    "----- end -----",                                                     // 18
    "----- end ",                                                          // 19
    "----- pid ",                                                          // 20
    "ANR in ",                                                             // 21
    "> Task ",                                                             // 22
    "FAILURE: ",                                                           // 23
    "BUILD FAILED",                                                        // 24
    "BUILD SUCCESSFUL",                                                    // 25
    "* What went wrong:",                                                  // 26
    "* Try:",                                                              // 27
    "* Exception is:",                                                     // 28
    "* Get more help",                                                     // 29
    "e: ",                                                                 // 30
    "w: ",                                                                 // 31
    "AAPT: error",                                                         // 32
    ": error: ",                                                           // 33
    "error: ",                                                             // 34
    "ERROR: R8",                                                           // 35
    "--------- beginning of ",                                             // 36
    "Force finishing activity",                                            // 37
    "pid: ",                                                               // 38
];

/// Gemeinsamer Automat, einmal gebaut.
pub static ANCHOR_AC: LazyLock<AhoCorasick> = LazyLock::new(|| {
    AhoCorasickBuilder::new()
        .match_kind(MatchKind::LeftmostFirst)
        .ascii_case_insensitive(false)
        .build(ANCHORS)
        .expect("Anker-Automat")
});

/// Nachricht ohne führende Leerzeichen/Tabs, mit Offset in der Zeile.
pub fn trimmed_message(line: &[u8], p: &Prefix) -> (usize, usize) {
    let mut s = p.msg.min(line.len());
    while s < line.len() && (line[s] == b' ' || line[s] == b'\t') {
        s += 1;
    }
    (s, line.len())
}

fn is_native_frame(t: &[u8]) -> bool {
    if t.first() != Some(&b'#') {
        return false;
    }
    let (_, i) = parse_num(t, 1);
    i > 1 && t[i..].starts_with(b" pc ")
}

/// Klassifiziert eine Zeile (ohne `\n`, `\r` wird ignoriert).
pub fn classify_with(line: &[u8], ac: &AhoCorasick) -> (LineKind, Prefix) {
    let line = line.strip_suffix(b"\r").unwrap_or(line);
    let p = parse_prefix(line);
    let (s, e) = trimmed_message(line, &p);
    let t = &line[s..e];
    let fallback = if p.has_logcat() { LineKind::Log } else { LineKind::Plain };
    if t.is_empty() {
        return (if p.has_logcat() { LineKind::Log } else { LineKind::Blank }, p);
    }
    if is_native_frame(t) {
        return (LineKind::NativeFrame, p);
    }
    if t[0] == b'"' && (memmem::find(t, b" prio=").is_some() || memmem::find(t, b" tid=").is_some()) {
        return (LineKind::AnrThread, p);
    }
    for m in ac.find_iter(t) {
        let at0 = m.start() == 0;
        let kind = match m.pattern().as_usize() {
            0 if at0 => LineKind::FatalException,
            1 if at0 => LineKind::ExceptionInThread,
            2 if at0 => LineKind::CausedBy,
            3 if at0 => LineKind::Suppressed,
            4 if at0 && memchr::memchr(b'(', t).is_some() => LineKind::Frame,
            5 if at0 && t.get(4).is_some_and(|b| dig(*b)) => LineKind::More,
            6 if at0 => LineKind::Process,
            7 if at0 => LineKind::TombstoneStart,
            8 => LineKind::Signal,
            9 if at0 && t.get(7).is_some_and(|b| dig(*b)) => LineKind::Signal,
            10 if at0 => LineKind::AbortMessage,
            11..=17 if at0 => LineKind::TombstoneSection,
            18 if at0 => LineKind::TombstoneEnd,
            19 if at0 => LineKind::AnrTraceEnd,
            20 if at0 => LineKind::AnrTraceStart,
            21 if at0 => LineKind::AnrIn,
            22 if at0 => {
                if t.ends_with(b" FAILED") { LineKind::TaskFailed } else { LineKind::TaskHeader }
            }
            23 if at0 => LineKind::BuildFailure,
            24 if at0 => LineKind::BuildFailed,
            25 if at0 => LineKind::BuildSuccessful,
            26..=29 if at0 => LineKind::GradleSection,
            30 if at0 => LineKind::KotlinError,
            31 if at0 => LineKind::KotlinWarning,
            32 => LineKind::AaptError,
            33 => LineKind::JavacError,
            34 if at0 => LineKind::JavacError,
            35 if at0 => LineKind::R8Error,
            36 if at0 => LineKind::BufferMarker,
            37 => LineKind::ForceFinishing,
            38 if at0 && memmem::find(t, b">>> ").is_some() => LineKind::TombstonePid,
            _ => continue,
        };
        return (kind, p);
    }
    (fallback, p)
}

/// Klassifiziert eine Zeile mit dem gemeinsamen Automaten.
pub fn classify(line: &[u8]) -> LineKind {
    classify_with(line, &ANCHOR_AC).0
}

/// Framework-Pakete, deren Frames nicht verlinkt werden.
pub fn is_framework_class(fqcn: &str) -> bool {
    const PREFIXES: &[&str] = &[
        "android.", "java.", "javax.", "kotlin.", "kotlinx.", "androidx.", "com.android.internal.", "com.android.server.",
        "dalvik.", "libcore.", "sun.", "jdk.", "org.junit.", "org.gradle.",
    ];
    PREFIXES.iter().any(|p| fqcn.starts_with(p))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn prefixes() {
        let l = b"12-10 22:33:01.123  4321  4350 E AndroidRuntime: FATAL EXCEPTION: main";
        let p = parse_prefix(l);
        assert_eq!(p.pid, 4321);
        assert_eq!(&l[p.tag.0..p.tag.1], b"AndroidRuntime");
        assert_eq!(&l[p.msg..], b"FATAL EXCEPTION: main");

        let l = b"E/AndroidRuntime( 4321): FATAL EXCEPTION: main";
        let p = parse_prefix(l);
        assert_eq!((p.pid, &l[p.msg..]), (4321, &b"FATAL EXCEPTION: main"[..]));

        let l = b"12-10 22:33:01.123 E/AndroidRuntime( 4321): \tat a.B.c(B.kt:1)";
        assert_eq!(classify(l), LineKind::Frame);

        let l = b"E/AndroidRuntime: Caused by: x.Y";
        assert_eq!(classify(l), LineKind::CausedBy);

        let l = b"2026-12-10 22:33:01.123  4321-4350  AndroidRuntime  com.example  E  FATAL EXCEPTION: main";
        let p = parse_prefix(l);
        assert_eq!((p.pid, p.level, &l[p.msg..]), (4321, b'E', &b"FATAL EXCEPTION: main"[..]));

        let l = b"12-10 22:33:01.123 u0_a123  4321  4350 E AndroidRuntime: FATAL EXCEPTION: main";
        assert_eq!(parse_prefix(l).pid, 4321);
        assert_eq!(classify(l), LineKind::FatalException);
    }

    #[test]
    fn kinds() {
        assert_eq!(classify(b"\tat com.example.app.MainActivity.onCreate(MainActivity.kt:42)"), LineKind::Frame);
        assert_eq!(classify(b"\t... 12 more"), LineKind::More);
        assert_eq!(classify(b"signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0"), LineKind::Signal);
        assert_eq!(classify(b"      #00 pc 000000000004e8c0  /x/libnative.so (crash+24)"), LineKind::NativeFrame);
        assert_eq!(classify(b"> Task :app:compileDebugKotlin FAILED"), LineKind::TaskFailed);
        assert_eq!(classify(b"> Task :app:preBuild UP-TO-DATE"), LineKind::TaskHeader);
        assert_eq!(classify(b"e: file:///p/A.kt:1:2 x"), LineKind::KotlinError);
        assert_eq!(classify(b"Cause: null pointer dereference"), LineKind::Plain);
        assert_eq!(classify(b"/p/Util.java:12: error: cannot find symbol"), LineKind::JavacError);
        assert_eq!(classify(b"ERROR: /p/res/layout/main.xml:12: AAPT: error: attribute"), LineKind::AaptError);
        assert_eq!(classify(b"----- end -----"), LineKind::TombstoneEnd);
        assert_eq!(classify(b"----- end 4321 -----"), LineKind::AnrTraceEnd);
        assert_eq!(classify(b"\"main\" prio=5 tid=1 Blocked"), LineKind::AnrThread);
        assert_eq!(classify(b""), LineKind::Blank);
        assert_eq!(classify(b"12-10 22:33:01.123  1  2 F libc    : Fatal signal 11 (SIGSEGV), code 1 (SEGV_MAPERR)"), LineKind::Signal);
    }
}
