---
name: rust-smali-lsp
description: 'Leitfaden zum Bauen, Erweitern und Debuggen eines fehlertoleranten, statisch prüfenden Language Servers (LSP) in Rust für Android-Dalvik-Smali (.smali): tower-lsp-server/tokio/dashmap/ropey, Pure-Rust-CST mit logos + rowan (C-frei, cross-kompilierbar) oder tree-sitter-smali 1.0.0 nur mit tree-sitter ~0.20.10, Methoden-/Direktiven-Parser, Register-Prüfung (.registers/.locals, pK = v(L+K), implizites p0/this, Wide-Paare J/D, 4-Bit-Registerfenster bei move/if-*/iget/iput/invoke ohne /range), Label- und .catch-Prüfung, Opcode-Validierung, Hover für Opcodes und Deskriptoren, Label-Rename, Go-to-Definition für Lcom/…;-Typen und Pflicht-Smoke-Test über stdio. Verwenden, sobald es um Editor- oder LSP-Unterstützung für .smali in Rust geht – Parser, Linter, Registerprüfung, Navigation –, auch wenn „LSP“ nicht wörtlich fällt. Nicht für: APKs mit apktool/jadx/baksmali dekompilieren oder Smali-Code von Hand patchen, .aidl, .properties, .log/Logcat, Sprachserver für andere Formate.'
---

# Smali-Language-Server in Rust

Ziel: ein Server, den ein Editor (z. B. CodeForgeMobile über `lsp-client`) per stdio startet und der für
baksmali-/apktool-Ausgabe und handgeschriebenes Smali sofort meldet, was `smali`/`d8` oder die Laufzeit-
Verifikation ablehnen würden – vor allem Registerfehler, die man beim Patchen ständig macht.

Die Dalvik-Regeln (Register-Aliasing, Parameterbreiten, Instruktionsformate mit Registerbreiten, Labels,
`.catch`, Deskriptoren) stehen in `references/smali-dalvik-spec.md`. **Vor jeder Register- oder Opcode-Prüfung
lesen** – die häufigsten Fehler in Smali-Tools sind ein falsch berechneter `p`-Index (vergessenes `this` oder
`J`/`D` als Breite 1) und eine pauschale Registergrenze statt der Grenze des jeweiligen Instruktionsformats.

## 1. Crate-Stack

| Zweck | Crate | Warum |
|---|---|---|
| LSP | `tower-lsp-server = "0.23"` | natives `async fn`, Typen aus `tower_lsp_server::ls_types` |
| Runtime | `tokio` (`rt-multi-thread`, `macros`, `io-std`, `sync`, `time`, `fs`) | stdio, Workspace-Scan |
| Dokumente | `dashmap = "6"` | parallele Handler |
| Text | `ropey = "1.6"` (`default-features = false`, `simd`, `cr_lines`) | inkrementelle Edits, UTF-16-Positionen |
| Parser (empfohlen) | `logos = "0.16"` + `rowan = "0.17"` | **100 % Rust, kein C-Compiler** → cross-kompiliert problemlos für Android (aarch64/armv7/x86_64, NDK) und Termux; verlustfreier CST mit Fehlerknoten |
| Logging | `tracing` + `tracing-subscriber` (Writer `std::io::stderr`) | stdout gehört dem JSON-RPC-Stream |

### Parser-Guardrail

- **Standard: logos + rowan.** Smali ist zeilenorientiert und einfach zu lexen; ein eigener rekursiver Abstieg
  ist schneller geschrieben als eine Grammatik angepasst. Kein `build.rs`, kein `cc`, kein NDK-Clang nötig.
- **Nur wenn ausdrücklich gewünscht: `tree-sitter-smali = "1.0.0"`.** Diese Crate hängt von
  `tree-sitter = "~0.20.10"` ab und kompiliert C über `cc`. Dann **genau** so pinnen:
  ```toml
  tree-sitter = "~0.20.10"
  tree-sitter-smali = "1.0.0"
  ```
  Eine neuere `tree-sitter`-Version (0.22+, 0.24, 0.25) ergibt zwei inkompatible `tree_sitter::Language`-Typen
  bzw. Link-Fehler (`links = "tree-sitter"`), weil `cargo` 0.20.x zusätzlich zieht. Keine anderen
  tree-sitter-Grammatik-Crates mit neuerem Kern ins selbe Binary aufnehmen. Für Cross-Builds muss dann ein
  C-Compiler für das Ziel konfiguriert sein (`CC_aarch64_linux_android=…`).
- Verboten in jedem Fall: `tower-lsp`, `#[async_trait]`, `println!`/`print!`/`dbg!` (stdout), Regex-Zeilenparser
  als einziger Parser (keine Ranges, kein Recovery).

Neueste **stabile** Versionen mit `cargo search` prüfen (keine `-rc/-beta/-alpha`).

```toml
[package]
name = "smali-lsp"
edition = "2024"
rust-version = "1.85"

[dependencies]
tower-lsp-server = "0.23"
tokio = { version = "1", features = ["rt-multi-thread", "macros", "io-std", "sync", "time", "fs"] }
dashmap = "6"
ropey = { version = "1.6", default-features = false, features = ["simd", "cr_lines"] }
logos = "0.16"
rowan = "0.17"
tracing = "0.1"
tracing-subscriber = { version = "0.3", features = ["env-filter"] }
```

## 2. Architektur

```
src/
  main.rs          stdio-Start, Logging auf stderr
  server.rs        impl LanguageServer (dünn)
  document.rs      Document { rope, version, parse }
  lexer.rs         logos: Direktiven (.method, .registers …), Opcodes, Register (v12/p3), Labels (:x),
                   Deskriptoren (Lpkg/A;  [I  J), Member-Refs (->name(…)R / ->name:T), Literale, Kommentare (#)
  syntax.rs        SyntaxKind + rowan::Language
  parser.rs        CST: FILE > CLASS_HEADER, FIELD*, METHOD* ; METHOD > DIRECTIVE*, INSN*, LABEL*, CATCH*, PAYLOAD*
  ast.rs           typisierte Sicht (Method { name, proto, access, registers/locals, body })
  dalvik/
    opcodes.rs     Tabelle: Opcode → Format (12x, 22c, 35c, 3rc …) + Operandenarten + Registerbreiten
    proto.rs       Deskriptor-/Prototyp-Parser, Parameterbreiten
    registers.rs   Registermodell je Methode (total, locals, ins, p→v)
  check/           syntax.rs, registers.rs, labels.rs, catch.rs, operands.rs, structure.rs
  index.rs         Workspace-Index: Lcom/…; → Datei + Range (.class-Zeile), Member → Range
  features/        hover.rs, definition.rs, rename.rs, symbols.rs, completion.rs
  line_index.rs    Byte ↔ UTF-16-Position
tests/
```

Leitideen:

- **Methode als Analyse-Einheit.** Register, Labels und `.catch` gelten pro `.method … .end method`. Fehlt
  `.end method`, endet die Methode am nächsten `.method` bzw. Dateiende (Recovery + Diagnose).
- **Registermodell zuerst**, dann Operanden prüfen: für jede Methode `total`, `ins` (Parameter-Wörter inkl.
  `this`), `locals = total − ins`, Mapping `pK → v(locals + K)`.
- **Prüfung gegen das Instruktionsformat**, nicht gegen eine globale Grenze: `move v0, v20` ist falsch (12x,
  4 Bit), `move/from16 v0, v20` richtig.
- **Fehlertolerant**: unbekannte Opcodes/Direktiven → Fehlerknoten + Diagnose, Rest der Datei wird geprüft.
- **Lexer-Fallen** (in Testläufen aufgetreten): In `.field bar:Lcom/example/Bar;` und `.local v0, "e":Ljava/io/IOException;`
  steckt der Deskriptor in einem größeren Token – Definition, Hover und `unresolved-class` müssen den Deskriptor
  **innerhalb** des Tokens finden (sonst schlägt der Smoke-Test bei der Definition fehl), und `:Ljava` darf nicht
  als Label gelesen werden. Token für `name:Typ`/`name(…)R` dürfen nicht mit `-` beginnen, sonst kollidieren sie
  mit `->`.

## 3. Diagnosen

Stabile Codes, `source: "smali"`:

| Code | Schwere | Regel |
|---|---|---|
| `syntax` | Error | Parserfehler, fehlendes `.end method`/`.end annotation` |
| `unknown-opcode` / `unknown-directive` | Error | nicht in der Tabelle (Tippfehler-Vorschlag) |
| `register-out-of-range` | Error | `vN ≥ total` bzw. `pK ≥ ins` |
| `register-width` | Error | Register (nach `p`→`v`-Umrechnung!) passt nicht in die Bitbreite des Formats (4/8/16) |
| `missing-registers` | Error | Methode mit Code ohne `.registers`/`.locals`; beide gleichzeitig |
| `too-few-registers` | Error | `.registers` < `ins` |
| `wide-pair` | Error/Warning | Wide-Operation (`move-wide`, `*-wide`, `const-wide`, `aget-wide` …) auf `vN`, wenn `vN+1` außerhalb liegt; `p`-Wide-Parameter halbiert (Zugriff auf zweite Hälfte als eigener Wert) |
| `invoke-arity` | Error | Registeranzahl in `invoke-*` ≠ Parameter-Wörter des Prototyps (+1 ohne `invoke-static`) |
| `invoke-range` | Error | `/range` nicht zusammenhängend (`{v3 .. v1}`), > 255 Register |
| `too-many-args` | Error | Nicht-`/range`-`invoke` mit > 5 Registern |
| `undefined-label` / `duplicate-label` / `unused-label` (Hint) | Error/Error/Hint | Labels pro Methode |
| `catch-range` | Error | `.catch`-Start/Ende-/Handler-Label fehlt, Start nach Ende |
| `bad-descriptor` | Error | `Lfoo/Bar` ohne `;`, `[V`, unbekannter Primitivtyp |
| `unresolved-class` | Hint | `Lcom/…;` nicht im Workspace (Framework-Klassen `Landroid/`, `Ljava/`, `Ldalvik/`, `Lkotlin/` nie melden) |
| `return-mismatch` | Error | `return-void` in Nicht-`V`-Methode, `return-wide` bei nicht-`J`/`D` usw. |

Fehlerposition: auf dem betroffenen Register-Token; die Nachricht nennt den umgerechneten Index
(„`p3` = `v18` passt nicht in 4 Bit (max. `v15`) für `move-object` (Format 12x) – `move-object/from16` nutzen“).

## 4. Features

| LSP | Inhalt |
|---|---|
| `hover` | Opcode: Format, Operanden, Bedeutung, Registerbreiten. Register: `p2` → `v7`, Parametertyp/-name, `this`. Deskriptor/Member-Ref lesbar: `Lpkg/Foo;->bar(IJ)[Ljava/lang/String;` → `String[] pkg.Foo.bar(int, long)`; Feld `->count:I` → `int count`. Direktiven: `.locals 3` → „total = 3 + ins N“ |
| `definition` | `Lcom/…;` → `.class`-Zeile der Datei im Workspace; `Lcom/…;->m(…)V` → `.method`-Zeile; `->f:I` → `.field`-Zeile; `:label` → Labeldefinition **in derselben Methode** |
| `references` | Labels (methodenlokal), Klassen/Member workspace-weit (Index) |
| `rename` / `prepareRename` | **nur Labels**, strikt auf die umschließende `.method` begrenzt (gleichnamige Labels in anderen Methoden bleiben unverändert); neuer Name muss `[A-Za-z0-9_$-]+` sein und darf in der Methode nicht existieren |
| `documentSymbol` | Klasse → Felder, Methoden (mit Prototyp lesbar), Labels als Kinder der Methode |
| `completion` | Opcodes, Direktiven, Labels der aktuellen Methode, Register `v0..v{total-1}`/`p0..`, Klassen aus dem Index nach `L` |
| `semanticTokens` | optional: Opcode, Register (p/v unterschiedlich), Label, Deskriptor |

Workspace-Index: alle `.smali` unter den Workspace-Ordnern (`smali/`, `smali_classes2/` … aus apktool,
`out/` aus baksmali), `spawn_blocking`, Klassenname aus der `.class`-Zeile (nicht aus dem Pfad – apktool
verschiebt bei Namenskollisionen). Offene Dokumente haben Vorrang. `didChangeWatchedFiles` registrieren.

## 5. Server-Gerüst

```rust
use tower_lsp_server::{LspService, Server};

mod server;

#[tokio::main]
async fn main() {
    tracing_subscriber::fmt()
        .with_writer(std::io::stderr)
        .with_ansi(false)
        .with_env_filter(tracing_subscriber::EnvFilter::from_default_env())
        .init();
    let (service, socket) = LspService::new(server::Backend::new);
    Server::new(tokio::io::stdin(), tokio::io::stdout(), socket).serve(service).await;
}
```

`impl LanguageServer for Backend` ohne `#[async_trait]`; Capabilities: `text_document_sync` INCREMENTAL,
`hover_provider`, `definition_provider`, `references_provider`,
`rename_provider: Some(OneOf::Right(RenameOptions { prepare_provider: Some(true), .. }))`,
`document_symbol_provider`, `completion_provider`. `DashMap`-Guards nie über ein `.await` halten.

**Falle von `tower-lsp-server` 0.23 (beobachtet):** Ein nicht dekodierbarer Frame beendet den Server still mit
Exit-Code 0 (`failed to decode message` auf stderr). Soll der Server das überleben, einen Eingangsfilter vor
`Server::new` schalten und mit einem Protokolltest absichern.

## 6. Tests

- **Registermodell**: Tabelle aus der Referenz §2 (statisch/nicht statisch, `J`/`D`, `[J`, `.locals` vs.
  `.registers`) – je Fall `ins`, `locals`, `p`→`v`.
- **Formatgrenzen**: je Format ein gültiger und ein ungültiger Fall (12x, 22c, 22t, 35c, 3rc, 22x, 32x, 21t).
  Pflichtfälle: `move-object v0, v18` → Fehler; `invoke-virtual {p0, p1}` mit `p1` = `v16` → Fehler;
  dasselbe mit `invoke-virtual/range {p0 .. p1}` → ok.
- **Labels/Catch**: undefiniert, doppelt, methodenlokal (gleicher Labelname in zwei Methoden ist ok),
  `.catch` mit fehlendem Label.
- **Hover-Übersetzung**: Deskriptoren und Prototypen inkl. Arrays, Inner Classes (`Lpkg/A$B;` → `pkg.A.B`).
- **Rename**: Label in Methode 1 umbenennen ändert nichts in Methode 2.
- **Navigation**: Klasse aus anderer Datei, Methode, Feld.
- **Robustheit**: jedes Präfix einer echten baksmali-Datei parst ohne Panic; Roundtrip des CST.

## 7. Verifikation (Pflicht, in dieser Reihenfolge)

Fertig erst, wenn alle Schritte mit Exit-Code 0 enden; letzte Ausgabezeilen in den Bericht.

```bash
cargo check --all-targets
cargo tree -d | grep -E "^tree-sitter " && echo "DOPPELTER tree-sitter" || true   # nur bei tree-sitter-Variante
cargo test
cargo build
python3 <skill-dir>/scripts/lsp_smoke_test.py --mode smali --server target/debug/smali-lsp
```

Das Skript (Python 3, nur Standardbibliothek) legt einen apktool-artigen Workspace an
(`smali/com/example/{Foo,Bar}.smali`) und prüft über stdio:

1. `initialize` antwortet, `textDocumentSync` gesetzt;
2. stdout enthält nur korrekt geframte JSON-RPC-Nachrichten;
3. `didOpen` einer fehlerhaften `Foo.smali` (4-Bit-Überlauf, `p`-Index ≥ 16 in `invoke-virtual`, fehlendes Label)
   → `publishDiagnostics` mit ≥ 1 Diagnose;
4. `definition` auf `Lcom/example/Bar;` → `Bar.smali` (abschaltbar: `--skip-definition`);
5. `hover` auf eine Member-Referenz → nicht leer (abschaltbar: `--skip-hover`);
6. `shutdown` + `exit` → Exit-Code 0.

## 8. Checkliste

- [ ] Parser logos + rowan **oder** `tree-sitter-smali = "1.0.0"` mit `tree-sitter = "~0.20.10"` (kein zweiter tree-sitter-Kern)
- [ ] kein `tower-lsp`, kein `async-trait`; Imports aus `tower_lsp_server::ls_types::*`
- [ ] `grep -rnE "println!|print!|dbg!" src/` leer; Logging-Writer `stderr`
- [ ] `p`→`v` mit `this` und Wide-Parametern; Prüfung nach Instruktionsformat
- [ ] Labels und Rename methodenlokal
- [ ] `cargo check`, `cargo test`, Smoke-Test grün
