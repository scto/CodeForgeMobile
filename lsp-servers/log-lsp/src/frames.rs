//! Zerlegung einzelner, schon klassifizierter Zeilen: Java/Kotlin-Frames und Build-Pfade
//! (`e: file:///…:L:C`, `/abs/File.java:L: error:`, AAPT2). Arbeitet auf `&str` einer Zeile, ohne Allokation.

use crate::classify::{is_framework_class, parse_prefix, trimmed_message};

/// `at <fqcn>.<method>(<File>:<line>)`
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JavaFrame<'a> {
    /// Voll qualifizierte Klasse inkl. `$Inner`.
    pub class: &'a str,
    pub method: &'a str,
    /// Quelle in den Klammern (`MainActivity.kt`, `Unknown Source`, `Native Method`, …).
    pub file: &'a str,
    /// 1-basierte Zeile aus dem Log.
    pub line: Option<u32>,
    /// Byte-Bereich von `File.kt:42` in der Zeile.
    pub span: (usize, usize),
}

impl JavaFrame<'_> {
    /// Paket der äußeren Klasse (`com.example.app`).
    pub fn package(&self) -> &str {
        let outer = self.class.split('$').next().unwrap_or(self.class);
        outer.rfind('.').map_or("", |i| &outer[..i])
    }

    /// Framework-Frame (android., java., kotlin., …)?
    pub fn is_framework(&self) -> bool {
        is_framework_class(self.class)
    }

    /// Verweist der Frame auf eine Quelldatei, die im Workspace liegen kann?
    pub fn is_linkable(&self) -> bool {
        let ext_ok = [".kt", ".java", ".kts"].iter().any(|e| self.file.ends_with(e));
        ext_ok && self.file != "SourceFile" && !self.is_framework()
    }
}

/// Zerlegt einen Java/Kotlin-Frame (mit oder ohne Logcat-Präfix).
pub fn parse_java_frame(line: &str) -> Option<JavaFrame<'_>> {
    let b = line.as_bytes();
    let p = parse_prefix(b);
    let (s, _) = trimmed_message(b, &p);
    let rest = line.get(s..)?.strip_prefix("at ")?;
    let base = s + 3;
    let open = rest.find('(')?;
    let close = open + rest[open..].find(')')?;
    let qual = rest[..open].trim_end();
    let dot = qual.rfind('.')?;
    let (class, method) = (&qual[..dot], &qual[dot + 1..]);
    let src = &rest[open + 1..close];
    let (file, line_no) = match src.rfind(':') {
        Some(c) => (&src[..c], src[c + 1..].parse::<u32>().ok()),
        None => (src, None),
    };
    Some(JavaFrame { class, method, file, line: line_no, span: (base + open + 1, base + close) })
}

/// Pfad mit Zeile/Spalte aus einer Build-Ausgabe.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PathRef<'a> {
    pub path: &'a str,
    /// 1-basiert.
    pub line: u32,
    /// 1-basiert.
    pub col: Option<u32>,
    /// Byte-Bereich von Pfad bis Zeile/Spalte in der Zeile.
    pub span: (usize, usize),
}

fn num_at(s: &str, i: usize) -> Option<(u32, usize)> {
    let b = s.as_bytes();
    let mut j = i;
    while j < b.len() && b[j].is_ascii_digit() {
        j += 1;
    }
    if j == i {
        return None;
    }
    s[i..j].parse().ok().map(|n| (n, j))
}

/// Zerlegt `e: file:///…/A.kt:12:5 …`, `e: /…/A.kt: (12, 5): …`, `e: [ksp] /…/A.kt:12: …`,
/// `/…/Util.java:12: error: …` und `ERROR: /…/main.xml:12: AAPT: error: …`.
pub fn parse_build_path(line: &str) -> Option<PathRef<'_>> {
    let b = line.as_bytes();
    let p = parse_prefix(b);
    let (mut s, _) = trimmed_message(b, &p);
    for pre in ["e: ", "w: ", "ERROR: ", "ERROR:", "error: ", "warning: "] {
        if line[s..].starts_with(pre) {
            s += pre.len();
            break;
        }
    }
    if line[s..].starts_with('[') {
        // e: [ksp] /path…
        if let Some(c) = line[s..].find("] ") {
            s += c + 2;
        }
    }
    let path_start = s;
    let mut path_s = s;
    if line[s..].starts_with("file://") {
        path_s = s + "file://".len();
    }
    // erstes ':' nach dem letzten '/', dem eine Ziffer oder " (" folgt und vor dem eine Endung steht
    let mut search = path_s;
    while let Some(off) = memchr::memchr(b':', &b[search..]) {
        let c = search + off;
        let seg_start = line[path_s..c].rfind(['/', '\\']).map_or(path_s, |i| path_s + i + 1);
        let has_ext = line[seg_start..c].contains('.');
        if has_ext && c > path_s {
            if let Some((ln, j)) = num_at(line, c + 1) {
                let (col, end) = match b.get(j) {
                    Some(b':') => match num_at(line, j + 1) {
                        Some((col, k)) => (Some(col), k),
                        None => (None, j),
                    },
                    _ => (None, j),
                };
                return Some(PathRef { path: &line[path_s..c], line: ln, col, span: (path_start, end) });
            }
            if line[c..].starts_with(": (") {
                // alte Kotlin-Form: File.kt: (12, 5)
                if let Some((ln, j)) = num_at(line, c + 3) {
                    let col = line[j..].strip_prefix(", ").and_then(|r| num_at(r, 0)).map(|(n, _)| n);
                    let end = line[j..].find(')').map_or(j, |e| j + e + 1);
                    return Some(PathRef { path: &line[path_s..c], line: ln, col, span: (path_start, end) });
                }
            }
        }
        search = c + 1;
    }
    None
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn java_frame() {
        let l = "12-10 22:33:01.120  4321  4321 E AndroidRuntime: \tat com.example.app.MainActivity.onCreate(MainActivity.kt:42)";
        let f = parse_java_frame(l).unwrap();
        assert_eq!(f.class, "com.example.app.MainActivity");
        assert_eq!(f.method, "onCreate");
        assert_eq!(f.file, "MainActivity.kt");
        assert_eq!(f.line, Some(42));
        assert_eq!(&l[f.span.0..f.span.1], "MainActivity.kt:42");
        assert_eq!(f.package(), "com.example.app");
        assert!(f.is_linkable());

        let f = parse_java_frame("\tat com.example.app.MainActivity$onCreate$1.invoke(Unknown Source:12)").unwrap();
        assert!(!f.is_linkable());
        assert_eq!(f.package(), "com.example.app");
        let f = parse_java_frame("\tat android.app.Activity.performCreate(Activity.java:8595)").unwrap();
        assert!(!f.is_linkable());
        let f = parse_java_frame("    at a.b.c(SourceFile:12)").unwrap();
        assert!(!f.is_linkable());
        let f = parse_java_frame("\tat com.x.Native.call(Native Method)").unwrap();
        assert_eq!(f.line, None);
        assert!(!f.is_linkable());
    }

    #[test]
    fn build_paths() {
        let l = "e: file:///work/app/src/main/java/com/example/app/MainActivity.kt:42:13 Unresolved reference 'foo'.";
        let p = parse_build_path(l).unwrap();
        assert_eq!(p.path, "/work/app/src/main/java/com/example/app/MainActivity.kt");
        assert_eq!((p.line, p.col), (42, Some(13)));

        let p = parse_build_path("e: /p/app/A.kt: (42, 13): Unresolved reference: foo").unwrap();
        assert_eq!((p.path, p.line, p.col), ("/p/app/A.kt", 42, Some(13)));

        let p = parse_build_path("/p/app/src/Util.java:12: error: cannot find symbol").unwrap();
        assert_eq!((p.path, p.line, p.col), ("/p/app/src/Util.java", 12, None));

        let p = parse_build_path("ERROR: /p/app/src/main/res/layout/main.xml:12: AAPT: error: attribute").unwrap();
        assert_eq!((p.path, p.line), ("/p/app/src/main/res/layout/main.xml", 12));

        let p = parse_build_path("e: [ksp] /p/A.kt:7: boom").unwrap();
        assert_eq!((p.path, p.line), ("/p/A.kt", 7));

        assert!(parse_build_path("ERROR: R8: Missing class com.foo.Bar").is_none());
    }
}
