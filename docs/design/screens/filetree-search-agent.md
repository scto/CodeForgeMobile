# Dateien, Suche, Agent – UI3-Spezifikation (Stufe 2)

**Dateien** (`:feature:filetree`): Kopf mit Neu (Datei/Ordner-Menü), Aktualisieren, Ausblenden-Filter. Baumzeilen
32 dp, Einrückung 12 dp je Ebene, Pfeil 16 dp, Datei-Icon 18 dp (Icon-Theme), Name 13 sp; Auswahl hover +
3-dp-Akzent brand links; Git-Status rechts als Buchstabe 11 sp (M rating, A success, U brand). Umbenennen-Planung
(`RenamePlanDialog`) → `CfDialog` mit Liste der betroffenen Dateien.

**Suche** (`:feature:search`): `CfSearchField` + darunter Ersetzen-Feld (einklappbar), Options-Kacheln Aa · W · .*
als `CfIconButton(active)`; Ergebnis-Zusammenfassung 11 sp („42 Treffer in 7 Dateien“); je Datei
`CfSectionHeader(Dateiname, count)` (Pfad 11 sp textSecondary), Trefferzeilen 32 dp Mono 12 sp mit Treffer brand
20 % Fläche; „Alle ersetzen“ als `CfSecondaryButton` mit Bestätigung.

**Agent** (`:feature:agent`): Kopf mit Modell-Badge (blueprint) + Neu/Verlauf; Nachrichten: Nutzer rechts als
elevated-Karte Radius 12, Agent links ohne Fläche; Tool-Aufrufe als `CfCard` einklappbar (Icon + Name + Status-
Badge); Code-Blöcke Mono 12 sp canvas mit Kopieren; Eingabe unten: gefülltes Feld 40 dp + Senden-Kachel brand.
