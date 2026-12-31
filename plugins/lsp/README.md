# Eigene Sprachserver (Rust)

| Server | Sprache | Funktionen | Skill |
|---|---|---|---|
| `aidl-lsp` | AIDL (`.aidl`) | Diagnosen (Richtungen `in`/`out`/`inout`, `oneway`-Regeln, doppelte Methoden, Imports), Schnellkorrekturen, Sprung zur Definition über Dateien | `rust-aidl-lsp` |
| `properties-lsp` | Java-/Android-Properties | Diagnosen nach `java.util.Properties` (Escapes, `\uXXXX`, Fortsetzungszeilen, doppelte Schlüssel), Profile `gradle.properties`/`local.properties` mit Vervollständigung, Schnellkorrekturen | `rust-properties-lsp` |
| `log-lsp` | Logcat, Stacktraces, Tombstones, ANR, Build-Logs | Diagnosen (höchstens 250), Gliederung, Faltung, Hover zu Signalen, Links und Sprung von Stack-Frames in den Quelltext | `rust-log-lsp` |

Alle: `tower-lsp-server` 0.23, `tokio`, `ropey`; stdout nur JSON-RPC, Protokoll auf stderr (`RUST_LOG`).

## Prüfen

```sh
cd plugins/lsp/<name>-lsp && cargo test --release
python3 .claude/skills/rust-<name>-lsp/scripts/lsp_smoke_test.py --mode <name> --server <pfad>/<name>-lsp
```

## Für Android bauen und als Suite paketieren

`plugins/tools/suites/build_rust_lsp.sh <name> <ausgabe>` baut arm64-v8a, armeabi-v7a und x86_64 (API 24, NDK).
`plugins/tools/suites/build_suites.py` legt die Programme in die Suiten `com.codeforge.plugin.<name>-suite`
(`bin/<abi>/<name>-lsp`, Start über `bin/run.sh`) – nichts muss nachinstalliert werden.

Smali nutzt seit Smali Suite 1.8.0 den offiziellen Server [surendrajat/smali-lsp](https://github.com/surendrajat/smali-lsp) (Java, Release-JAR); der frühere eigene `smali-lsp` (Rust) ist entfernt.
