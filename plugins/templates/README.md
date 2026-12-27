# Plugin-Vorlagen

Je Ordner eine lauffähige Minimalvorlage. Dieselben Vorlagen gibt es als eigenständige Projekte im Projekt-Assistenten
(„Plugin · …“, `plugins/project-templates/src/com.codeforge.plugin.plugin-*.template`, erzeugt mit `plugins/project-templates/make_plugin_templates.py`). Ausführliche Anleitung: `docs/plugins/entwickler-leitfaden.md`, Referenz: `docs/plugins/manifest-referenz.md`.

| Ordner | Art | Kurzbeschreibung |
|---|---|---|
| `color-theme` | deklarativ | App-Farbschema + Editor-Theme |
| `icon-theme` | deklarativ | Datei-/Ordner-Icons |
| `language-pack` | deklarativ | UI-Übersetzung |
| `grammar` | deklarativ | Syntaxfarben für eigene Dateitypen |
| `snippets` | deklarativ | Code-Bausteine |
| `lsp-server` | deklarativ | Language-Server-Anbindung |
| `formatter` | deklarativ | Externer Formatierer (stdin → stdout) |
| `tool` | deklarativ (Store: Kategorie Code-Tools) | Werkzeug im PT-Menü des Dateibaums (`tools`, Python-Skript) |
| `extension-pack` | deklarativ | Bundle aus mehreren Plugins |
| `terminal-theme` | deklarativ | Farbschema des Terminals (`terminalThemes`) |
| `project-template` | deklarativ | Projektvorlage für den Projekt-Assistenten (`projectTemplates`) |
| `agent-tool` | deklarativ (nur Sideload) | Werkzeuge für den KI-Agenten (`agentTools`) |
| `code-plugin` | Code (Gradle) | Befehle, Menüs, Ereignisse |

## Bauen

```bash
python3 plugins/templates/build.py              # alle deklarativen → plugins/templates/build/*.zip (mit SHA-256)
python3 plugins/templates/build.py color-theme  # nur eine
python3 plugins/templates/build.py --out plugins/examples/out --prefix guide- plugins/examples/guide/nord-night  # → plugins/examples/out/guide-nord-night/
./gradlew :plugins:templates:code-plugin:packagePlugin   # Code-Plugin (ANDROID_HOME nötig)
```

`TemplatesValidTest` (`:core:domain`) prüft die Vorlagen mit den echten Parsern und der Store-Regel.
