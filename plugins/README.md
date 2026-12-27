# Plugins

Alle Plugin-Quellen von CodeForge Mobile. Was hier entsteht, landet über `store-site/publish.py` im
[Plugin-Store](https://scto.github.io/codeforge-store/) oder als ZIP zum Sideload.

| Ordner | Inhalt | Bauen | Übersicht |
|---|---|---|---|
| [`code/`](code/README.md) | Code-Plugins in Kotlin mit Compose-Oberfläche (60), Gradle `:plugins:code:<name>` | `./gradlew :plugins:code:<name>:packagePlugin` bzw. `:plugins:code:packageAll` → `code/out/` | [README](code/README.md) |
| [`tools/`](tools/README.md) | Sprachserver-, Formatierer- und Werkzeug-Plugins (60), Sprach-Suiten in `tools/suites/` | `python3 plugins/tools/generate.py`, `python3 plugins/tools/suites/build_suites.py` | [README](tools/README.md) |
| `themes/` | App-Farbschemata (15) | `python3 plugins/themes/generate.py` | – |
| `textmate/` | Editor-Themes und Grammatiken (16), xed-Themes | `python3 plugins/textmate/generate.py` | – |
| `styles/` | Werkbank-Stile (2) | `python3 plugins/styles/generate.py` | – |
| `terminal/` | Terminal-Farbschemata (11) | `python3 plugins/terminal/generate.py` | – |
| `icons/` | Generator für Icon-Themes | `python3 plugins/icons/generate.py` | – |
| `content/` | Generator für Grammatiken, Sprachpakete und Snippets | `python3 plugins/content/generate.py` | – |
| [`project-templates/`](project-templates/README.md) | Projektvorlagen (39): Compose, Views, Multi-Modul, Flutter, Plugin-Projekte | `python3 plugins/project-templates/generate.py` | [README](project-templates/README.md) |
| [`lsp/`](lsp/README.md) | Eigene Sprachserver in Rust: AIDL, `.properties`, Logs, Smali | `cargo build --release` je Server | [README](lsp/README.md) |
| [`templates/`](templates/README.md) | Vorlagen je Plugin-Art für Autoren (Farbschema, Grammatik, Werkzeug, Code-Plugin …) | `python3 plugins/templates/build.py <ordner>` | [README](templates/README.md) |
| [`examples/`](examples/README.md) | Beispiele aus dem Plugin-Leitfaden | `./gradlew :plugins:examples:packageAll` | [README](examples/README.md) |

## Regeln

- Jedes Plugin hat ein `plugin.json` ([Manifest-Referenz](../docs/plugins/manifest-referenz.md)) und eine README, die
  `python3 scripts/generate_plugin_readmes.py` daraus erzeugt.
- Code-Plugins nutzen für Oberflächen `:libs:ui3-kit` ([UI3 für Plugins](../docs/plugins/oberflaechen-ui3.md)) und
  laufen im App-Prozess oder mit `"sandbox": true` getrennt.
- Bei einer inhaltlichen Änderung die Version im `plugin.json` erhöhen; ohne Versionssprung setzt der Store-Publish
  das alte Paket wieder ein.
- Die Manifeste prüfen die Tests in `core/domain/src/test/.../extension/*ValidTest.kt` (laufen in der CI).

Mehr: [Plugin-System](../docs/plugins/plugin-system.md) · [Entwickler-Leitfaden](../docs/plugins/entwickler-leitfaden.md) ·
[API-Referenz](../docs/plugins/api-referenz.md) · [Katalog](../docs/plugins/katalog.md)
