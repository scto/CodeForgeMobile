---
name: codeforge-terminal-ui
description: UI3-Vorgaben für das Terminal von CodeForgeMobile (Termux-Activity mit XML-Layouts, Extra-Tasten, Sitzungsliste, Compose-Hülle TerminalRoute) – Schritt 2 der Umstellung. Laden bei Arbeit an libs/termux-app, termux-view, Terminal-Einstellungen oder dem XML-Theme.
---

# Terminal (Schritt 2)

Das Terminal ist **kein Compose**: `libs/termux-app` (`TermuxActivity.java`, `activity_termux.xml`,
`view_terminal_toolbar_extra_keys.xml`, `item_terminal_sessions_list.xml`), Farben über Termux-Attribute im
App-Theme (`app/src/main/res/values/themes.xml`) und die Terminal-Farbtabelle (colors.properties).
Anleitung Schritt für Schritt: `docs/design/UI3-SCHRITT2.md` (Teil B), Vorschau `screenshots/ui3_terminal_dark.png`,
XML-Entwurf `xml/`.

## Ziel

- Terminal-Text und ANSI-Farben **bleiben** (Terminal-Theme des Nutzers). Nur die Hülle wird UI3.
- Sitzungsleiste statt Drawer-Liste: 40-dp-Tabs oben (Sitzungsname, ✕), „+“ rechts; Drawer bleibt als Fallback.
- Extra-Tasten: 2 Reihen à 36 dp, Tasten als Kacheln Radius 8 auf `elevated`, aktive Modifikatoren (CTRL/ALT)
  `brand` 14 % + Text `brand`; Schrift 13 sp Medium Mono.
- Textzeile (Eingabe-Modus): gefülltes Feld 40 dp Radius 8.
- Kopfzeile in der Compose-Hülle `TerminalRoute`: `SettingsTopBar` (48 dp) statt `TopAppBar`.

## XML-Regeln

- Maße aus `res/values/dimens_ui3.xml` (cf_radius_control 8dp, cf_bar 48dp, cf_tab 40dp, cf_key 36dp,
  cf_hairline 1dp); Formen als `shape`-Drawables mit `?attr/colorSurfaceContainerHigh`.
- Farben nur über Theme-Attribute (`?attr/colorPrimary`, `?attr/colorSurfaceContainerHigh`,
  `?attr/colorOutlineVariant`) – keine Hex-Werte.
- XML-Theme folgt dem App-Theme: Die Activity setzt beim Start die Farben des aktiven CodeForge-Schemas
  (ThemeEngine-Rollen) per `TermuxActivity.applyCodeForgeColors()` – siehe Schritt 2.

## Nicht tun

Termux-Rendering (`TerminalRenderer`), Schriftmetrik und Tastatur-Handling nicht anfassen · Terminal nicht nach
Compose portieren (eigener, späterer Schritt) · keine Animationen im Terminal.
