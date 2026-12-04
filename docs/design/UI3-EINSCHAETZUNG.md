# UI3 – Einschätzung: was tun, was später, was anders, was nicht

## Empfehlung insgesamt

Umsetzen, in der Reihenfolge des Migrationsplans. Der größte Gewinn auf Telefonen kommt aus Stufe 1 (Theme +
`:core:ui`) und Stufe 2 (Seitenleiste). Stufe 1 ist klein, sofort überall sichtbar und mit der Dichte-Einstellung
für Nutzer abschaltbar.

## Nicht machen

| Was | Warum | Stattdessen |
|---|---|---|
| Farben aus dem Figma-Blueprint (Figma-Blau `#0D99FF`, Lila `#9747FF`, Grau-Flächen) | Marke ist CodeForge-Indigo/Cyan; Nutzer-/Extension-Themes müssen weiter wirken | Rollen-Abbildung über `CfColors` auf das aktive `ColorScheme` |
| Editor- und Terminal-Text umfärben | TextMate-/Terminal-Themes sind Nutzerwahl, Lesbarkeit von Code | nur Hülle/Popups anpassen (Schritt 2) |
| Terminal nach Compose portieren | großes Risiko (Tastatur, IME, Performance), kein sichtbarer Gewinn | XML-Hülle restylen |
| Hero-Banner, Canvas-Punktraster, Auto-Layout-X-Ray, Preis-Schilder | Figma-spezifisch, auf Telefonen Platzverschwendung | Hero nur in Store-Vollansicht ≥ 600 dp, optional |
| Inter-Schrift nachladen | APK-Größe, Lizenz, kaum sichtbarer Unterschied zu Roboto | Systemschrift, Gewichte nach UI3 |
| Sichtbare Bedienelemente unter 28 dp / Text unter 11 sp | Bedienbarkeit am Telefon | Touch 48 dp, `labelSmall` 11 sp Minimum |
| `ProjectWorkspaceRoute`-Signatur ändern | Detekt-Baseline, CI bricht | Inhalte in Unter-Composables ändern |
| `project-templates` (Vorlagen für Nutzer-Apps) umstellen | sind Vorlagen für fremde Apps, eigenes Design | unverändert lassen |
| Alles in einem großen Commit | nicht prüfbar, schwer rückrollbar | ein Commit je Stufe/Screen |

## Später (eigener Schritt)

| Was | Wann | Anleitung |
|---|---|---|
| Terminal-Hülle, XML-Theme, Editor-Popups | nach Stufe 4 | `UI3-SCHRITT2.md` |
| Tablet-/Foldable-Layouts (2-spaltig, angedockte Panels) | nach Stufe 3 | `codeforge-workspace-shell` „Breite ≥ 600 dp“ |
| Screenshot-Tests (Roborazzi/Paparazzi) für Kern-Screens | ab Stufe 2 | Testmodul `:core:testing`, 10 Referenz-Screens hell/dunkel |
| Detekt-Regel gegen `LargeTopAppBar`/`ListItem`/`Color(0x` in Features | nach Stufe 4 | `config/detekt` ForbiddenImport/ForbiddenMethodCall |
| Web-Store/Doku-Seite | parallel möglich | Stufe 6 |
| Plugin-API-Level mit Pflicht-Prüfung im Store | Stufe 5 | Leitfaden + Review-Liste |

## Anders als im Blueprint

| Blueprint | CodeForgeMobile |
|---|---|
| Desktop-Modal 1080×720 als Hauptansicht | Telefon 360–412 dp ist Hauptziel; Desktop/Tablet zweitrangig |
| 2 Spalten Grid | 1 Spalte < 600 dp, 2 Spalten ab 600 dp |
| Segment „Entdecken / Gespeichert“ | „Entdecken / Installiert“, Problem-Badge |
| Toasts | Snackbar |
| Kategorien UI/Code/AI/Icons/A11y | Store-Taxonomie (Themes, Icons, Sprachserver, Formatierer, …) |
| feste Hell/Dunkel-Grauwerte | tonale CodeForge-Flächen (leicht indigo getönt) |

## Risiken und Gegenmaßnahmen

| Risiko | Gegenmaßnahme |
|---|---|
| Text wirkt zu klein für manche Nutzer | Dichte „Standard“, Systemschrift wird respektiert |
| Feste Höhen in alten Screens brechen bei kleinerer Schrift | Sichtprüfung nach Stufe 1 (Liste der 15 Haupt-Screens im Plan), `heightIn` statt `height` |
| Plugins von Dritten sehen anders aus | erben Typo/Formen automatisch; Leitfaden + Kit |
| Detekt-Baselines | Baseline-IDs bei Sichtbarkeits-/Signaturänderung anpassen (bekanntes Vorgehen) |
| Nutzer-Themes mit schlechtem Kontrast zu Haarlinien | `outlineVariant` aus dem Schema; Theme-Builder prüft Kontrast |
