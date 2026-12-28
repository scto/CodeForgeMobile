---
name: codeforge-plugin-ui
description: Oberflächen von Plugins und Werkzeugen (PluginPanel, Plugin-Fenster, deklarative Einstellungsseiten, mitgelieferte plugins/code) im UI3-Stil und der Leitfaden für externe Plugin-Entwickler. Laden bei Arbeit an libs/plugin-ui-api, plugins/code/*, plugins/templates/code-plugin, Plugin-SDK oder Plugin-Dokumentation.
---

# Plugin-UI

- Plugins zeichnen über `PluginPanel.Content(host, modifier)` (Compose) und erben `MaterialTheme` der App
  (Farben, Typo, Formen, Dichte). Seit UI3 stellt `:libs:plugin-ui-api` per `api` das Modul `:libs:ui3-kit` bereit:
  Plugins nutzen `CfPanelHeader`, `CfListRow`, `CfCard`, `CfGroup`, `CfField`, `CfTabs`, `CfEmptyState` usw.
- Externer Leitfaden: `docs/plugins/oberflaechen-ui3.md` (Pflicht für Store-Einreichungen),
  Beispiel `docs/plugins/beispiel-ui3-panel/`.
- Plugin-SDK: `scripts/build_plugin_sdk.py` packt `plugin-api` (+ erreichbare Klassen aus `core:domain`,
  `terminal-engine`), mit `--ui` das UI-SDK (`plugin-ui-api` + `ui3-kit`). Im Repo binden UI-Plugins
  `compileOnly(project(":libs:plugin-ui-api"))`; extern die Vorlage „Plugin · Code mit Oberfläche (UI3)“
  (`make_plugin_templates.py`, Slug `code-ui`: Android-Bibliothek + Compose, beide JARs compileOnly). Nach Änderungen an
  `plugin-ui-api`/`ui3-kit` die Vorlagen neu erzeugen (CI: `build_plugin_sdk.py --check`).
- Mitgelieferte Plugins (`plugins/code/*`): eigene `Color(0x…)`/Formen durch Kit-Bausteine ersetzen
  (ide-showcase, string-editor, rest-client, sqlite-viewer, data-viewer, markdown-preview, gradle-tasks).
- Deklarative Einstellungsseiten (`DeclaredPluginSettingsRoute`) nutzen `SettingsScaffold`/`SettingsGroup` aus
  `:core:ui` → werden mit Stufe 1 automatisch UI3.
- API-Kompatibilität: ui3-kit ist additiv (API-Level +1, z. B. „API 6: UI3-Bausteine“); alte Plugins laufen
  unverändert und sehen nur neue Typo/Formen.

## Prüfung eines Plugins (Store-Review)

Kopf = `CfPanelHeader` · keine Hex-Farben · Touch ≥ 48 dp · Text ≥ 11 sp · funktioniert hell/dunkel und in Dichte
Standard · keine eigenen Schatten · Fehler/Leer-Zustand vorhanden · keine Arbeit in der Komposition.
