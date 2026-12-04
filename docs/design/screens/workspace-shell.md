# Arbeitsbereich (App-Shell) – UI3-Spezifikation

Vorschau: `screenshots/ui3_workspace_editor_dark.png` · Skill: `codeforge-workspace-shell` · Stufe 4.

```
┌ Status ─────────────────────────────────────┐
│ ☰  MyApp ▾   [main]            ▶   ⋮        │ 48 dp, panel, Haarlinie
│ MainActivity.kt ● │ build.gradle.kts │ …    │ 40 dp Tabs, aktiv Unterstrich brand
│ app › src › main › MainActivity.kt          │ 28 dp, 11 sp textSecondary
│                                             │
│   Editor (canvas, TextMate-Farben)          │
│                                             │
│ [Tab][ { ][ } ][ ( ][ ) ][ ; ][ = ][ → ]    │ 40 dp, Kacheln 32 Radius 8 elevated
│ ▁▁▁▁  Ausgabe · Probleme 3 · Logcat · Tests │ 40 dp CfBottomPanelHeader + Tabs
└─────────────────────────────────────────────┘
```

- Projektname 15 sp SemiBold, Branch als `CfBadge(blueprint)`; ▶ = `CfIconButton(active)` bei laufendem Build.
- Ungespeichert: 6-dp-Punkt `brand` vor dem Dateinamen; ✕ nur am aktiven Tab; langes Drücken = Menü.
- Unteres Panel eingeklappt: nur Kopf (40 dp) mit Zählern; aufgezogen: 40 % Höhe, Ziehgriff.
- Rail/Panel siehe `codeforge-workspace-shell`.
