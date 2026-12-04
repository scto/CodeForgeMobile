# Git-Panel – UI3-Spezifikation

Vorschau: `screenshots/ui3_git_dark.png` · Modul `:feature:git` · Stufe 2.

1. `CfPanelHeader("Git")` mit `CfIconButton` Fetch, Pull, Push (Push mit Badge „↑2“ wenn voraus).
2. Branch-Zeile 48 dp: Icon Branch, Name 13 sp SemiBold, `CfBadge(upstream, textSecondary)`, ↑n ↓m rechts; Tippen
   = Branch-Wechsel-Sheet.
3. `CfTabs`: Änderungen (n) · Graph · Branches · Stash (n).
4. **Änderungen:** Abschnitte „GESTAGED (n)“ / „ÄNDERUNGEN (n)“ (`CfSectionHeader` + Aktion „Alle“), Zeilen
   `CfListRow`: führend Status-Badge (M rating, A success, D error, U brand, C error), Titel Dateiname, Untertitel
   Ordner (11 sp), rechts `CfIconButton` +/−; Tippen = Diff.
5. Commit-Bereich unten fixiert (panel, Haarlinie oben): Feld „Commit-Nachricht“ 48 dp (mehrzeilig bis 4),
   darunter Zeile: Checkbox „Amend“, `CfPrimaryButton("Commit (n)")`.
6. **Graph:** Zeilen 44 dp, Graph-Spalte links 24 dp (Linien in Kategorie-Farben), Nachricht 13 sp, Autor·Zeit 11 sp,
   Hash Mono 11 sp `blueprint`.
7. **Branches:** Gruppen „LOKAL“, „REMOTE“; aktueller Branch mit Häkchen `success`.
8. **Stash:** Zeilen mit Nachricht + Zeit, Menü Anwenden/Pop/Verwerfen (destruktiv → `CfDialog`).
9. Diff-Ansicht (Vollbild-Sheet): Kopf mit Dateiname + Umschalter „Inline/Nebeneinander“, Mono 12 sp,
   Zeilen + success 12 %, − error 12 %, Hunk-Köpfe `blueprint` 11 sp.
10. Leer: `CfEmptyState("Kein Git-Repository", action = Initialisieren / Klonen)`.
