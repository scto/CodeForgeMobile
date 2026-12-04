# CodeForgeMobile UI3 – Designsystem-Referenz

Struktur, Dichte und Formen nach dem „Figma UI3 Plugin Store & Design System Blueprint“, **Farben von CodeForge**
(Seed Indigo `#6366F1`, Akzent Cyan `#06B6D4`, Stil FIDELITY; Nutzer-, Dynamic- und Extension-Themes bleiben).
Code: `:libs:ui3-kit` (`com.codeforge.ui3`), `:core:designsystem`, `:core:ui`.

## 1. Prinzipien

1. **Inhalt vor Rahmen:** 48-dp-Kopfzeilen, 56-dp-Zeilen, 40-dp-Suche – mehr Inhalt pro Telefon-Bildschirm.
2. **Ebenen statt Schatten:** canvas < panel < elevated < hover, getrennt durch 1-dp-Haarlinien.
3. **Hierarchie durch Gewicht, nicht Größe:** Titel 13–15 sp SemiBold, Metadaten 11–12 sp.
4. **Status ist Text + Farbe:** Badges (12 % Fläche, volle Textfarbe).
5. **Touch bleibt groß:** sichtbar 28–32 dp, Ziel immer 48 dp.
6. **Eine Quelle:** Farben nur aus `ColorScheme`/`CfColors`, Maße nur aus `CfSpace`/`CfRadius`/`CfSize`/Dichte.

## 2. Farben

| Rolle | Hell | Dunkel | Einsatz |
|---|---|---|---|
| canvas | surfaceContainer | surfaceContainerLowest | Fensterhintergrund, Editor, Log, Liste hinter Karten |
| panel | surfaceContainerLowest | surfaceContainer | Kopfzeilen, Panels, Karten, Sheets, Dialoge |
| elevated | surfaceContainerHigh | ← | Suchfeld, Chips, Extra-Tasten, inaktives Segment |
| hover | surfaceContainerHighest | ← | gedrückt, ausgewählte Zeile |
| border | outlineVariant | ← | Haarlinien, Kartenrahmen |
| text / textSecondary | onSurface / onSurfaceVariant | ← | |
| brand | primary (Indigo) | ← | Hauptaktion, Fokus, aktiver Tab, Links |
| blueprint | tertiary (Cyan) | ← | Typ-Badges, Entwickler-Infos, Pfade |
| error | error | ← | Fehler, Problem-Marker, destruktiv |
| success | #14AE5C | ← | installiert, Build ok, „A“ in Git |
| rating | #FFCD29 | ← | Sterne, Warnungen, „M“ in Git |

Typ-/Kategorie-Kacheln dürfen feste Kategoriefarben nutzen (nur Kachel-Tönung, nie Text auf Fläche).

## 3. Typografie (Dichte Kompakt / Standard)

| Slot | Kompakt | Standard | Einsatz |
|---|---|---|---|
| titleLarge | 18/24 Bold | 22/28 | Screen-Hero, Dialog groß |
| titleMedium | 15/20 SemiBold | 16/24 | Kopfzeile, Dialog-Titel |
| titleSmall | 13/18 SemiBold | 14/20 | Zeilen- und Kartentitel |
| bodyLarge | 15/22 | 16/24 | Fließtext lang |
| bodyMedium | 13/19 | 14/20 | Standardtext, Eingaben |
| bodySmall | 12/17 | 12/16 | Beschreibungen |
| labelLarge | 13 SemiBold | 14 | Buttons, Tabs |
| labelMedium | 12 Medium | 12 | Feld-Labels, Segmente |
| labelSmall | 11 Medium | 11 | Metadaten, Badges, Abschnittsköpfe (GROSS) |
| Mono | 12–13 | 13–14 | Code, Logs, Pfade, Versionen |

## 4. Maße

- Abstände: 4 · 8 · 12 · 16 · 20 · 24 (+6 Chip-Gap, +14 Karten-Padding). Seitenrand 16, Panel-Rand 12.
- Radien: 6 Chip/Badge · 8 Button/Feld/Kachel 32 · 12 Karte/Gruppe/Kachel 48 · 16 Sheet/Dialog.
- Höhen (Kompakt/Standard): Kopf 48/56 · Tab 40 · Werkzeugleiste 40 · Zeile 56/64 · Suche 40/48 ·
  Feld 48 · Button 32 · Chip 28 · Extra-Taste 36 · Rail-Breite 56.

## 5. Bausteine

| Baustein | Wofür | Wichtigste Parameter |
|---|---|---|
| CfPanelHeader | Kopf von Panels | title, actions |
| SettingsScaffold | Vollbild-Screens | title, onBack, actions |
| CfToolbar | Aktionen unter dem Kopf | content, trailing |
| CfTabs | Tabs mit Unterstrich | tabs (label, count), selected |
| CfBottomPanelHeader | Build/Logcat/Debug | title, status, actions |
| CfSectionHeader | Abschnittskopf | title, count |
| CfGroup / SettingsGroup | Zeilengruppe als Karte | title, content |
| CfListRow / SettingsLinkRow | Zeile | title, subtitle, leading, problem, trailing |
| CfSwitchRow / SettingsSwitchRow | Schalter | title, checked |
| CfCard | Karte | onClick, contentPadding |
| CfIconTile | Symbolkachel | icon, size 32/48, tint |
| CfBadge | Status/Zähler | text, color |
| CfSearchField | Suche | query, placeholder |
| CfChip, CfSegmentedControl | Filter, Umschalter | selected |
| CfField | Formularfeld-Rahmen | label, supporting, error |
| CfPrimaryButton, CfSecondaryButton, CfIconButton | Aktionen | |
| CfEmptyState | leer/Fehler | title, message, action |
| CfDialog | Bestätigungen | destructive |

## 6. Zustände

Laden: `LinearProgressIndicator` unter dem Kopf (2 dp), nicht Vollbild-Spinner (außer Erststart).
Leer/Fehler: `CfEmptyState` mit Aktion. Deaktiviert: 38 % Alpha. Ausgewählt: `hover` + `brand`-Akzent links 3 dp
(Rail, Dateibaum). Fokus (Tastatur): 1-dp-Rahmen `brand`.

## 7. Icons

Material Symbols (filled), 18 dp in Werkzeugleisten, 20 dp in Kacheln 32, 24 dp in Kacheln 48 und Rail 22 dp.
Datei-Icons aus dem aktiven Icon-Theme. Keine Emoji als Icons.

## 8. Bewegung

Standard-Übergänge der Navigation; Auf-/Zuklappen 150 ms; keine Animationen in Listen > 200 Einträgen und im
Terminal/Editor.

## 9. Barrierefreiheit

Kontrast AA (Text) / 3:1 (Icons, Rahmen von Feldern) · TalkBack-Labels für alle Icon-Buttons · `Role` für Tabs,
Schalter, Zeilen · Systemschrift bis 200 % ohne abgeschnittene Kopfzeilen (Titel einzeilig mit Ellipsis,
Zeilen mit `heightIn`) · Dichte „Standard“ als Ausweg.
