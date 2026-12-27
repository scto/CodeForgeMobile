//! Gemeinsame Fixtures für die Integrationstests.
#![allow(dead_code)]

use std::fmt::Write as _;
use std::path::{Path, PathBuf};

pub const CRASH: &str = "\
12-10 22:33:01.120  4321  4321 E AndroidRuntime: FATAL EXCEPTION: main
12-10 22:33:01.120  4321  4321 E AndroidRuntime: Process: com.example.app, PID: 4321
12-10 22:33:01.120  4321  4321 E AndroidRuntime: java.lang.RuntimeException: Unable to start activity
12-10 22:33:01.120  4321  4321 E AndroidRuntime: \tat android.app.ActivityThread.performLaunchActivity(ActivityThread.java:3782)
12-10 22:33:01.120  4321  4321 E AndroidRuntime: \tat android.app.ActivityThread.main(ActivityThread.java:8177)
12-10 22:33:01.120  4321  4321 E AndroidRuntime: Caused by: java.lang.NullPointerException: boom
12-10 22:33:01.120  4321  4321 E AndroidRuntime: \tat com.example.app.MainActivity.onCreate(MainActivity.kt:42)
12-10 22:33:01.120  4321  4321 E AndroidRuntime: \tat android.app.Activity.performCreate(Activity.java:8595)
12-10 22:33:01.120  4321  4321 E AndroidRuntime: \t... 12 more
";

pub const TOMBSTONE: &str = "\
12-10 22:33:02.000  5555  5560 F DEBUG   : *** *** *** *** *** *** *** *** *** *** *** *** *** *** *** ***
12-10 22:33:02.000  5555  5560 F DEBUG   : Build fingerprint: 'google/oriole/oriole:14/AP2A.240805.005/12025142:user/release-keys'
12-10 22:33:02.000  5555  5560 F DEBUG   : pid: 4321, tid: 4350, name: RenderThread  >>> com.example.app <<<
12-10 22:33:02.000  5555  5560 F DEBUG   : signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0000000000000000
12-10 22:33:02.000  5555  5560 F DEBUG   : Cause: null pointer dereference
12-10 22:33:02.000  5555  5560 F DEBUG   : backtrace:
12-10 22:33:02.000  5555  5560 F DEBUG   :       #00 pc 000000000004e8c0  /data/app/~~x/com.example.app-y/lib/arm64/libnative.so (Java_com_example_app_Native_crash+24)
12-10 22:33:02.000  5555  5560 F DEBUG   :       #01 pc 0000000000355e30  /apex/com.android.art/lib64/libart.so (art_quick_generic_jni_trampoline+144)
12-10 22:33:02.000  5555  5560 F DEBUG   :       #02 pc 0000000000355e40  /apex/com.android.art/lib64/libart.so (art_quick_invoke_stub+584)
";

pub const GRADLE: &str = "\
> Task :app:preBuild UP-TO-DATE
> Task :app:compileDebugKotlin FAILED
e: file:///ci/work/app/src/main/java/com/example/app/MainActivity.kt:42:13 Unresolved reference 'foo'.
e: file:///ci/work/app/src/main/java/com/example/app/MainActivity.kt:50:5 Unresolved reference 'bar'.

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':app:compileDebugKotlin'.
> Compilation error. See log for more details.

* Try:
> Run with --stacktrace option to get the stack trace.

BUILD FAILED in 12s
";

/// Temporärer Android-Workspace mit `app/src/main/java/com/example/app/MainActivity.kt`.
pub struct TempWorkspace {
    pub root: PathBuf,
}

impl TempWorkspace {
    pub fn new(tag: &str) -> Self {
        let root = std::env::temp_dir().join(format!("log-lsp-{tag}-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        let src = root.join("app/src/main/java/com/example/app");
        std::fs::create_dir_all(&src).unwrap();
        std::fs::write(src.join("MainActivity.kt"), "package com.example.app\n").unwrap();
        Self { root }
    }

    pub fn main_activity(&self) -> PathBuf {
        self.root.join("app/src/main/java/com/example/app/MainActivity.kt")
    }

    pub fn add(&self, rel: &str) -> PathBuf {
        let p = self.root.join(rel);
        std::fs::create_dir_all(p.parent().unwrap()).unwrap();
        std::fs::write(&p, "x\n").unwrap();
        p
    }

    pub fn path(&self) -> &Path {
        &self.root
    }
}

impl Drop for TempWorkspace {
    fn drop(&mut self) {
        let _ = std::fs::remove_dir_all(&self.root);
    }
}

/// Deterministischer Pseudozufall (xorshift64*).
pub struct Rng(u64);

impl Rng {
    pub fn new(seed: u64) -> Self {
        Self(seed.max(1))
    }
    pub fn next(&mut self) -> u64 {
        let mut x = self.0;
        x ^= x >> 12;
        x ^= x << 25;
        x ^= x >> 27;
        self.0 = x;
        x.wrapping_mul(0x2545_F491_4F6C_DD1D)
    }
    pub fn below(&mut self, n: u64) -> u64 {
        self.next() % n
    }
}

const TAGS: &[&str] = &["ActivityManager", "chatty", "OkHttp", "Choreographer", "ViewRootImpl", "SurfaceFlinger", "WindowManager"];
const EXC: &[&str] = &[
    "java.lang.NullPointerException",
    "java.lang.IllegalStateException",
    "java.lang.IndexOutOfBoundsException",
    "kotlin.UninitializedPropertyAccessException",
    "java.lang.ClassCastException",
];

/// Realistischer, gemischter Log: threadtime-Rauschen, ≥ 300 FATAL-EXCEPTION-Blöcke mit `Caused by`,
/// Tombstones und Gradle-Fehler.
pub fn synthetic_log(lines: usize, seed: u64) -> String {
    let mut r = Rng::new(seed);
    let mut out = String::with_capacity(lines * 100);
    let mut n = 0usize;
    let mut crash_no = 0usize;
    while n < lines {
        let ms = r.below(1000);
        let roll = r.below(1000);
        if roll < 45 && n + 12 < lines {
            // Crash (≈ 1 je 130 Zeilen)
            crash_no += 1;
            let pid = 2000 + r.below(5000);
            let e = EXC[r.below(EXC.len() as u64) as usize];
            let pre = format!("12-10 22:33:{:02}.{ms:03}  {pid}  {pid} E AndroidRuntime: ", r.below(60));
            let _ = write!(
                out,
                "{pre}FATAL EXCEPTION: main\n{pre}Process: com.example.app{c}, PID: {pid}\n\
                 {pre}java.lang.RuntimeException: Unable to start activity\n\
                 {pre}\tat android.app.ActivityThread.performLaunchActivity(ActivityThread.java:3782)\n\
                 {pre}\tat android.app.ActivityThread.main(ActivityThread.java:8177)\n\
                 {pre}Caused by: {e}: boom {c}\n\
                 {pre}\tat com.example.app.Screen{c}.onCreate(Screen{c}.kt:{l})\n\
                 {pre}\tat android.app.Activity.performCreate(Activity.java:8595)\n\
                 {pre}\t... 12 more\n",
                c = crash_no % 997,
                l = 10 + r.below(300)
            );
            n += 9;
        } else if roll < 48 && n + 8 < lines {
            let pre = format!("12-10 22:34:00.{ms:03}  777  780 F DEBUG   : ");
            let _ = write!(
                out,
                "{pre}*** *** *** *** *** *** *** *** *** *** *** *** *** *** *** ***\n\
                 {pre}pid: 4321, tid: 4350, name: RenderThread  >>> com.example.app <<<\n\
                 {pre}signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x{:016x}\n\
                 {pre}backtrace:\n\
                 {pre}      #00 pc 000000000004e8c0  /data/app/~~x/com.example.app-y/lib/arm64/libnative.so (crash+24)\n\
                 {pre}      #01 pc 0000000000355e30  /apex/com.android.art/lib64/libart.so (art_quick_generic_jni_trampoline+144)\n",
                r.below(4096)
            );
            n += 6;
        } else if roll < 50 && n + 4 < lines {
            let _ = write!(
                out,
                "> Task :app:compileDebugKotlin FAILED\n\
                 e: file:///ci/app/src/main/java/com/example/app/File{}.kt:{}:5 Unresolved reference 'x'.\n\
                 FAILURE: Build failed with an exception.\nBUILD FAILED in 3s\n",
                r.below(50),
                1 + r.below(200)
            );
            n += 4;
        } else {
            let tag = TAGS[r.below(TAGS.len() as u64) as usize];
            let lvl = ["V", "D", "I", "W", "E"][r.below(5) as usize];
            let _ = writeln!(
                out,
                "12-10 22:33:{:02}.{ms:03}  {:>5}  {:>5} {lvl} {tag}: Displayed com.example.app/.MainActivity: +{}ms frame={}",
                r.below(60),
                1000 + r.below(9000),
                1000 + r.below(9000),
                r.below(900),
                n
            );
            n += 1;
        }
    }
    out
}
