---
name: codeforge-editor-lsp
description: Editor (Sora-Fork), Sprachserver-Anbindung, Befehlspalette und Konfigurationsdateien settings.json/lsp.json/workspace.json inkl. VS-Code-Übernahme. Laden bei Arbeit an Editor, LSP, Formatierern, Befehlspalette oder Datei-Konfiguration.
---

# Editor & LSP

- Editor: Fork `scto/codeforgemobile-sora-editor` (0.24.7 + Folding), TextMate-Grammatiken/Themes aus Plugins.
- `:libs:lsp-client`: `LspServerSession` (initialize mit `initializationOptions`, `workspace/configuration`,
  `didChangeConfiguration`), `LspClientRepositoryImpl`. Auflösung `LspServerResolverImpl` (Manifest < App-Einstellung
  < `lsp.json` < `workspace.json → lsp`; `command`, `args`, `env`, `enabled`).
- Konfiguration: `~/.codeforge/settings.json` (plugins, tools.paths/env/path, editor), `~/.codeforge/lsp.json`,
  `<projekt>/.codeforge/workspace.json`; JSONC; Neuladen nach ~2 s; Doku `docs/dev/konfigurationsdateien.md`.
- Befehlspalette Kategorie „Konfiguration“: `cfm.config.openSettings|openLsp|openWorkspace|reload|show|importVsCode`.
- VS-Code-Import (`VsCodeMigration`): Sprachserver → lsp.json, Pfade → tools, Editor → editor, Rest → `vscode`,
  `.bak`-Sicherung.
- Editor-UI im neuen Design: Tab-Leiste 40 dp auf `panel`, aktive Tab mit 2-dp-Unterstrich `brand`, Editorfläche
  `canvas`, Symbolleiste mit 32-dp-Kacheln.
