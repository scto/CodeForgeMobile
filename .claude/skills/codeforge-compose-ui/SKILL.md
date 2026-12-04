---
name: codeforge-compose-ui
description: Muster für Screens und Composables in CodeForgeMobile mit Fokus auf Telefone – Screen-Gerüst, Listen, Panels, Sheets, adaptive Breiten, Recomposition und Barrierefreiheit. Laden beim Bauen oder Umbauen jeder Oberfläche.
---

# Compose-UI

## Screen-Gerüst (Telefon zuerst)

```
CfPanelHeader (48 dp, Zurück · Titel · max. 3 Aktionen, Rest im ⋮-Menü)
[optional] Werkzeugzeile: CfSearchField (40 dp) + Sortier-Auswahl
[optional] Chips-Zeile (horizontal scrollend, Gap 6)
Inhalt: LazyColumn, contentPadding 16, Abstand 10–12; Gruppen als CfCard mit Haarlinien zwischen Zeilen
```

- Kein großes `TopAppBar` (64 dp, 22 sp) mehr; Vollbild-Screens nutzen `SettingsScaffold` (48-dp-Kopf), Panels `CfPanelHeader`. `LargeTopAppBar` nirgends.
- Einstellungs-Listen: `CfSectionHeader` (GROSSBUCHSTABEN, 11 sp) + gruppierte `CfCard` mit `CfListRow` (56 dp,
  Kachel 32, Chevron) statt einzelner 72-dp-`ListItem`s.
- Store/Kataloge: `CfCard` mit Kachel 48, Titel + Aktion in einer Zeile, Beschreibung 2 Zeilen, Fußzeile
  (★, ↓, Status, Typ-Badge). Seitenleiste: kompakte `CfListRow` (Kachel 32).
- Details: `ModalBottomSheet` (Radius 16), Tabs mit 2-dp-Unterstrich in `brand`.
- Rückmeldung: Snackbar; Leerzustand: gestrichelte Karte + „Filter zurücksetzen“.
- Breite ≥ 600 dp (`WindowSizeUtils`): Karten-Grid 2 Spalten, Listen-Detail nebeneinander.

## Regeln

- Signatur: Pflichtparameter, dann `modifier: Modifier = Modifier`, dann optionale Parameter, Lambdas zuletzt.
- Keine Geschäftslogik im Composable; abgeleitete Listen mit `remember(keys) { … }` oder `derivedStateOf`.
- Lazy-Listen mit stabilen `key`s; Zustand, der Drehung überlebt: `rememberSaveable`.
- Nur `MaterialTheme.typography`/`CfColors`/`CfSpace` – keine Literal-Größen außer aus der Skala.
- Strings ausschließlich `stringRes(R.string.…)`, neu anlegen mit `python3 /tmp/cfstr/add.py <json>` (en/de).
- Barrierefreiheit: `contentDescription` für alleinstehende Icons, Kontrast AA, 48-dp-Ziele, `Role` bei
  klickbaren Zeilen.
- Vorschau: `@Preview` mit `CodeForgeTheme` hell und dunkel für neue Bausteine.

## Umbau bestehender Screens (Reihenfolge)

1. Theme liefert Typo/Formen → nichts tun. 2. `Card(...)` → `CfCard`. 3. `ListItem` → `CfListRow`.
4. `TopAppBar` → `CfPanelHeader`. 5. `OutlinedTextField` als Suche → `CfSearchField` (Formulare bleiben
`OutlinedTextField`). 6. `FilterChip` → `CfChip`. 7. Feste `padding(16.dp)` → `CfSpace.L`.
