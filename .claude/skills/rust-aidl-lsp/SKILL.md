---
name: rust-aidl-lsp
description: 'Leitfaden zum Bauen, Erweitern und Debuggen eines Language Servers (LSP) für Android-AIDL (.aidl) in Rust: tower-lsp-server/tokio/dashmap/ropey, fehlertoleranter logos+rowan-Parser, Syntax- und Binder-Diagnosen (in/out/inout, oneway, parcelable, union, Transaktions-IDs, @nullable/@Backing/@VintfStability), Quick-Fixes, Go-to-Definition mit Import-Auflösung über Gradle src/*/aidl oder Android.bp, Pflicht-Smoke-Test über stdio. Verwenden, sobald es um Editor- oder LSP-Unterstützung für .aidl in Rust geht – Parser, Linter, Diagnosen, Code-Actions, Inlay-Hints, Navigation, Workspace-Index, Migration von tower-lsp, hängende stdio-Verbindung –, auch wenn „LSP“ nicht wörtlich fällt. Nicht für: AIDL-Services/-Clients in Kotlin/Java, HIDL→AIDL-Migration ohne Editor-Tooling, Smali/Dalvik, .properties, Logcat/.log, Sprachserver für andere Sprachen.'
---

# AIDL-Language-Server in Rust

Ziel ist ein Server, den ein Editor (z. B. CodeForgeMobile über `lsp-client`) per stdio startet und der auch bei
halbfertigem Code stabil Diagnosen, Quick-Fixes und Navigation liefert. Die Sprachregeln stehen in
`references/aidl-spec-and-resolution.md` – **vor jeder semantischen Prüfung oder Import-Auflösung lesen**, denn
die Regeln (welche Typen Richtungs-Tags brauchen, was `oneway` verbietet, wie IDs gezählt werden) sind die
häufigste Fehlerquelle.

## 1. Crate-Stack (fest vorgegeben)

| Zweck | Crate | Warum |
|---|---|---|
| LSP-Protokoll | `tower-lsp-server = "0.23"` | Community-Fork, aktiv gepflegt; Trait nutzt natives `async fn` (Rust ≥ 1.85), Typen kommen aus `tower_lsp_server::ls_types` |
| Runtime | `tokio` (`rt-multi-thread`, `macros`, `io-std`, `fs`, `sync`, `time`) | Pflicht für den stdio-Transport |
| Dokument-Store | `dashmap = "6"` | lock-freier Zugriff aus parallelen Handlern ohne `Mutex` um den ganzen Server |
| Text | `ropey = "1.6"` | inkrementelle Änderungen (`didChange` mit Ranges) und Zeile/Spalte ↔ Offset in O(log n) |
| Lexer | `logos = "0.16"` | schneller Token-Strom inkl. Fehler-Token statt Abbruch |
| Syntaxbaum | `rowan = "0.16"` | verlustfreier CST: jeder Byte bleibt im Baum, Fehlerknoten statt Panik → Diagnosen auch bei kaputtem Code |
| Logging | `tracing` + `tracing-subscriber` (Writer `std::io::stderr`) | stdout gehört exklusiv dem JSON-RPC-Stream |

Verboten – mit Begründung, damit du nicht „aus Versehen“ zurückfällst:

- **`tower-lsp`** (Original-Crate): unmaintained, braucht `#[async_trait]`, `lsp-types`-Uri inkompatibel. Ebenso
  **`#[async_trait]`** im eigenen Code – der Trait von `tower-lsp-server` ist nativ async; das Makro kompiliert
  dort nicht bzw. verdeckt Fehler.
- **`lalrpop`** / andere LR-Generatoren: brechen beim ersten Syntaxfehler ab oder liefern keinen verlustfreien Baum.
- **`aidl-parser`**: nicht fehlertolerant, eigener AST statt CST, keine Positionsgenauigkeit für Quick-Fixes.
- **`println!`/`print!`/`dbg!`** und jedes Schreiben auf stdout: ein einziges Byte außerhalb des
  `Content-Length`-Framings zerstört die Verbindung zum Client. Diagnose-Ausgaben nur über `tracing` (stderr) oder
  `client.log_message`.

Prüfe aktuelle Versionen mit `cargo search <crate>`; nimm die neueste **stabile** Version (keine `-rc`/`-beta`/
`-alpha`), mindestens die oben genannten.

```toml
[package]
name = "aidl-lsp"
edition = "2024"
rust-version = "1.85"

[dependencies]
tower-lsp-server = "0.23"
tokio = { version = "1", features = ["rt-multi-thread", "macros", "io-std", "fs", "sync", "time"] }
dashmap = "6"
ropey = "1.6"
logos = "0.16"
rowan = "0.16"
tracing = "0.1"
tracing-subscriber = { version = "0.3", features = ["env-filter"] }
walkdir = "2"          # Workspace-Scan
```

## 2. Architektur

```
src/
  main.rs          stdio-Start, Logging auf stderr
  server.rs        Backend: impl LanguageServer (dünn – delegiert)
  document.rs      Document { rope, version, parse: Parse } ; DashMap<Uri, Document>
  lexer.rs         logos-Token → SyntaxKind
  syntax.rs        SyntaxKind (#[repr(u16)]), rowan::Language-Impl, Typ-Aliase
  parser.rs        rekursiver Abstieg mit GreenNodeBuilder, Fehler-Recovery
  ast.rs           typisierte Sichten auf den CST (Interface, Method, Param, Parcelable, …)
  check/           semantische Regeln, je Regel eine Funktion → Vec<Diag>
  diag.rs        Diag { range: TextRange, code: &'static str, msg, fix: Option<Fix> }
  index.rs         Workspace-Index: qualifizierter Name → (Uri, TextRange)
  resolve.rs       Quellwurzeln finden (Gradle/Android.bp), Import → Datei
  line_index.rs    TextSize ↔ ls_types::Position (UTF-16!)
tests/             Parser-, Check- und Resolver-Tests mit Fixtures
```

Leitideen:

- **Server bleibt dünn.** Alles außer Protokoll-Glue ist reine Funktion (`parse(&str) -> Parse`,
  `check(&Parse, &Index) -> Vec<Diag>`). Dadurch sind Regeln ohne LSP-Roundtrip testbar.
- **Parse-Ergebnis = GreenNode + Fehlerliste.** Der Parser bricht nie ab: unbekannte Token landen in einem
  `ERROR`-Knoten, danach synchronisiert er an `;`, `}` oder dem nächsten Schlüsselwort
  (`interface|parcelable|union|enum|import|package|oneway`).
- **Positionen in UTF-16.** LSP zählt Spalten standardmäßig in UTF-16-Code-Units; `ropey` liefert
  `char_to_utf16_cu`. Wer Bytes als Spalten meldet, verschiebt Diagnosen hinter Umlauten/Emoji in Kommentaren.
- **Dokumente aus dem Editor haben Vorrang** vor Dateien auf der Platte (ungespeicherte Änderungen).

### main.rs

```rust
use tower_lsp_server::{LspService, Server};

mod server;

#[tokio::main]
async fn main() {
    tracing_subscriber::fmt()
        .with_writer(std::io::stderr)      // nie stdout
        .with_ansi(false)
        .with_env_filter(tracing_subscriber::EnvFilter::from_default_env())
        .init();

    let (service, socket) = LspService::new(server::Backend::new);
    Server::new(tokio::io::stdin(), tokio::io::stdout(), socket)
        .serve(service)
        .await;
}
```

### server.rs (Gerüst)

```rust
use dashmap::DashMap;
use tower_lsp_server::jsonrpc::Result;
use tower_lsp_server::ls_types::*;
use tower_lsp_server::{Client, LanguageServer};

pub struct Backend {
    client: Client,
    docs: DashMap<Uri, crate::document::Document>,
    index: crate::index::WorkspaceIndex,      // intern DashMap
}

impl Backend {
    pub fn new(client: Client) -> Self {
        Self { client, docs: DashMap::new(), index: Default::default() }
    }

    async fn publish(&self, uri: Uri) {
        // Diagnosen berechnen, OHNE den DashMap-Guard über ein .await zu halten
        let (diags, version) = match self.docs.get(&uri) {
            Some(doc) => (doc.diagnostics(&self.index), Some(doc.version)),
            None => return,
        };
        self.client.publish_diagnostics(uri, diags, version).await;
    }
}

impl LanguageServer for Backend {           // kein #[async_trait]
    async fn initialize(&self, params: InitializeParams) -> Result<InitializeResult> {
        if let Some(folders) = params.workspace_folders {
            for f in folders { self.index.add_root(&f.uri); }
        }
        Ok(InitializeResult {
            capabilities: ServerCapabilities {
                text_document_sync: Some(TextDocumentSyncCapability::Kind(TextDocumentSyncKind::INCREMENTAL)),
                definition_provider: Some(OneOf::Left(true)),
                code_action_provider: Some(CodeActionProviderCapability::Simple(true)),
                ..Default::default()
            },
            server_info: Some(ServerInfo { name: "aidl-lsp".into(), version: Some(env!("CARGO_PKG_VERSION").into()) }),
            ..Default::default()
        })
    }

    async fn shutdown(&self) -> Result<()> { Ok(()) }

    async fn did_open(&self, p: DidOpenTextDocumentParams) {
        let uri = p.text_document.uri;
        self.docs.insert(uri.clone(), crate::document::Document::new(&p.text_document.text, p.text_document.version));
        self.publish(uri).await;
    }

    async fn did_change(&self, p: DidChangeTextDocumentParams) {
        let uri = p.text_document.uri;
        if let Some(mut doc) = self.docs.get_mut(&uri) {
            for change in p.content_changes { doc.apply(change); }   // Range → rope.remove/insert, sonst Volltext
            doc.version = p.text_document.version;
            doc.reparse();
        }                                                           // Guard hier droppen
        self.publish(uri).await;
    }

    async fn did_close(&self, p: DidCloseTextDocumentParams) {
        self.docs.remove(&p.text_document.uri);
        self.client.publish_diagnostics(p.text_document.uri, vec![], None).await;
    }
}
```

Wichtig: `DashMap`-Guards (`get`, `get_mut`) nie über ein `.await` halten – das blockiert den Shard und führt bei
parallelen Requests zu Deadlocks.

**Falle von `tower-lsp-server` 0.23 (beobachtet):** Ein nicht dekodierbarer Frame beendet den Server still mit
Exit-Code 0 und nur einer `ERROR`-Zeile auf stderr (`failed to decode message`). Gilt für kaputtes JSON, laut
Quellcode auch für gültiges JSON ohne JSON-RPC-Form und `Content-Type` ohne `charset=utf-8`. Soll der Server das
überleben, einen kleinen Eingangsfilter vor `Server::new` schalten (Frames lesen, prüfen, ungültige verwerfen und
auf stderr melden, den Rest weiterreichen) und mit einem Protokolltest absichern.

## 3. Lexer und CST

- `SyntaxKind` als `#[repr(u16)]`-Enum mit Token (`IDENT`, `INT_LIT`, `STRING_LIT`, `L_BRACE`, …, `WHITESPACE`,
  `COMMENT`, `ERROR`) und Knoten (`SOURCE_FILE`, `PACKAGE_DECL`, `IMPORT_DECL`, `INTERFACE_DECL`, `METHOD`,
  `PARAM_LIST`, `PARAM`, `DIRECTION`, `TYPE`, `TYPE_ARGS`, `ANNOTATION`, `PARCELABLE_DECL`, `UNION_DECL`,
  `ENUM_DECL`, `FIELD`, `CONST_DECL`, `ERROR_NODE`).
- logos: Kommentare (`//…`, `/* … */`) und Whitespace als echte Trivia-Token behalten (verlustfrei!).
  `#[logos(error = …)]`-Fehler werden zu `ERROR`-Token, nicht zu `panic!`/`unwrap`.
- Schlüsselwörter: `package import interface oneway parcelable union enum const in out inout void` sowie
  `cpp_header`/`ndk_header`/`rust_type` (nur in unstrukturierten Parcelables).
- Generics (`List<Foo>`, `Map<String, Bar>`) und Arrays (`int[]`, `Foo[]`, `byte[16]` bei `@FixedSize`) im
  `TYPE`-Knoten abbilden – die Semantik braucht den Basistyp.
- Test-Pflicht: Roundtrip `parse(src).syntax().to_string() == src` für jede Fixture, auch für kaputte.

## 4. Diagnosen

Zwei Quellen, im selben `publishDiagnostics`:

1. **Syntax** (Parser-Fehlerliste): „`;` erwartet“, „unerwartetes Token“, nicht geschlossene `{`.
2. **Semantik** (`check/`): jede Regel als eigene Funktion mit stabilem `code` (z. B. `aidl::missing-direction`),
   damit Quick-Fixes und Tests sich darauf beziehen können.

Mindestumfang der semantischen Regeln (Details und Begründungen in der Referenz):

| Code | Regel |
|---|---|
| `missing-direction` | Nicht-primitive Parameter (Parcelable, Arrays, `List`, `Map`, …) ohne `in`/`out`/`inout` → Fehler |
| `invalid-direction` | `out`/`inout` auf Primitiven, `String`, `CharSequence`, Interfaces, `IBinder` → Fehler |
| `oneway-return` | `oneway`-Methode (oder Methode in `oneway interface`) mit Rückgabetyp ≠ `void` → Fehler |
| `oneway-out-param` | `out`/`inout`-Parameter in `oneway`-Methode → Fehler |
| `duplicate-method` / `duplicate-id` | Methodenname oder Transaktions-ID doppelt |
| `mixed-ids` | nur manche Methoden mit `= N` → Fehler (alle oder keine) |
| `unresolved-import` / `unknown-type` | Import nicht auflösbar / Typ weder eingebaut, importiert noch im selben Paket |
| `package-path-mismatch` | `package` passt nicht zum Pfad unter der Quellwurzel |
| `nullable-primitive` | `@nullable` auf Primitiven |
| `backing-type` | `@Backing(type=…)` fehlt/ungültig oder Enumerator passt nicht in den Typ |
| `vintf-stability` | `@VintfStability`-Typ nutzt Typen ohne `@VintfStability` |
| `empty-union` | `union` ohne Felder |

Schweregrad: Regelverstöße, die der echte `aidl`-Compiler ablehnt, sind `Error`; Stilhinweise (`Warning`) nur
dort, wo die Referenz das sagt.

## 5. Quick-Fixes (`textDocument/codeAction`)

- Jede `Diag` mit Fix wird bei `didOpen/didChange` berechnet; `code_action` filtert nach `params.range` und
  `params.context.diagnostics` (über `code` abgleichen, nicht über den Text).
- Fixes als `CodeAction { kind: Some(CodeActionKind::QUICKFIX), diagnostics: Some(vec![d]), edit: Some(WorkspaceEdit { changes: … }), is_preferred, .. }`.
- Typische Fixes: `missing-direction` → `in ` vor dem Typ einfügen (preferred); `invalid-direction` → Tag
  entfernen; `oneway-return` → Rückgabetyp durch `void` ersetzen **oder** `oneway` entfernen (zwei Aktionen);
  `unresolved-import` → Import mit gefundenem qualifizierten Namen ersetzen/ergänzen.
- Edits aus CST-Ranges bauen (Token-genau), nie per Textsuche.

## 6. Workspace-Index und Go-to-Definition

1. In `initialize` Wurzeln sammeln (`workspace_folders`, sonst `root_uri`). Quellwurzeln bestimmen wie in der
   Referenz beschrieben: Gradle `**/src/<sourceSet>/aidl`, AOSP `Android.bp` (`aidl_interface.local_include_dir`,
   `srcs`, `aidl.local_include_dirs`/`include_dirs`), Fallback: aus `package` rückwärts abgeleitete Wurzel jeder
   gefundenen `.aidl`.
2. Scan (`walkdir`) in `tokio::task::spawn_blocking`, nicht im Request-Pfad. Index: qualifizierter Name
   (`com.example.Bar`) → `(Uri, TextRange des Namens)`; bei `didOpen/didChange/didSave` die Einträge des
   Dokuments ersetzen; `workspace/didChangeWatchedFiles` registrieren.
3. Auflösung eines Bezeichners: (a) qualifizierter Name im Import, (b) einfacher Name → passender Import →
   Index, (c) gleiches Paket, (d) verschachtelte Typen `Outer.Inner`, (e) eingebaute Typen → keine Definition.
4. `goto_definition` liefert `GotoDefinitionResponse::Scalar(Location { uri, range })`; Uri immer über
   `Uri::from_file_path` bilden, damit sie zum Client-Format passt.

## 7. Tests

- Unit: Lexer-Token, Parser-Roundtrip, je Regel ≥ 1 positiver und 1 negativer Fall, Quick-Fix-Anwendung
  (Edit anwenden → Regel feuert nicht mehr), Resolver gegen Fixture-Bäume (`tests/fixtures/gradle/app/src/main/aidl/…`,
  `tests/fixtures/aosp/Android.bp`).
- Integration: `tower_lsp_server::LspService` direkt im Test aufrufen oder den Binary über das Smoke-Skript.
- Fehlertoleranz: Fuzz-artige Tests mit abgeschnittenen Dateien (jedes Präfix einer Fixture) – kein Panic.

## 8. Verifikation (Pflicht, in dieser Reihenfolge)

Eine Aufgabe gilt erst als fertig, wenn alle drei Schritte mit Exit-Code 0 durchlaufen; sonst Fehler beheben und
wiederholen. Ergebnisse (letzte Zeilen der Ausgabe) im Abschlussbericht nennen.

```bash
cargo check --all-targets
cargo test
cargo build
python3 <skill-dir>/scripts/lsp_smoke_test.py --mode aidl --server target/debug/aidl-lsp
```

Das Skript (Python 3, nur Standardbibliothek) legt einen temporären Gradle-artigen Workspace an
(`app/src/main/aidl/com/example/{IFoo,Bar}.aidl`), startet den Server über stdio und prüft:

1. `initialize` antwortet, `capabilities` enthalten `textDocumentSync` und `definitionProvider`;
2. auf stdout kommen ausschließlich korrekt geframte JSON-RPC-Nachrichten (fängt `println!` ab);
3. `didOpen` einer fehlerhaften Datei → `publishDiagnostics` mit ≥ 1 Diagnose (oneway + Rückgabewert, fehlende
   Richtung);
4. `textDocument/definition` auf den Import `com.example.Bar` → Location in `Bar.aidl`;
5. `shutdown` + `exit` → Prozess endet mit Code 0.

Optionen: `--skip-definition` (nur in frühen Ausbaustufen ohne Navigation), `--timeout <s>`, `--verbose`
(zeigt den Nachrichtenverkehr und stderr des Servers). Kein `cargo` verfügbar? Dann installieren
(`rustup`/Paketmanager) statt den Schritt auszulassen; wenn das unmöglich ist, ausdrücklich melden.

## 9. Checkliste vor dem Abschluss

- [ ] `Cargo.toml`: `tower-lsp-server`, kein `tower-lsp`, kein `lalrpop`, kein `aidl-parser`, kein `async-trait`
- [ ] `grep -rn "println!\|print!\|dbg!" src/` leer; Logging-Writer = `stderr`
- [ ] Imports aus `tower_lsp_server::ls_types::*`, nicht aus `lsp_types`
- [ ] Kein `unwrap()`/`expect()` auf Eingabedaten im Request-Pfad
- [ ] Keine DashMap-Guards über `.await`
- [ ] Positionen in UTF-16
- [ ] `cargo check`, `cargo test`, Smoke-Test grün
