# Layout-Designer – UI3-Spezifikation (Stufe 2)

Komponenten heute: `LayoutFilesPanel`, `PalettePanel`, `TreePanel`, `PropertiesPanel`, `XmlPanel`, `ProblemsPanel`,
`CanvasConfigBar`, `BreadcrumbBar`, `SelectionBar`.

- Kopf `CfPanelHeader(Dateiname)` + Aktionen Gerät, Hell/Dunkel, ⋮.
- `CanvasConfigBar` → `CfToolbar` mit Segment Design · Split · XML und Zoom-Badge.
- Leinwand: canvas, Gerätrahmen 1 dp border, Auswahl-Rahmen 2 dp brand mit Anfassern 8 dp.
- Unterer Werkzeugbereich: `CfTabs` Palette · Baum · Eigenschaften · Probleme n.
- Palette: Raster von Kacheln 48 dp mit Label 11 sp, Kategorien als `CfSectionHeader`.
- Eigenschaften: Zeilen 40 dp, Name 11 sp textSecondary links (40 %), Wert-Feld rechts (gefüllt, Mono für
  Dimensionen), gesetzte Werte `brand`-Punkt.
- Brotkrumen 28 dp, 11 sp, Trenner ›.
