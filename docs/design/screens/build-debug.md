# Build, Logcat, Tests, Debug – UI3-Spezifikation (Stufe 4)

- `BuildPanel`/`BuildBottomSheet`: `CfBottomPanelHeader("Build", status = "läuft · 0:42")` mit Stop/Neu/⋮,
  `CfTabs` Ausgabe · Probleme (n) · Logcat · Tests (n).
- Ausgabe: canvas, Mono 12 sp, Gradle-Tasks als Zeilen mit Status-Punkt (success/error/rating), Fehlerzeilen
  error, Links (Datei:Zeile) brand unterstrichen.
- Probleme: gruppiert je Datei (`CfSectionHeader`), Zeile = Schwere-Badge (E/W/I) + Meldung 12 sp + Ort 11 sp Mono.
- Logcat: `CfToolbar` mit Level-Chips V D I W E, Suchfeld, Pause; Zeilen Mono 11 sp, Level-Farbe links 3 dp.
- Tests: Baum Klassen/Methoden mit Status-Kachel, Dauer rechts 11 sp; Detail-Sheet mit Stacktrace Mono.
- APK-Analyse: Größenbalken als `StackedBar` in Kategorie-Farben, Tabelle Zeilen 40 dp.
- Debug: Tabs Variablen · Aufrufstapel · Breakpoints · Auswerten; Steuerleiste `CfToolbar` (Weiter, Schritt
  über/in/aus, Stopp) mit 32-dp-Kacheln; aktueller Frame hover + brand-Akzent.
