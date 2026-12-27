---
name: codeforge-ui3-migration
description: Ablauf, um einen bestehenden Screen, ein Panel, ein Plugin oder eine XML-Ansicht von CodeForgeMobile auf das UI3-Design umzustellen, inklusive Reihenfolge, Ersetzungstabelle, Prüfliste und Fortschritt im Inventar. Laden bei jedem Umbau-Auftrag „auf UI3 umstellen“.
---

# UI3-Umstellung eines Screens

Plan und Reihenfolge: `docs/design/UI3-MIGRATIONSPLAN.md`; Stand je Modul: `docs/design/UI3-INVENTAR.md`
(Spalte „Stand“ nach jedem Screen aktualisieren).

## Ablauf je Screen (ein Commit pro Screen/Panel)

1. Spezifikation lesen (`docs/design/screens/<bereich>.md`) und Vorschau ansehen.
2. Gerüst ersetzen: `Scaffold+TopAppBar` → `SettingsScaffold` (Vollbild) bzw. `CfPanelHeader` (Panel).
3. Ersetzungstabelle anwenden:

| Alt | Neu |
|---|---|
| `Card`/`ElevatedCard` mit Inhalt | `CfCard` |
| `ListItem` / eigene 72-dp-Zeile | `CfListRow` |
| Liste von Einstellungen | `SettingsGroup`/`CfGroup` + Zeilen + `SettingsDivider` |
| `OutlinedTextField` als Suche | `CfSearchField` |
| `OutlinedTextField` im Formular | bleibt, aber in `CfField` (Label darüber), `shape = small` |
| `FilterChip` | `CfChip` |
| `TabRow`/`ScrollableTabRow` | `CfTabs` |
| `AlertDialog` | `CfDialog` |
| `Button` klein in Zeilen/Karten | `CfPrimaryButton` / `CfSecondaryButton` |
| `IconButton` in Werkzeugleisten | `CfIconButton` |
| leerer Zustand/Text mittig | `CfEmptyState` |
| `padding(16.dp)`, `8.dp` … | `CfSpace.L`, `CfSpace.S` … |
| `RoundedCornerShape(n.dp)` | `MaterialTheme.shapes.*` oder `CfRadius.*` |
| `Color(0x…)` (außer Editor/Terminal/Farbwähler) | `CfColors.*` |
| `MaterialTheme.typography.bodyLarge` für Listentitel | `titleSmall` |

4. Strings unverändert lassen; neue nur über `core/resources` (en/de).
5. Prüfen: Compile + Detekt + Tests; hell/dunkel; Dichte Kompakt und Standard; Systemschrift 130 %;
   Telefon 360 dp breit; Tablet ≥ 600 dp.
6. Inventar-Eintrag auf „UI3“ setzen, CHANGELOG (Geändert), Commit, Push, CI.

## Ausnahmen

Editor-Inhalt, Terminal-Inhalt, Compose-Vorschau-Inhalte, Farbwähler/Theme-Builder-Vorschauen und
`plugins/project-templates` (Vorlagen für Nutzerprojekte) behalten ihre Farben/Gestaltung.
