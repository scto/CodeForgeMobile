# Asset Studio – UI3-Spezifikation

Vorschau: `screenshots/ui3_assetstudio_dark.png` · Modul `:feature:assetstudio` · Stufe 2.

1. `CfPanelHeader("Asset Studio")`, Aktion „Generieren“ als `CfPrimaryButton` rechts.
2. `CfSegmentedControl`: Launcher-Icon · Vector-Drawable.
3. Vorschau-`CfCard`: Schachbrett-Hintergrund (elevated/hover 8-dp-Felder), Icon mittig 96 dp; darunter Reihe der
   Dichte-Stufen m · h · xh · xxh · xxxh als 24–48-dp-Kacheln mit Label 11 sp.
4. `CfGroup("QUELLE")`: Zeilen „Material-Icon wählen“ (Kachel + aktueller Name), „Bild importieren“, „XML laden“.
5. `CfGroup("EINSTELLUNGEN")`: `CfField` Name (Fehler bei ungültigem Ressourcennamen), Farbe (32-dp-Farbkachel +
   Hex Mono, Tippen = Farbwähler), Hintergrund (Segment Farbe/Transparent), Skalierung (Slider mit Wert rechts).
6. Icon-Suche (Sheet): `CfSearchField` + Raster 48-dp-Kacheln, 5 Spalten auf 360 dp, Auswahl-Rahmen brand 2 dp.
7. Ergebnis: Snackbar „n Dateien erzeugt“ + Aktion „Anzeigen“ (Dateibaum).
