# Beispiel: UI3-Panel „TODOs“

Zeigt Kopf (`CfPanelHeader`), Suche (`CfSearchField`), Zeilen (`CfListRow` + `CfIconTile` + `CfBadge`) und
Leerzustand (`CfEmptyState`). Registrierung wie in `plugins/templates/code-plugin` (Panel in `onLoad` anmelden),
Manifest `"minApi": 6`. Arbeit (Dateien lesen) läuft in `LaunchedEffect` auf `Dispatchers.IO`.
