---
name: codeforge-design-system
description: Designsystem von CodeForgeMobile im Figma-UI3-Stil mit CodeForge-Farben (Indigo/Cyan) – Farbrollen, Typografie, Abstände, Radien, Größen und die ui3-Bausteine. Laden, sobald Farben, Schrift, Abstände, Formen oder das Theme berührt werden.
---

# Designsystem (Figma UI3 + CodeForge-Farben)

Grundsatz: **Struktur, Dichte und Formen aus Figma UI3, Farben aus CodeForge.** Farben kommen ausschließlich aus
dem aktiven `ColorScheme` (Standard: Seed `#6366F1` Indigo, Akzent `#06B6D4` Cyan, Stil FIDELITY; dazu Nutzer-,
Dynamic-Color- und Extension-Themes). Kein Hex-Wert in `:feature:*`.

## Ort im Code

`:libs:ui3-kit` (Paket `com.codeforge.ui3`): Tokens, Farbrollen, Dichte, Bausteine – ohne App-Abhängigkeiten,
per `api` in `:core:designsystem`, `:core:ui` und `:libs:plugin-ui-api` (Plugins). `:core:designsystem`:
`CodeForgeTypography`/`CodeForgeTypographyStandard`, `CodeForgeShapes`, `CodeForgeTheme` (setzt Dichte und
Statusfarben). `:core:ui`: `SettingsScaffold`, `SettingsGroup`, `SettingsLinkRow`, `SettingsSwitchRow`,
`SettingsChipsRow`, `SettingsTopBar` – bereits auf UI3 umgestellt, Signaturen unverändert.
Vollständige Referenz: `docs/design/UI3-DESIGNSYSTEM.md`.

## Farbrollen (`com.codeforge.ui3.CfColors`)

| UI3-Rolle | Hell | Dunkel | Verwendung |
|---|---|---|---|
| canvas | `surfaceContainer` | `surfaceContainerLowest` | Hintergrund hinter Panels, Editorfläche |
| panel | `surfaceContainerLowest` | `surfaceContainer` | Kopfzeilen, Karten, Sheets, Seitenleiste |
| elevated | `surfaceContainerHigh` | `surfaceContainerHigh` | Suchfeld, Chips, aktives Segment |
| hover | `surfaceContainerHighest` | `surfaceContainerHighest` | gedrückt / ausgewählt |
| border | `outlineVariant` | | 1-dp-Rahmen und Linien – statt Schatten/Tonal-Elevation |
| text / textSecondary | `onSurface` / `onSurfaceVariant` | | |
| brand | `primary` (Indigo) | | primäre Aktion, Fokus, Links |
| blueprint | `tertiary` (Cyan) | | Typ-Badges, Entwickler-Infos |
| error | `error` | | roter Problem-Marker (immer rot) |
| success / rating | `#14AE5C` / `#FFCD29` | | `LocalCfStatusColors` (fehlen in M3) |

Badges/Kacheln: Fläche = Farbe mit 12–14 % Alpha, Text/Icon in voller Farbe.

## Typografie (`CodeForgeTypography`)

titleLarge 18/24 Bold −0.02em · titleMedium 15/20 SemiBold −0.01em · titleSmall 13/18 SemiBold ·
bodyLarge 15/22 · bodyMedium 13/19 · bodySmall 12/17 · labelLarge 13 SemiBold · labelMedium 12 Medium ·
labelSmall 11/14 Medium +0.01em · headline 18–24 Bold · display 26–40 Bold.
Nie unter 11 sp. Titel 1 Zeile, Beschreibungen max. 2 Zeilen. Code/Specs: Monospace (JetBrains Mono im Editor).

## Abstände, Radien, Größen

- `CfSpace`: 4 · 8 · 12 · 16 · 20 · 24 (+ 6 Chip-Gap, 14 Karten-Padding). Seitenrand 16.
- `CfRadius` / `CodeForgeShapes`: 6 Chip (extraSmall) · 8 Button/Feld (small) · 12 Karte (medium) ·
  16 Sheet/Dialog (large, extraLarge).
- `CfSize`: Haarlinie 1 · Control 32 (sichtbar) · Suche 40 · Kopfzeile 48 · Listenzeile 56 · Kachel 32/48.
- Touch-Ziele bleiben 48 dp (`minimumInteractiveComponentSize()`), auch wenn sichtbar 32 dp.

## Dichte

`CfDensity.COMPACT` (Standard, UI3: Zeile 56, Kopf 48, Suche 40, Typo 18/15/13/12/11) oder `STANDARD`
(64/56/48, Typo wie M3). Einstellung: Darstellung → Darstellungsdichte (`ThemeConfig.ui_density`).
Bausteine lesen `LocalCfDensity` – nie feste Zeilenhöhen.

## Bausteine (`:libs:ui3-kit`)

Navigation/Struktur: `CfPanelHeader` · `CfToolbar` · `CfTabs` · `CfBottomPanelHeader` · `CfSectionHeader` ·
`CfGroup`/`CfGroupDivider`.
Inhalt: `CfCard` · `CfListRow` · `CfIconTile` · `CfBadge` · `CfEmptyState`.
Eingabe: `CfSearchField` · `CfChip` · `CfSegmentedControl` · `CfField` · `CfSwitchRow` · `CfIconButton` ·
`CfPrimaryButton` · `CfSecondaryButton`.
Overlays: `CfDialog` (Radius 16, destruktiv rot); BottomSheets = M3 `ModalBottomSheet` (Form aus Theme).

## Formulare & Dialoge

- Label über dem Feld (`CfField`, 12 sp), Hilfe/Fehler darunter (11 sp, Fehler `error`); Feldhöhe 48 dp,
  `OutlinedTextField(shape = MaterialTheme.shapes.small)`.
- Pflichtfelder: „*“ hinter dem Label; Fehler erst nach Verlassen des Felds oder beim Absenden.
- Primäre Aktion unten rechts (Dialog) bzw. unten fixiert volle Breite (Formular-Screen).
- Dialog-Titel 15 sp SemiBold, Text 13 sp, Buttons als Text (labelLarge); destruktiv = `error`.
Neue Screens nutzen diese Bausteine; M3-Komponenten (Dialog, BottomSheet, Switch, Slider, Menüs) bleiben und erben
Formen/Typo aus dem Theme.

## Verboten

Schatten/Elevation für Karten (Rahmen nutzen) · `Color(0x…)` in Features · eigene `RoundedCornerShape(n)` außerhalb
der Skala · Text < 11 sp · Touch-Ziel < 48 dp · Farbe als einziger Bedeutungsträger (immer Text/Icon dazu).
