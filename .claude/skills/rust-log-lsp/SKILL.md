---
name: rust-log-lsp
description: 'Leitfaden zum Bauen, Erweitern und Debuggen eines schnellen, sparsamen Language Servers (LSP) in Rust für Android-.log-Dateien – Logcat threadtime/brief, Java/Kotlin-Stacktraces, NDK-Tombstones, ANR-Dumps, Gradle/Kotlinc/AAPT2-Build-Logs: tower-lsp-server/ropey/dashmap/memchr/aho-corasick mit Zeilen-Offset-Index statt Voll-AST, viewport-basiertem semantic_tokens_range, gedrosselten Diagnosen (max. 250 Crash-/Error-Blöcke), DocumentSymbols, FoldingRanges, DocumentLinks/Go-to-Definition von Stack-Frames auf Workspace-Dateien, Hover für Signale (SIGSEGV/SEGV_MAPERR), 50k-Zeilen-Perf-Test und Smoke-Test über stdio. Verwenden, sobald es um Editor- oder LSP-Unterstützung für Logcat- oder Android-Logdateien in Rust geht – Crash-Navigation, Stacktrace-Links, Log-Folding, Highlighting, große Logs –, auch wenn „LSP“ nicht wörtlich fällt. Nicht für: einen einzelnen Crash analysieren/debuggen, Logging in Apps einrichten (tracing, log4j, Timber), .aidl, .properties, .smali, Sprachserver für andere Formate.'
---

# Log-Language-Server in Rust

Ziel: ein Server, den ein Editor (z. B. CodeForgeMobile über `lsp-client`) per stdio startet und der auch
100-MB-Logcat-Dumps flüssig bedient: Abstürze als Diagnosen und Symbole, klickbare Stack-Frames, Folding für
Stacktraces und Build-Blöcke, Highlighting nur für den sichtbaren Bereich.

Die Formate (Logcat, Ringbuffer-Marker, Stacktraces, Tombstones, ANR, Gradle/Kotlinc/AAPT2) und die
Signal-Erklärungen stehen in `references/android-log-formats.md`. **Vor dem Schreiben von Mustern lesen** –
Logcat-Zeilen sehen ähnlich aus, unterscheiden sich aber je nach Format, Android-Version und Gerät; wer nur
`threadtime` kennt, erkennt die Hälfte der realen Dateien nicht.

## 1. Grundsatz: Logs sind Zeilen, keine Sprache

Ein Log hat keine Grammatik, die ein Syntaxbaum abbilden müsste, aber es ist groß (10⁵–10⁷ Zeilen) und wächst.
Deshalb:

- **Kein Voll-AST** – kein `tree-sitter`, kein `rowan`, kein `nom`/`pest`/`regex` über die ganze Datei als ein
  Dokument. Ein Baum über 5 Mio. Zeilen kostet Gigabytes und Sekunden pro Änderung.
- **Stattdessen ein Zeilen-Index**: ein `Vec<u32>`/`Vec<u64>` mit Zeilenanfängen (aus `memchr::memchr_iter(b'\n', …)`)
  plus kompakte Klassifizierung je Zeile (`Vec<LineKind>` als `u8`). Damit kostet eine 50k-Zeilen-Datei
  wenige hundert KB.
- **Blöcke statt Bäume**: Crash-, ANR-, Tombstone- und Build-Fehler-Blöcke werden als `Range<u32>` von Zeilen in
  einem einzigen linearen Durchlauf erkannt (Zustandsautomat über `LineKind`).
- **Nur das berechnen, was angefragt wird**: Semantic Tokens nur für den Viewport (`semantic_tokens_range`),
  Links und Hover nur für die angefragten Zeilen, Diagnosen gedrosselt.

## 2. Crate-Stack (fest vorgegeben)

| Zweck | Crate | Warum |
|---|---|---|
| LSP | `tower-lsp-server = "0.23"` | natives `async fn`, Typen aus `tower_lsp_server::ls_types` |
| Runtime | `tokio` (`rt-multi-thread`, `macros`, `io-std`, `sync`, `time`, `fs`) | stdio, Debounce, Workspace-Scan |
| Text | `ropey = "1.6"` (`default-features = false`, `simd`, `cr_lines`) | Edits auf großen Dateien, UTF-16-Spalten nur für die gemeldeten Zeilen |
| Dokumente | `dashmap = "6"` | parallele Handler |
| Byte-Suche | `memchr = "2"` | Zeilenumbrüche, `:`/`(` in Frames – SIMD, ohne Allokation |
| Mehrfach-Muster | `aho-corasick = "1"` | alle Anker (`FATAL EXCEPTION`, `at `, `Caused by:`, `*** ***`, `> Task`, `e: `, `AAPT: error`, …) in einem Durchlauf |
| Logging | `tracing` + `tracing-subscriber` (Writer `std::io::stderr`) | stdout gehört dem JSON-RPC-Stream |

Verboten, mit Grund: `tree-sitter`/Voll-AST-Parser (s. o.); `tower-lsp` und `#[async_trait]` (veraltet);
`println!`/`print!`/`dbg!` (zerstört das Framing); `regex` im Zeilen-Hotpath über die ganze Datei (erlaubt nur für
seltene Detailauswertung einzelner, schon erkannter Zeilen, z. B. Hover); `String` pro Zeile oder
`text.lines().collect::<Vec<_>>()` (verdoppelt den Speicher).

Neueste **stabile** Versionen mit `cargo search` prüfen (keine `-rc/-beta/-alpha`).

```toml
[package]
name = "log-lsp"
edition = "2024"
rust-version = "1.85"

[dependencies]
tower-lsp-server = "0.23"
tokio = { version = "1", features = ["rt-multi-thread", "macros", "io-std", "sync", "time", "fs"] }
ropey = { version = "1.6", default-features = false, features = ["simd", "cr_lines"] }
dashmap = "6"
memchr = "2"
aho-corasick = "1"
tracing = "0.1"
tracing-subscriber = { version = "0.3", features = ["env-filter"] }

[profile.release]
debug = 1   # Profiling (perf/samply) mit Symbolen
```

## 3. Architektur

```
src/
  main.rs        stdio-Start, tracing → stderr
  server.rs      impl LanguageServer (dünn), Debounce, Capability-Aushandlung
  document.rs    Document { rope, version, index: LineIndex, blocks: Vec<Block> }
  index.rs       LineIndex: Zeilenstarts (memchr), LineKind je Zeile (aho-corasick + Präfix-Checks)
  classify.rs    Zeilenformat erkennen (threadtime/brief/time/tag/raw/build/tombstone) – je Zeile O(Länge)
  blocks.rs      Zustandsautomat: Crash/ANR/Tombstone/BuildError/TaskFailed-Blöcke
  frames.rs      Stack-Frame-Parser (`at a.b.C.m(File.kt:42)`, `#00 pc … /lib.so (sym+12)`, `e: file:///…:12:5`)
  workspace.rs   Dateiname/Klassenpfad → Workspace-Datei (Index aus src/*/java|kotlin, lazy)
  features/      diagnostics.rs, symbols.rs, folding.rs, links.rs, definition.rs, hover.rs, semantic.rs
  signals.rs     Tabelle Signal/Code → Erklärung (aus der Referenz)
tests/           Formate, Blöcke, Navigation, perf_50k.rs
```

### Indexierung

```rust
pub struct LineIndex {
    starts: Vec<u32>,         // Byte-Offset jedes Zeilenanfangs (u64 ab 4 GiB)
    kinds: Vec<LineKind>,     // #[repr(u8)] enum, 1 Byte je Zeile
}

impl LineIndex {
    pub fn build(text: &[u8], ac: &AhoCorasick) -> Self {
        let mut starts = Vec::with_capacity(text.len() / 80 + 1);
        starts.push(0);
        starts.extend(memchr::memchr_iter(b'\n', text).map(|i| (i + 1) as u32));
        let kinds = starts.windows(2).map(|w| classify(&text[w[0] as usize..w[1] as usize], ac))
            .chain(std::iter::once(/* letzte Zeile */ LineKind::Plain)).collect();
        Self { starts, kinds }
    }
}
```

- `classify` prüft erst billige Präfixe (Ziffern für `MM-DD`, `X/` für brief, `\tat `, `#`, `> Task`, `e: `),
  dann **ein** `aho_corasick.find` auf der Zeile – keine Allokation, kein `regex`.
- `AhoCorasick` einmal bauen (`std::sync::LazyLock`), `MatchKind::LeftmostFirst`.
- Bei `didChange`: ropey aktualisieren; den Index ab der ersten geänderten Zeile neu aufbauen (Logs werden fast
  nur am Ende angehängt → praktisch inkrementell). Bei Volltext-Sync alles neu – ist bei 50k Zeilen < 10 ms.
- Text für den Index über `rope.chunks()` lesen oder einmal als `Vec<u8>` halten (nicht beides dauerhaft).

### Debounce und Drosselung

- Diagnosen nach Änderungen frühestens 150–300 ms nach der letzten Änderung senden (Version vergleichen,
  veraltete Läufe verwerfen) – Logs werden oft im Sekundentakt nachgeladen.
- **Höchstens 250 Diagnosen** pro Dokument: Blöcke nach Schwere (Fatal/Tombstone/ANR > Build-Fehler > `E`-Zeilen)
  und Position sortieren, die ersten 250 senden; gleiche Exception (Typ + oberster App-Frame) aggregieren
  („3× NullPointerException …“, `relatedInformation` auf weitere Vorkommen, gekappt). Bei Kappung eine
  zusätzliche Info-Diagnose in Zeile 0: „N weitere Fehlerblöcke ausgeblendet“ (zählt mit in die 250).
- `E`-Einzelzeilen ohne Block nur als Diagnose, wenn der Client es aktiviert (sonst Rauschen); Standard:
  nur Blöcke.

## 4. Features

| LSP-Anfrage | Inhalt |
|---|---|
| `publishDiagnostics` | ein Eintrag pro Block (Range über den ganzen Block, Nachricht = Exception/Signal/Fehlertext + Prozess), gedrosselt |
| `documentSymbol` | hierarchisch: Top-Level-Symbol je Block (`FATAL EXCEPTION: main – java.lang.NullPointerException`), Kinder: `Caused by`, Tombstone-Abschnitte, Gradle-Task; optional Ringbuffer-Abschnitte (`--------- beginning of crash`) |
| `foldingRange` | Stacktrace-Läufe (`at …`, `... N more`), `Caused by`-Ketten, Tombstone-Abschnitte (backtrace/stack/memory map), ANR-Thread-Dumps, `> Task … FAILED` bis zum nächsten `> Task`/`BUILD FAILED`, `* What went wrong:`/`* Try:`-Abschnitte; `FoldingRangeKind::Region`, `collapsed_text` |
| `documentLink` | Frames `(File.kt:42)`, `e: file:///…/File.kt:12:5`, `/abs/path/File.java:12: error`, AAPT2-Pfade → `target` = `Uri#L42` erst nach Auflösung (`document_link_resolve` lazy, wenn viele Links) |
| `definition` | gleiche Auflösung, liefert `Location` mit **0-basierter** Zeile (`:42` → `line: 41`), Spalte 0 bzw. `:12:5` → (11, 4) |
| `hover` | Signale/Codes (`SIGSEGV`/`SEGV_MAPERR` …), Exception-Typen (Kurz-Erklärung), Logcat-Level, PID/TID-Zuordnung (Prozessname aus `Process:`/`>>> name <<<`), Zeitabstand zur Vorzeile |
| `semanticTokens/range` | nur der angefragte Bereich: Level (V/D/I/W/E/F/A), Zeitstempel, PID/TID, Tag, Frame-Klasse/-Datei, App- vs. Framework-Frames, Signal |
| `semanticTokens/full` | ankündigen nur, wenn nötig; dann gekappt auf die ersten N Zeilen – Clients sollen `range` nutzen |

Capabilities: `text_document_sync` (INCREMENTAL), `document_symbol_provider`, `folding_range_provider`,
`document_link_provider` (resolve), `definition_provider`, `hover_provider`,
`semantic_tokens_provider` mit `range: Some(true)`, `full: None` (oder kleines `full`).

### Stack-Frame → Workspace-Datei

1. Frame zerlegen: `at <pkg>.<Class>[$Inner|$lambda…].<method>(<File>.<kt|java>:<line>)`; `Unknown Source`,
   `Native Method`, `D8$$SyntheticClass` → kein Link.
2. Kandidaten: Dateiname `File.kt` im Workspace-Index (Basename → Pfade). Mehrere Treffer: den nehmen, dessen
   Pfad zum Paket passt (`com/example/app/` aus `com.example.app.MainActivity`); sonst alle als
   `GotoDefinitionResponse::Array`.
3. Workspace-Index lazy beim ersten Bedarf (`spawn_blocking`, `src/**/{java,kotlin}`, `build/`/`.gradle/` überspringen),
   mit `workspace/didChangeWatchedFiles` aktuell halten.
4. Zeile: Logs zählen 1-basiert → `line - 1`, nie negativ (`:0` → 0).
5. Framework-Frames (`android.`, `java.`, `kotlin.`, `kotlinx.`, `androidx.`, `com.android.internal.`) nicht
   verlinken (oder nur über eine Option auf Quellen-JARs).

### Fallen von tower-lsp-server 0.23 (in Testläufen beobachtet)

- **Ein nicht dekodierbarer Frame beendet den Server** – still mit Exit-Code 0 und nur einer `ERROR`-Zeile auf
  stderr (`failed to decode message`). Gilt für kaputtes JSON, laut Quellcode auch für gültiges JSON ohne
  JSON-RPC-Form und `Content-Type` ohne `charset=utf-8`. Wenn der Server robuster sein soll, einen kleinen
  Eingangsfilter vor `Server::new` schalten (Frames lesen, prüfen, ungültige verwerfen und auf stderr melden,
  den Rest weiterreichen) und das mit einem Protokolltest absichern.
- Hängt der Prozess nach `exit`, obwohl der Client stdin offen hält, eine eigene Runtime bauen und nach
  `serve(...).await` mit `runtime.shutdown_timeout(Duration::from_millis(200))` beenden (der Smoke-Test lässt
  stdin bewusst offen).

## 5. Performance-Budget und Test (Pflicht)

`tests/perf_50k.rs` erzeugt deterministisch 50 000 realistische Zeilen (gemischt: threadtime-Rauschen,
≥ 300 `FATAL EXCEPTION`-Blöcke mit Stacktraces und `Caused by`, Tombstones, Gradle-Fehler) und misst
**Indexierung + Block-Erkennung + Diagnosen + Symbole + Folding** zusammen:

```rust
#[test]
fn perf_50k_lines_under_100ms() {
    let text = fixtures::synthetic_log(50_000, 0xC0FFEE);
    let _ = analyze(&text);                                 // Warm-up (LazyLock, Allokator)
    let start = std::time::Instant::now();
    let a = analyze(&text);
    let elapsed = start.elapsed();
    assert!(a.diagnostics.len() <= 250, "Diagnosen nicht gedrosselt: {}", a.diagnostics.len());
    assert!(a.symbols.len() >= 300);
    let budget = if cfg!(debug_assertions) { 1_000 } else { 100 };
    assert!(elapsed.as_millis() < budget, "50k Zeilen: {elapsed:?} (Budget {budget} ms)");
}
```

- Maßgeblich ist der **Release-Lauf**: `cargo test --release --test perf_50k` muss < 100 ms melden. Den Debug-Lauf
  großzügiger zu budgetieren ist ok, solange der Release-Lauf in der Verifikation läuft.
- Die gemessene Zeit mit `eprintln!` im Test ausgeben (Tests dürfen das; der Server nicht).
- Zusätzlich prüfen: Speicher – keine `String`-Kopie je Zeile; `LineIndex` für 50k Zeilen < 1 MB
  (`std::mem::size_of_val(&*idx.starts) + idx.kinds.len()`).

## 6. Weitere Tests

- Je Format eine Fixture (threadtime, brief, time, tag, Tombstone, ANR, Gradle, Kotlinc, AAPT2) mit erwarteten
  Blöcken, Symbolen, Folding-Ranges.
- Navigation: `(MainActivity.kt:42)` → `app/src/main/java/com/example/MainActivity.kt`, Zeile 41; mehrdeutige
  Dateinamen; `Unknown Source` ohne Link.
- Drosselung: 1000 Crash-Blöcke → genau ≤ 250 Diagnosen inkl. Hinweis.
- Robustheit: abgeschnittene Blöcke am Dateiende, CRLF, binärer Müll/ungültiges UTF-8 (Client liefert String,
  aber mit `\u{FFFD}`), sehr lange Zeilen (> 1 MB) ohne Quadratik.

## 7. Verifikation (Pflicht, in dieser Reihenfolge)

Fertig erst, wenn alle Schritte mit Exit-Code 0 enden; die letzten Ausgabezeilen gehören in den Bericht.

```bash
cargo check --all-targets
cargo test
cargo test --release --test perf_50k -- --nocapture     # zeigt die gemessene Zeit, < 100 ms
cargo build
python3 <skill-dir>/scripts/lsp_smoke_test.py --mode log --server target/debug/log-lsp
```

Das Skript (Python 3, nur Standardbibliothek) legt einen Android-Workspace mit
`app/src/main/java/com/example/MainActivity.kt` an und prüft über stdio:

1. `initialize` antwortet, `textDocumentSync` gesetzt;
2. stdout enthält nur korrekt geframte JSON-RPC-Nachrichten;
3. `didOpen` eines Logs mit Crash, Tombstone und Gradle-Fehler → `publishDiagnostics` mit ≥ 1 Diagnose;
4. `didOpen` eines Logs mit 60 000 Zeilen und 400 Crash-Blöcken mit je eigenem App-Frame (Aggregation greift
   also nicht) → ≤ 250 Diagnosen, Antwort in < 5 s;
5. `documentSymbol` → ≥ 1 Symbol (abschaltbar: `--skip-symbols`);
6. `definition` auf `(MainActivity.kt:42)` → `MainActivity.kt`, Zeile 41 (abschaltbar: `--skip-navigation`);
7. `shutdown` + `exit` → Exit-Code 0.

Optionen: `--timeout <s>`, `--verbose`, `--skip-symbols`, `--skip-navigation` (nur für frühe Ausbaustufen).

## 8. Checkliste

- [ ] Kein `tree-sitter`/`rowan`/Parser-Generator in `Cargo.toml`; `memchr` + `aho-corasick` im Indexer genutzt
- [ ] `grep -rnE "println!|print!|dbg!" src/` leer; Logging-Writer `stderr`
- [ ] kein `lines().collect()`/`String` pro Zeile im Index
- [ ] Diagnosen ≤ 250, Debounce aktiv, veraltete Läufe verworfen
- [ ] `semantic_tokens_range` implementiert, `full` nicht ungedrosselt
- [ ] Stack-Frame-Zeilen 0-basiert gemeldet
- [ ] Perf-Test (Release) < 100 ms, Smoke-Test grün
