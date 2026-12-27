# Beispiel-Plugins

> Kleine, buildbare Vorlagen für jede Plugin-Art: `plugins/templates/` (Anleitung: `docs/plugins/entwickler-leitfaden.md`).

| Modul | Art | Inhalt |
|---|---|---|
| `web-search-plugin` | deklarativ (Sideload) | Agent-Werkzeuge `web_search` (DuckDuckGo) und `web_fetch`; Python-Skript, `requires`: pkg `python` |
| `guide/*` | gemischt | Beispiele des Plugin-Leitfadens (Farbschema, Sprachunterstützung, PT-Werkzeug, Code-Plugin) |

**Sprachserver** gibt es hier nicht mehr: Die früheren Code-Plugins (`*-lsp-plugin`, `lsp-plugin-common`) sind durch
deklarative Plugins in `plugins/tools/src/com.codeforge.plugin.<name>.lsp` ersetzt (Store-Kategorie „Sprachserver“,
Bundle `com.codeforge.plugin.all-lsp-servers.bundle`): clangd, Pyright, Bash, Taplo, YAML, Kotlin LS, JDT LS, LemMinX,
kmp-lsp u. a. Programme kommen über `requires` (pkg/npm oder geprüfter Download, siehe `docs/plugins/manifest-referenz.md`), Start und
Einstellungen übernimmt die App.

## Bauen und Installieren

```bash
export ANDROID_HOME=/pfad/zum/android/sdk   # für das Code-Plugin des Leitfadens (d8)
./gradlew :plugins:examples:packageAll               # alles nach plugins/examples/out/<name>/ (braucht zusätzlich python3)
python3 plugins/templates/build.py --out plugins/examples/out plugins/examples/web-search-plugin
```

Installation: ZIP aufs Gerät, **Einstellungen → Store → Installiert → „+“**, Plugin aktivieren. Code-Plugins sind **nur per Sideload**
installierbar; Ausnahme sind Sandbox-Plugins (`"sandbox": true`), die auch aus dem Store kommen dürfen.

## Beispiele des Plugin-Leitfadens

`plugins/examples/guide/` enthält vier Plugins anderer Arten, beschrieben in `docs/plugins/beispiele.md`. Alle baut
`./gradlew :plugins:examples:packageAll` nach `plugins/examples/out/guide-<name>/`; einzeln: `./gradlew :plugins:examples:guide-commit-notes:packagePlugin`
bzw. `python3 plugins/templates/build.py --out plugins/examples/out --prefix guide- plugins/examples/guide/<name>`.
