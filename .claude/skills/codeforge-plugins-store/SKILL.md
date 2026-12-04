---
name: codeforge-plugins-store
description: Plugin-System, Plugin-Verwaltung, Plugin-Store in der App (Vollansicht und Seitenleiste) und Web-Store/Katalog von CodeForgeMobile. Laden bei Arbeit an Plugins, Store, Katalog (store.json) oder Store-Publish.
---

# Plugins & Store

## Bausteine

- `:libs:plugin-api` (öffentliche API, SDK für Drittanbieter), `:libs:plugin-impl` (Laden, Registry,
  `IdeBuiltinCommands`, `IdeConfigStore`, `PluginSettingsStore`), `:libs:plugin-sandbox`, `:libs:plugin-ui-api`.
- `:feature:plugins`: `PluginsViewModel` (MVI), `PluginType` (+ `icon`), `PluginTypeBadge`, `ProblemMarker`,
  `compactInstalledPlugins()`, `PluginDialogs`, `rememberPluginArchivePicker`, `DeclaredPluginSettingsRoute`.
- `:feature:settings/store`: `StoreViewModel`, `StoreScreen`, `StoreSidebarPanel` (Seitenleiste „Plugins“),
  `StoreDetailSheet`, `StoreItemActions`, `StoreQuery`, `StoreInstaller`, `RequirementInstallCoordinator`.

## Verhalten

- Direktinstallation: HTTPS-`downloadUrl` + `sha256` Pflicht; `requires` und Sprachserver-Programme werden nach
  der Installation automatisch nachinstalliert. Code-Plugins ohne Sandbox nur per Browser-Download + Sideload „+“.
- Roter Marker bei: fehlendem Programm, leerer Pflicht-Einstellung (`"required": true`), Inkompatibilität,
  fehlenden Bundle-Mitgliedern, nicht geladenem Code.
- Plugin-Einstellungen: Plugin-Seite < `settings.json → plugins.<id>` < `workspace.json`.
- Sortierung `StoreSort` (Standard NAME, persistiert); Web-Store Standard `name` (localStorage).

## Katalog & Publish (nur auf Auftrag)

`python3 store-site/publish.py /home/claude/store-co` → ZIPs mit geänderter sha ohne Versionssprung zurücksetzen →
`store.json`-Einträge ohne Versionssprung auf HEAD → `bad` leer prüfen → Commit/Push in `scto/codeforge-store`.
Nur Datum geändert = nichts committen.

## Darstellung

Design laut `codeforge-design-system`: Karten mit Kachel 48 (Vollansicht), Zeilen mit Kachel 32 (Seitenleiste),
Typ-Badge in `blueprint`, „Installiert“ in `success`, ★ in `rating`, Probleme in `error`.
