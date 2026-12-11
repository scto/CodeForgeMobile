//! Zustandsautomat über `LineKind`: Crash-, Tombstone-, ANR-, ANR-Trace- und Build-Blöcke in einem
//! einzigen linearen Durchlauf.

use crate::classify::{LineKind, Prefix, is_framework_class, parse_prefix, trimmed_message};
use crate::frames::parse_java_frame;
use crate::index::LineIndex;
use crate::signals::parse_signal_line;

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum BlockKind {
    Crash,
    Tombstone,
    Anr,
    AnrTrace,
    TaskFailed,
    BuildFailure,
    BuildError,
    BuildWarning,
}

impl BlockKind {
    /// Rang für die Drosselung: kleiner = wichtiger.
    pub fn rank(self) -> u8 {
        match self {
            Self::Crash | Self::Tombstone | Self::Anr => 0,
            Self::AnrTrace => 1,
            Self::BuildError | Self::TaskFailed | Self::BuildFailure => 2,
            Self::BuildWarning => 3,
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum ChildKind {
    CausedBy,
    Suppressed,
    Section,
    Thread,
}

#[derive(Clone, Debug)]
pub struct Child {
    pub line: u32,
    pub kind: ChildKind,
    pub name: Box<str>,
}

#[derive(Clone, Debug)]
pub struct Block {
    pub kind: BlockKind,
    pub start: u32,
    pub end: u32,
    /// UTF-16-Länge der letzten Zeile (Range-Ende der Diagnose).
    pub end_col: u32,
    /// Kopfzeile, z. B. `FATAL EXCEPTION: main`.
    pub title: Box<str>,
    /// Ursache für die Diagnose, z. B. `java.lang.NullPointerException: boom`.
    pub message: Box<str>,
    pub process: Option<Box<str>>,
    /// Erster App-Frame nach der Ursache (Zeile).
    pub frame_line: Option<u32>,
    /// `MainActivity.kt:42` des ersten App-Frames.
    pub frame_text: Option<Box<str>>,
    pub children: Vec<Child>,
}

impl Block {
    /// Schlüssel für die Aggregation gleicher Exceptions: Typ + oberster App-Frame.
    pub fn aggregate_key(&self) -> (BlockKind, &str, &str) {
        let ty = self.message.split(':').next().unwrap_or("");
        (self.kind, ty, self.frame_text.as_deref().unwrap_or(""))
    }
}

fn lossy(b: &[u8]) -> Box<str> {
    String::from_utf8_lossy(b).trim().into()
}

/// Leichtgewichtiger Hash für Tags (kein Speichern von Strings je Zeile).
fn tag_hash(line: &[u8], p: &Prefix) -> u64 {
    let mut h: u64 = 0xcbf2_9ce4_8422_2325;
    for &b in &line[p.tag.0..p.tag.1] {
        h = (h ^ u64::from(b)).wrapping_mul(0x0100_0000_01b3);
    }
    h
}

struct Open {
    block: Block,
    pid: u32,
    tag: u64,
    /// Zeilen anderer Prozesse seit dem letzten Mitglied.
    gap: u32,
    last_kind: LineKind,
    /// Ursache gesetzt (Exception-Zeile oder `Caused by`) → nächster App-Frame wird primär.
    want_frame: bool,
    have_exception: bool,
}

const MAX_GAP: u32 = 64;

fn utf16_len(b: &[u8]) -> u32 {
    match std::str::from_utf8(b) {
        Ok(s) => s.encode_utf16().count() as u32,
        Err(_) => String::from_utf8_lossy(b).encode_utf16().count() as u32,
    }
}

pub struct Scanner<'t> {
    text: &'t [u8],
    idx: &'t LineIndex,
    out: Vec<Block>,
}

impl<'t> Scanner<'t> {
    fn line(&self, i: usize) -> &'t [u8] {
        let (s, e) = self.idx.line_range(self.text, i);
        &self.text[s..e]
    }

    fn msg(&self, i: usize) -> (&'t [u8], Prefix) {
        let l = self.line(i);
        let p = parse_prefix(l);
        let (s, e) = trimmed_message(l, &p);
        (&l[s..e], p)
    }

    fn finish(&mut self, mut b: Block) {
        b.end_col = utf16_len(self.line(b.end as usize));
        if b.message.is_empty() {
            b.message = b.title.clone();
        }
        self.out.push(b);
    }

    fn new_block(kind: BlockKind, i: usize, title: Box<str>) -> Block {
        Block {
            kind,
            start: i as u32,
            end: i as u32,
            end_col: 0,
            title,
            message: "".into(),
            process: None,
            frame_line: None,
            frame_text: None,
            children: Vec::new(),
        }
    }
}

fn starts_block(k: LineKind) -> bool {
    matches!(
        k,
        LineKind::FatalException
            | LineKind::ExceptionInThread
            | LineKind::TombstoneStart
            | LineKind::AnrIn
            | LineKind::AnrTraceStart
    )
}

/// Erkennt alle Blöcke. Ergebnis nach Startzeile sortiert.
pub fn scan(text: &[u8], idx: &LineIndex) -> Vec<Block> {
    let mut sc = Scanner { text, idx, out: Vec::new() };
    let mut open: Option<Open> = None;
    let mut task: Option<Block> = None;
    let mut failure: Option<Block> = None;
    let mut last_nonblank: u32 = 0;
    let mut want_wrong = false;
    let n = idx.line_count();

    for i in 0..n {
        let kind = idx.kind(i);

        // ---- Laufzeit-Blöcke (Crash/Tombstone/ANR) ----
        if let Some(o) = open.as_mut() {
            let (msg, p) = sc.msg(i);
            let member = if starts_block(kind) {
                false
            } else if o.pid != 0 {
                if p.pid == o.pid && tag_hash(sc.line(i), &p) == o.tag {
                    true
                } else {
                    o.gap += 1;
                    if o.gap > MAX_GAP || kind == LineKind::ForceFinishing || kind == LineKind::BufferMarker {
                        let o = open.take().map(|o| o.block);
                        if let Some(b) = o {
                            sc.finish(b);
                        }
                    }
                    // fremde Zeile: weder Mitglied noch Blockende (bei kleinem Abstand)
                    if open.is_some() {
                        continue_build(&mut sc, i, kind, &mut task, &mut failure, &mut last_nonblank, &mut want_wrong);
                        continue;
                    }
                    false
                }
            } else {
                match o.block.kind {
                    BlockKind::Crash => {
                        kind.is_trace_continuation()
                            || (matches!(o.last_kind, LineKind::FatalException | LineKind::Process)
                                && !o.have_exception
                                && matches!(kind, LineKind::Plain | LineKind::Log))
                    }
                    BlockKind::Tombstone => o.last_kind != LineKind::TombstoneEnd,
                    BlockKind::AnrTrace => o.last_kind != LineKind::AnrTraceEnd,
                    _ => kind != LineKind::Blank,
                }
            };
            if let Some(o) = open.as_mut().filter(|_| member) {
                if o.block.kind == BlockKind::Tombstone && o.last_kind == LineKind::TombstoneEnd {
                    // Tombstone ist mit ----- end ----- abgeschlossen
                } else {
                    o.gap = 0;
                    o.block.end = i as u32;
                    absorb(&sc, o, i, kind, msg);
                    o.last_kind = kind;
                    continue_build(&mut sc, i, kind, &mut task, &mut failure, &mut last_nonblank, &mut want_wrong);
                    continue;
                }
            }
            if let Some(b) = open.take().map(|o| o.block) {
                sc.finish(b);
            }
        }

        if starts_block(kind) {
            let (msg, p) = sc.msg(i);
            let line = sc.line(i);
            let (bk, title): (BlockKind, Box<str>) = match kind {
                LineKind::FatalException | LineKind::ExceptionInThread => (BlockKind::Crash, lossy(msg)),
                LineKind::TombstoneStart => (BlockKind::Tombstone, "Tombstone".into()),
                LineKind::AnrIn => (BlockKind::Anr, lossy(msg)),
                _ => (BlockKind::AnrTrace, lossy(msg)),
            };
            let mut o = Open {
                block: Scanner::new_block(bk, i, title),
                pid: p.pid,
                tag: tag_hash(line, &p),
                gap: 0,
                last_kind: kind,
                want_frame: false,
                have_exception: false,
            };
            if kind == LineKind::ExceptionInThread {
                // Exception in thread "main" java.lang.IllegalStateException: x
                let s = String::from_utf8_lossy(msg);
                if let Some(q) = s.rfind("\" ") {
                    o.block.message = s[q + 2..].trim().into();
                    o.have_exception = true;
                    o.want_frame = true;
                }
            }
            if kind == LineKind::AnrIn {
                let s = String::from_utf8_lossy(msg);
                let proc_ = s["ANR in ".len()..].split_whitespace().next().unwrap_or("");
                o.block.process = Some(proc_.into());
            }
            open = Some(o);
        }

        continue_build(&mut sc, i, kind, &mut task, &mut failure, &mut last_nonblank, &mut want_wrong);
    }
    if let Some(b) = open.take().map(|o| o.block) {
        sc.finish(b);
    }
    if let Some(mut t) = task.take() {
        t.end = last_nonblank.max(t.start);
        sc.finish(t);
    }
    if let Some(mut f) = failure.take() {
        f.end = last_nonblank.max(f.start);
        sc.finish(f);
    }
    let mut out = sc.out;
    out.sort_by_key(|b| (b.start, std::cmp::Reverse(b.end)));
    out
}

/// Übernimmt Details einer Mitgliedszeile in den offenen Block.
fn absorb(sc: &Scanner<'_>, o: &mut Open, i: usize, kind: LineKind, msg: &[u8]) {
    let b = &mut o.block;
    match (b.kind, kind) {
        (BlockKind::Crash, LineKind::Process) => {
            let s = String::from_utf8_lossy(msg);
            let name = s["Process: ".len()..].split(',').next().unwrap_or("").trim();
            b.process = Some(name.into());
        }
        (BlockKind::Crash, LineKind::CausedBy) => {
            let s = lossy(&msg["Caused by: ".len()..]);
            b.children.push(Child { line: i as u32, kind: ChildKind::CausedBy, name: format!("Caused by: {s}").into() });
            b.message = s;
            o.want_frame = true;
            b.frame_line = None;
            b.frame_text = None;
        }
        (BlockKind::Crash, LineKind::Suppressed) => {
            b.children.push(Child { line: i as u32, kind: ChildKind::Suppressed, name: lossy(msg) });
        }
        (BlockKind::Crash, LineKind::Frame) => {
            if o.want_frame && b.frame_line.is_none() {
                let line = String::from_utf8_lossy(sc.line(i));
                if let Some(f) = parse_java_frame(&line) {
                    if !is_framework_class(f.class) {
                        b.frame_line = Some(i as u32);
                        b.frame_text = Some(line[f.span.0..f.span.1].into());
                    }
                }
            }
        }
        (BlockKind::Crash, LineKind::Plain | LineKind::Log) if !o.have_exception => {
            b.message = lossy(msg);
            o.have_exception = true;
            o.want_frame = true;
        }
        (BlockKind::Tombstone, LineKind::TombstonePid) => {
            let s = String::from_utf8_lossy(msg);
            if let (Some(a), Some(z)) = (s.find(">>> "), s.find(" <<<")) {
                if a + 4 <= z {
                    b.process = Some(s[a + 4..z].into());
                }
            }
        }
        (BlockKind::Tombstone, LineKind::Signal) => {
            let s = String::from_utf8_lossy(msg);
            let sl = parse_signal_line(&s);
            let mut m = sl.signal.unwrap_or("signal").to_string();
            if let Some(c) = sl.code {
                m.push_str(&format!(" ({c})"));
            }
            if let Some(f) = sl.fault_addr {
                m.push_str(&format!(", fault addr {f}"));
            }
            b.title = format!("Tombstone: {}", sl.signal.unwrap_or("signal")).into();
            b.message = m.into();
        }
        (BlockKind::Tombstone, LineKind::AbortMessage) => {
            let s = lossy(msg);
            b.message = format!("{} – {}", b.message, s).into();
        }
        (BlockKind::Tombstone, LineKind::TombstoneSection) => {
            b.children.push(Child { line: i as u32, kind: ChildKind::Section, name: lossy(msg) });
        }
        (BlockKind::Anr, _) => {
            if msg.starts_with(b"Reason: ") {
                b.message = lossy(msg);
            }
        }
        (BlockKind::AnrTrace, LineKind::AnrThread) => {
            b.children.push(Child { line: i as u32, kind: ChildKind::Thread, name: lossy(msg) });
        }
        (BlockKind::AnrTrace, _) if msg.starts_with(b"Cmd line: ") => {
            b.process = Some(lossy(&msg["Cmd line: ".len()..]));
        }
        _ => {}
    }
}

/// Build-Blöcke laufen unabhängig von Laufzeit-Blöcken (Build-Logs haben kein Logcat-Präfix).
fn continue_build(
    sc: &mut Scanner<'_>,
    i: usize,
    kind: LineKind,
    task: &mut Option<Block>,
    failure: &mut Option<Block>,
    last_nonblank: &mut u32,
    want_wrong: &mut bool,
) {
    match kind {
        LineKind::TaskFailed | LineKind::TaskHeader | LineKind::BuildFailure | LineKind::BuildFailed | LineKind::BuildSuccessful => {
            if let Some(mut t) = task.take() {
                t.end = (*last_nonblank).max(t.start);
                sc.finish(t);
            }
        }
        _ => {}
    }
    match kind {
        LineKind::TaskFailed => {
            let (msg, _) = sc.msg(i);
            let mut b = Scanner::new_block(BlockKind::TaskFailed, i, lossy(msg));
            b.message = b.title.clone();
            *task = Some(b);
        }
        LineKind::BuildFailure => {
            if let Some(mut f) = failure.take() {
                f.end = (*last_nonblank).max(f.start);
                sc.finish(f);
            }
            let (msg, _) = sc.msg(i);
            *failure = Some(Scanner::new_block(BlockKind::BuildFailure, i, lossy(msg)));
        }
        LineKind::BuildFailed => {
            if let Some(mut f) = failure.take() {
                f.end = i as u32;
                sc.finish(f);
            }
        }
        LineKind::GradleSection => {
            if let Some(f) = failure.as_mut() {
                let (msg, _) = sc.msg(i);
                f.children.push(Child { line: i as u32, kind: ChildKind::Section, name: lossy(msg) });
                *want_wrong = msg.starts_with(b"* What went wrong:");
            }
        }
        k if k.is_build_error() => {
            let (msg, _) = sc.msg(i);
            let bk = if k == LineKind::KotlinWarning { BlockKind::BuildWarning } else { BlockKind::BuildError };
            let mut b = Scanner::new_block(bk, i, lossy(msg));
            // javac: Codezeile + ^-Zeile gehören dazu
            if k == LineKind::JavacError && i + 2 < sc.idx.line_count() {
                let caret = sc.line(i + 2);
                if caret.iter().all(|c| *c == b' ' || *c == b'\t' || *c == b'^') && caret.contains(&b'^') {
                    b.end = (i + 2) as u32;
                }
            }
            b.message = b.title.clone();
            sc.finish(b);
        }
        LineKind::Blank => {}
        _ => {
            if *want_wrong {
                if let Some(f) = failure.as_mut() {
                    let (msg, _) = sc.msg(i);
                    if f.message.is_empty() && !msg.is_empty() {
                        f.message = format!("Build failed: {}", lossy(msg)).into();
                    }
                }
                *want_wrong = false;
            }
        }
    }
    if kind != LineKind::Blank {
        *last_nonblank = i as u32;
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::classify::ANCHOR_AC;

    fn blocks(text: &str) -> Vec<Block> {
        let idx = LineIndex::build(text.as_bytes(), &ANCHOR_AC);
        scan(text.as_bytes(), &idx)
    }

    #[test]
    fn crash_threadtime_with_interleaved_line() {
        let t = "\
12-10 22:33:01.120  4321  4321 E AndroidRuntime: FATAL EXCEPTION: main
12-10 22:33:01.120  4321  4321 E AndroidRuntime: Process: com.example.app, PID: 4321
12-10 22:33:01.120  4321  4321 E AndroidRuntime: java.lang.RuntimeException: Unable to start activity
12-10 22:33:01.120  4321  4321 E AndroidRuntime: \tat android.app.ActivityThread.main(ActivityThread.java:8177)
12-10 22:33:01.121  1234  1250 I ActivityManager: unrelated
12-10 22:33:01.120  4321  4321 E AndroidRuntime: Caused by: java.lang.NullPointerException: boom
12-10 22:33:01.120  4321  4321 E AndroidRuntime: \tat com.example.app.MainActivity.onCreate(MainActivity.kt:42)
12-10 22:33:01.120  4321  4321 E AndroidRuntime: \t... 12 more
12-10 22:33:01.300  1234  1250 I ActivityManager: after
";
        let b = blocks(t);
        assert_eq!(b.len(), 1);
        let c = &b[0];
        assert_eq!((c.kind, c.start, c.end), (BlockKind::Crash, 0, 7));
        assert_eq!(&*c.message, "java.lang.NullPointerException: boom");
        assert_eq!(c.process.as_deref(), Some("com.example.app"));
        assert_eq!(c.frame_line, Some(6));
        assert_eq!(c.frame_text.as_deref(), Some("MainActivity.kt:42"));
        assert_eq!(c.children.len(), 1);
    }

    #[test]
    fn raw_trace_tombstone_gradle() {
        let t = "\
Exception in thread \"main\" java.lang.IllegalStateException: x
\tat com.example.Foo.bar(Foo.kt:3)
\t... 2 more
plain
*** *** *** *** *** *** *** *** *** *** *** *** *** *** *** ***
pid: 4321, tid: 4350, name: RenderThread  >>> com.example.app <<<
signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0000000000000000
backtrace:
      #00 pc 000000000004e8c0  /data/app/lib/arm64/libnative.so (crash+24)
----- end -----
> Task :app:compileDebugKotlin FAILED
e: file:///p/app/src/main/java/com/example/app/MainActivity.kt:42:13 Unresolved reference 'foo'.

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':app:compileDebugKotlin'.

BUILD FAILED in 12s
";
        let b = blocks(t);
        let kinds: Vec<_> = b.iter().map(|b| (b.kind, b.start, b.end)).collect();
        assert_eq!(
            kinds,
            vec![
                (BlockKind::Crash, 0, 2),
                (BlockKind::Tombstone, 4, 9),
                (BlockKind::TaskFailed, 10, 11),
                (BlockKind::BuildError, 11, 11),
                (BlockKind::BuildFailure, 13, 18),
            ]
        );
        assert_eq!(&*b[1].message, "SIGSEGV (SEGV_MAPERR), fault addr 0x0000000000000000");
        assert_eq!(b[1].process.as_deref(), Some("com.example.app"));
        assert!(b[4].message.contains("Execution failed"));
    }
}
