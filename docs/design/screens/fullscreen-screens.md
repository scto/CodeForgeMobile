# Vollbild-Screens – UI3-Spezifikation (Stufe 3)

Alle nutzen `SettingsScaffold` (48-dp-Kopf, canvas) und `CfGroup`/`SettingsGroup`.

- **Willkommen:** Logo + „CodeForge“ 18 sp; Aktionen als `CfGroup` (Neues Projekt, Öffnen, Importieren, Klonen,
  Einstellungen) mit farbigen Kacheln; „ZULETZT GEÖFFNET“ als Karten (Name 13 sp, Pfad Mono 11 sp, Branch-Badge,
  Zeit); ab 600 dp zweispaltig. Vorschau `screenshots/ui3_welcome_light.png`.
- **Onboarding:** Seiten mit Illustration 160 dp, Titel 18 sp, Text 13 sp; Fortschritt als Segmentpunkte (aktiv
  24×6 brand); Buttons unten: Weiter (`CfPrimaryButton`, volle Breite 40 dp), Überspringen (Text).
- **Projekt-Assistent:** Vorlagen als Karten-Raster (Kachel 48 + Name + Beschreibung 2 Zeilen), danach Formular in
  Gruppen (Allgemein, Version, SDK) mit `CfField`; Verzeichniswahl als Zeile mit Pfad Mono.
- **SDK-Manager:** `CfTabs` (Build-Tools · Plattformen · Platform-Tools · Cmdline-Tools · JDK · NDK · CMake),
  Zeilen: Name 13 sp, Version Mono 11 sp, rechts Installieren/✓/Fortschritt; Fußzeile „Installiert n · Speicher“.
- **Projekt-Info, Abhängigkeiten, Signieren, Hardcoded Strings, J2K/X2C, Dependency-Updates, Compose-Vorschau,
  Theme-Builder:** Gerüst und Gruppen umstellen, Inhalte (Diagramme, Vorschauen, Farbfelder) behalten.
- **Einstellungs-Hub:** Suche oben, Gruppen mit farbigen Kacheln (siehe `screenshots/vergleich_settings_*`).
