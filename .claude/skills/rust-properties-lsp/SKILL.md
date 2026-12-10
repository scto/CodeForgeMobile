---
name: rust-properties-lsp
description: 'Leitfaden zum Bauen, Erweitern und Debuggen eines Language Servers (LSP) in Rust für Java-/Android-.properties-Dateien (gradle.properties, local.properties, gradle-wrapper.properties, keystore.properties, I18n-Bundles): tower-lsp-server/tokio/dashmap/ropey, verlustfreier Zeilen- und Fortsetzungs-CST (rowan) statt split(''=''), exakte java.util.Properties-Semantik (Trenner =/:/Leerraum, ungerade Backslash-Fortsetzung, \uXXXX, Duplikat-Keys), Dateiprofile mit Schema-Prüfung, Completion, Hover, Quick-Fixes (Windows-Pfad in sdk.dir, ndk.dir, veraltete AGP-8/9-Flags) und Pflicht-Smoke-Test über stdio. Verwenden, sobald es um Editor- oder LSP-Unterstützung für .properties in Rust geht – Parser, Linter, Diagnosen, Autocomplete, Code-Actions, Schema für gradle.properties –, auch wenn „LSP“ nicht wörtlich fällt. Nicht für: .aidl, .smali, .log/Logcat, TOML (libs.versions.toml), YAML/JSON, reines Lesen von Properties in Java/Kotlin-Apps, Sprachserver für andere Formate.'
---

# Properties-Language-Server in Rust

Ziel: ein Server, den ein Editor (z. B. CodeForgeMobile über `lsp-client`) per stdio startet und der für
`.properties`-Dateien exakt so parst wie `java.util.Properties.load` – auch bei halbfertigem Text – und für die
Android-/Gradle-Dateien dateispezifische Prüfungen, Completion und Quick-Fixes liefert.

Die Kantenfälle der Syntax und die vier Android-Dateiprofile stehen in
`references/android-properties-schemas.md`. **Vor Parser-, Diagnose- oder Schema-Arbeit lesen.** Fast jeder Bug
in Properties-Tools entsteht, weil jemand annimmt, `=` trenne immer, `#` leite überall einen Kommentar ein oder
ein Backslash am Zeilenende verlängere immer die Zeile – alle drei Annahmen sind falsch.

## 1. Crate-Stack (fest vorgegeben)

| Zweck | Crate | Warum |
|---|---|---|
| LSP | `tower-lsp-server = "0.23"` | aktiv gepflegter Fork; natives `async fn` im Trait, Typen aus `tower_lsp_server::ls_types` |
| Runtime | `tokio` (`rt-multi-thread`, `macros`, `io-std`, `sync`, `time`) | stdio-Transport |
| Dokumente | `dashmap = "6"` | parallele Handler ohne globales Lock |
| Text | `ropey = "1.6"` (Features `simd`, `cr_lines`, ohne Default-Features) | inkrementelle Edits; Offset ↔ UTF-16-Position über `char_to_utf16_cu`; nur `\n`, `\r\n`, `\r` als Zeilenende – wie Java und LSP |
| Syntaxbaum | `rowan = "0.17"` (eigener Zeilen-Lexer) | verlustfreier CST, jede Zeile/Fortsetzung bleibt erhalten |
| Alternative | `tree-sitter-properties` | erlaubt, wenn gewünscht; Escape-Dekodierung und Fortsetzungsregeln trotzdem selbst prüfen (Tests aus der Referenz) |
| Logging | `tracing` + `tracing-subscriber` mit Writer `std::io::stderr` | stdout gehört dem JSON-RPC-Stream |

Verboten, mit Grund:

- **`split('=')`, `split_once('=')`, `lines()` + `trim()` als Parser**: falsche Keys bei `a\=b=c`, `key:value`,
  `key value`; zerreißt Fortsetzungszeilen; verliert Positionen. Ein Properties-Parser ist ein Zustandsautomat
  über Zeichen (siehe Referenz §1).
- **`tower-lsp`** und **`#[async_trait]`**: veraltet bzw. unnötig; `tower-lsp-server` nutzt natives `async fn`.
- **`println!`/`print!`/`dbg!`** und jedes andere Schreiben auf stdout: zerstört das `Content-Length`-Framing.
  Ausgaben nur über `tracing` (stderr) oder `client.log_message`.
- Fertige Properties-Crates (`java-properties` u. a.) als Parser: dekodieren nur, liefern keine Ranges und brechen
  bei Fehlern ab. Für Tests als Vergleichsorakel sind sie erlaubt.

Versionen mit `cargo search` prüfen und die neueste **stabile** nehmen (keine `-rc/-beta/-alpha`).

```toml
[package]
name = "properties-lsp"
edition = "2024"
rust-version = "1.85"

[dependencies]
tower-lsp-server = "0.23"
tokio = { version = "1", features = ["rt-multi-thread", "macros", "io-std", "sync", "time"] }
dashmap = "6"
ropey = { version = "1.6", default-features = false, features = ["simd", "cr_lines"] }
rowan = "0.17"
tracing = "0.1"
tracing-subscriber = { version = "0.3", features = ["env-filter"] }
```

## 2. Architektur

```
src/
  main.rs         stdio-Start, Logging auf stderr
  server.rs       impl LanguageServer (dünn)
  document.rs     Document { rope, version, parse, profile }
  lexer.rs        Zeichen-Automat: logische Zeilen, Key/Separator/Value-Spannen, Escapes
  syntax.rs       SyntaxKind + rowan::Language
  parser.rs       CST: FILE > (ENTRY | COMMENT | BLANK)*, ENTRY > KEY SEP? VALUE, VALUE enthält CONTINUATION
  decode.rs       Escape-Dekodierung (Key/Value) mit Fehlerliste und Mapping dekodiert ↔ Quelle
  check/          syntax.rs (Escapes), duplicates.rs, schema.rs (Profile), i18n.rs
  schema/         gradle.rs, local.rs, wrapper.rs, keystore.rs – Tabellen mit Key, Typ, Doku, Status
  features/       completion.rs, hover.rs, code_action.rs, symbols.rs
  line_index.rs   Byte-Offset ↔ Position (UTF-16)
tests/            Parser-Fälle aus der Referenz, Profile, LSP-Roundtrip
```

Leitideen:

- **Logische vs. physische Zeilen.** Ein Eintrag kann über mehrere physische Zeilen laufen. Der CST hält jede
  physische Zeile (`CONTINUATION`-Knoten inkl. Backslash und Zeilenumbruch), die Semantik arbeitet auf dem
  dekodierten Key/Value – mit einer Offset-Tabelle zurück in die Quelle, damit Diagnosen genau auf `\u12G4`
  oder den doppelten Key zeigen.
- **Kein Abbruch.** Fehlerhafte Escapes werden gemeldet und wie Java-Verhalten behandelt soweit sinnvoll; der
  Parser liefert immer einen vollständigen Baum (Roundtrip `tree.to_string() == source`).
- **Profil pro Datei** aus dem Dateinamen (`gradle.properties`, `local.properties`,
  `gradle/wrapper/gradle-wrapper.properties`, `keystore.properties`/`*signing*.properties`), sonst „generisch“
  bzw. „I18n-Bundle“ (`*_xx.properties`/`*_xx_YY.properties` mit Basisdatei daneben).
- **Positionen in UTF-16** (LSP-Standard). Properties-Dateien enthalten oft Umlaute, `\u`-Escapes und Emoji in
  I18n-Texten – Byte-Spalten wären falsch. Wenn der Client `positionEncodings: ["utf-8"]` anbietet, darf der
  Server UTF-8 aushandeln; Standard bleibt UTF-16.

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
    Server::new(tokio::io::stdin(), tokio::io::stdout(), socket).serve(service).await;
}
```

### server.rs (Gerüst)

```rust
use dashmap::DashMap;
use tower_lsp_server::jsonrpc::Result;
use tower_lsp_server::ls_types::*;
use tower_lsp_server::{Client, LanguageServer};

pub struct Backend { client: Client, docs: DashMap<Uri, crate::document::Document> }

impl Backend {
    pub fn new(client: Client) -> Self { Self { client, docs: DashMap::new() } }

    async fn publish(&self, uri: Uri) {
        let (diags, version) = match self.docs.get(&uri) {           // Guard endet vor dem .await
            Some(doc) => (doc.diagnostics(&uri), Some(doc.version)),
            None => return,
        };
        self.client.publish_diagnostics(uri, diags, version).await;
    }
}

impl LanguageServer for Backend {                                   // kein #[async_trait]
    async fn initialize(&self, _: InitializeParams) -> Result<InitializeResult> {
        Ok(InitializeResult {
            capabilities: ServerCapabilities {
                text_document_sync: Some(TextDocumentSyncCapability::Kind(TextDocumentSyncKind::INCREMENTAL)),
                completion_provider: Some(CompletionOptions {
                    trigger_characters: Some(vec![".".into(), "=".into()]),
                    ..Default::default()
                }),
                hover_provider: Some(HoverProviderCapability::Simple(true)),
                code_action_provider: Some(CodeActionProviderCapability::Simple(true)),
                document_symbol_provider: Some(OneOf::Left(true)),
                ..Default::default()
            },
            server_info: Some(ServerInfo { name: "properties-lsp".into(), version: Some(env!("CARGO_PKG_VERSION").into()) }),
            ..Default::default()
        })
    }
    async fn shutdown(&self) -> Result<()> { Ok(()) }
    // did_open / did_change (Ranges → rope.remove/insert, sonst Volltext; danach reparse) / did_close (leere Diagnosen)
    // completion / hover / code_action / document_symbol delegieren an features/*
}
```

`DashMap`-Guards nie über ein `.await` halten (Deadlock-Gefahr bei parallelen Requests).

**Falle von `tower-lsp-server` 0.23 (beobachtet):** Ein nicht dekodierbarer Frame beendet den Server still mit
Exit-Code 0 und nur einer `ERROR`-Zeile auf stderr (`failed to decode message`). Gilt für kaputtes JSON, laut
Quellcode auch für gültiges JSON ohne JSON-RPC-Form und `Content-Type` ohne `charset=utf-8`. Soll der Server das
überleben, einen kleinen Eingangsfilter vor `Server::new` schalten (Frames lesen, prüfen, ungültige verwerfen und
auf stderr melden, den Rest weiterreichen) und mit einem Protokolltest absichern.

## 3. Diagnosen

Jede Regel hat einen stabilen `code` (für Quick-Fixes und Tests) und `source: "properties"`.

| Code | Schwere | Regel (Details in der Referenz) |
|---|---|---|
| `malformed-unicode-escape` | Error | `\u` ohne genau 4 Hex-Ziffern (`\u12G4`, `\u12` am Zeilenende) – Java wirft hier `IllegalArgumentException` |
| `duplicate-key` | Warning | dekodierter Key doppelt; `relatedInformation` → Erstdefinition; „letzte gewinnt“ in der Nachricht |
| `dangling-continuation` | Warning | Fortsetzung am Dateiende bzw. in eine Leer-/Kommentarzeile hinein (meist versehentlich) |
| `useless-escape` | Hint | `\x` mit unbekanntem Zeichen: Backslash wird verworfen (`C:\Users` → `C:Users`) |
| `non-latin1` | Hint | Nicht-ASCII in Dateien, die per `Properties.load(InputStream)` (ISO-8859-1) gelesen werden → Quick-Fix `\uXXXX` |
| `unknown-key` | Information/Warning | Key nicht im Profil (nur bei Profilen mit geschlossener Key-Menge) |
| `invalid-value` | Error | Typ/Enum passt nicht (`org.gradle.parallel=yes`, `org.gradle.workers.max=-1`) |
| `deprecated-key` / `removed-key` | Warning (Tag `DEPRECATED`) / Error | veraltete oder entfernte Flags (AGP 8/9, Gradle), `ndk.dir` |
| `unescaped-windows-path` | Error | `sdk.dir`/Pfad-Keys mit einfachen Backslashes |
| `missing-key` | Warning | Pflicht-Keys fehlen (`distributionUrl`, `sdk.dir` nur Hinweis) |
| `i18n-missing-key` / `i18n-extra-key` | Information | Locale-Bundle weicht von der Basisdatei ab |

Veraltete Keys bekommen `tags: Some(vec![DiagnosticTag::DEPRECATED])`, damit Editoren sie durchstreichen.

## 4. Completion, Hover, Symbole

- **Key-Completion** aus dem Profil-Schema, gefiltert nach dem bereits getippten Präfix (`org.gradle.`,
  `android.`, `kotlin.`). `CompletionItem { label, kind: PROPERTY, detail: Typ + Default, documentation, insert_text: "key=", tags: DEPRECATED bei veralteten, sort_text }`.
  Veraltete Keys nur anzeigen, wenn das Präfix eindeutig passt, und durchgestrichen.
- **Value-Completion** nach `=`/`:` je Typ: `bool` → `true`/`false`; Enum → Werte; `jvmargs` → gängige
  Optionen (`-Xmx`, `-XX:MaxMetaspaceSize=`, `-Dfile.encoding=UTF-8`); Pfad → keine Vorschläge.
- **Hover**: Doku, Typ, Default, Status (z. B. „seit AGP 9.0 Standard `true`“) und der **dekodierte** Wert
  (zeigt, was Java wirklich liest – wichtig bei Escapes und Fortsetzungen).
- **documentSymbol**: ein Symbol je Eintrag (`SymbolKind::PROPERTY`), Range über alle physischen Zeilen.

## 5. Quick-Fixes (`textDocument/codeAction`)

Fixes werden mit den Diagnosen berechnet; `code_action` filtert über `code` + Range. Immer
`CodeActionKind::QUICKFIX`, eine bevorzugte Aktion (`is_preferred`), Edits Token-genau aus dem CST.

| Diagnose | Fix |
|---|---|
| `unescaped-windows-path` | `C:\Users\me\Sdk` → `C\:\\Users\\me\\Sdk` (preferred) oder in `/` umschreiben |
| `malformed-unicode-escape` | Backslash verdoppeln (`\\u12G4`) |
| `duplicate-key` | spätere Zeile entfernen / frühere entfernen |
| `deprecated-key` / `removed-key` | Zeile entfernen; wenn Ersatz existiert: Key ersetzen (z. B. `org.gradle.unsafe.configuration-cache` → `org.gradle.configuration-cache`) |
| `ndk.dir` | Zeile entfernen + Hinweis auf `android.ndkVersion`/`ndkPath` in `build.gradle(.kts)` |
| `non-latin1` | Zeichen in `\uXXXX` umwandeln (Surrogatpaare als zwei Escapes) |
| `invalid-value` (bool) | auf `true`/`false` setzen |

## 6. Tests

- **Parser-Tabelle** aus Referenz §1: jeder Fall als `(quelle, erwartete Paare, erwartete Diagnosen)`; zusätzlich
  Roundtrip und „jedes Präfix parst ohne Panic“.
- **Dekodierung gegen Java-Semantik**: `a\=b=c` → (`a=b`, `c`); `key\ with\ space = v`; Fortsetzung mit
  führenden Leerzeichen der Folgezeile; gerade Backslash-Zahl am Zeilenende ist keine Fortsetzung.
- **Profile**: je Profil gültige Datei ohne Diagnose, je Regel ein Fehlerfall, Quick-Fix anwenden → Diagnose weg.
- **UTF-16**: Diagnose hinter Umlaut/Emoji an richtiger Spalte.
- **LSP-Roundtrip**: Binary über stdio oder `LspService` im Test.

## 7. Verifikation (Pflicht, in dieser Reihenfolge)

Fertig ist eine Aufgabe erst, wenn alle Schritte mit Exit-Code 0 enden; sonst beheben und wiederholen. Die letzten
Ausgabezeilen gehören in den Abschlussbericht.

```bash
cargo check --all-targets
cargo test
cargo build
python3 <skill-dir>/scripts/lsp_smoke_test.py --mode properties --server target/debug/properties-lsp
```

Das Skript (Python 3, nur Standardbibliothek) legt einen temporären Android-Workspace an und prüft über stdio:

1. `initialize` antwortet, `textDocumentSync` gesetzt;
2. stdout enthält nur korrekt geframte JSON-RPC-Nachrichten (fängt `println!` ab);
3. `didOpen` einer fehlerhaften `gradle.properties` (`\u12G4`, doppelter Key, entferntes AGP-Flag) →
   `publishDiagnostics` mit ≥ 1 Diagnose, alle Ranges innerhalb des Dokuments;
4. `didOpen` einer `local.properties` mit `sdk.dir=C:\Users\…` → ≥ 1 Diagnose;
5. `textDocument/completion` hinter `org.gradle.` → enthält `org.gradle.jvmargs` (abschaltbar mit
   `--skip-completion`, nur für frühe Ausbaustufen ohne Completion);
6. `shutdown` + `exit` → Exit-Code 0.

Optionen: `--timeout <s>`, `--verbose`, `--skip-completion`. Fehlt `cargo`, installieren statt den Schritt
auszulassen; ist das unmöglich, ausdrücklich melden.

## 8. Checkliste

- [ ] `Cargo.toml`: `tower-lsp-server`, `ropey`, `rowan` (oder `tree-sitter-properties`); kein `tower-lsp`, kein `async-trait`
- [ ] `grep -rnE "println!|print!|dbg!" src/` leer; Logging-Writer `stderr`
- [ ] kein `split('=')`/`split_once('=')`/`splitn(2, '=')` auf Rohzeilen
- [ ] Imports aus `tower_lsp_server::ls_types::*`
- [ ] alle Fälle aus Referenz §1 als Tests vorhanden und grün
- [ ] keine DashMap-Guards über `.await`, keine `unwrap()` auf Eingabedaten
- [ ] `cargo check`, `cargo test`, Smoke-Test grün
