---
name: codeforge-store-design
description: Design- und Architekturvorgaben für Plugin-Store, Plugin-Verwaltung und kompakte Seitenleisten-Panels von CodeForgeMobile im Figma-UI3-Stil (Tokens, Farben, Typografie, Abstände, Komponenten, Compose-Umsetzung, Web-Store). Verwenden, wenn Store-, Plugin- oder Panel-Screens gebaut, umgestaltet oder geprüft werden.
---

# CodeForgeMobile – Store & Panel Design System (Figma UI3)

Quelle: „Figma UI3 Plugin Store & Design System Blueprint“ (HTML-Prototyp + Spezifikation, Dez. 2026), übertragen auf
CodeForgeMobile (Kotlin, Jetpack Compose, Material 3, Clean Architecture/MVI). Das Blueprint ist **Gestaltungsvorlage**,
kein 1:1-Nachbau: Figma-spezifische Dinge (Canvas, Auto-Layout-X-Ray, „In Figma öffnen“, Preise) werden auf die
IDE-Domäne abgebildet (siehe §8).

## 1. Leitidee

- Hohe Informationsdichte bei klarer Hierarchie: eine Zeile/Karte zeigt Symbol, Name, Kurzinfo, Status, Aktion.
- Zwei Darstellungen desselben Inhalts:
  - **Vollansicht** (Store-Screen, Tablet/Desktop-Modal-Äquivalent, Referenz 1080 × 720): Kopfzeile + Chips + Hero +
    Karten-Grid (2 Spalten ab ≥ 600 dp, sonst 1).
  - **Kompakter Drawer** (Seitenleisten-Panel, Referenz 360 × 640): Kopfzeile, Suche, aufklappbare Bereiche
    „Entdecken“/„Installiert“, eine Zeile je Paket, kein Hero, keine Vorschaukarte.
- Light/Dark gleichwertig; Akzentfarben in beiden Modi identisch.
- Material 3 bleibt das Fundament: Tokens werden **auf `ColorScheme`-Rollen abgebildet**, damit Nutzer-Themes,
  Theme-Builder und Dynamic Color weiter wirken. Die festen UI3-Werte gelten für das Standard-Theme „CodeForge“ und als
  Referenz für Kontraste.

## 2. Architektur (verbindlich)

```
:core:designsystem   StoreTokens (Farben, Abstände, Radien, Typo), Mapping → ColorScheme, CodeForgeTheme
:core:ui             gemeinsame Bausteine (TooltipIconButton, LspInfoDialog, Chips, SectionHeader)
:core:domain         Modelle/Interfaces (InstalledPlugin, Store-Katalog, IdeConfig) – keine Compose-Abhängigkeit
:feature:plugins     Plugin-Verwaltung: PluginsViewModel (MVI), PluginType + icon, PluginTypeBadge, ProblemMarker,
                     compactInstalledPlugins(), PluginDialogs, rememberPluginArchivePicker
:feature:settings    store/: StoreViewModel, StoreScreen (Vollansicht), StoreSidebarPanel (Drawer),
                     StoreDetailSheet, StoreQuery (Filter/Sort), StoreInstaller
:app                 WorkspaceDrawer (DrawerSection.PLUGINS → StoreSidebarPanel), NavHost (settings_store)
store-site/          Web-Store (index.html, store.js, store.json) – gleiche Tokens als CSS Custom Properties
```

- **MVI pro Screen:** `@Immutable data class …UiState`, `sealed interface …UiEvent`, Einmal-Effekte über `SharedFlow`
  (`…UiEffect.ShowSnackbar`). Composables enthalten keine Geschäftslogik; Filter/Sortierung liegen in `StoreQuery`
  (reine Funktionen, testbar).
- Vollansicht und Drawer teilen **ViewModels und Dialoge** (StoreViewModel, PluginsViewModel, PluginDialogs,
  StoreDetailSheet) – nur das Layout unterscheidet sich.
- Abhängigkeiten: `:feature:settings` → `:feature:plugins` ist erlaubt (bestehend); keine weiteren Feature-Querbezüge.
- Composable-Signatur: `modifier: Modifier = Modifier` als erster optionaler Parameter; Listen über `LazyColumn`/
  `LazyVerticalGrid` mit stabilen `key`s (`"explore:<id>"`, `"installed:<id>"`).
- Recomposition: abgeleitete Listen mit `remember(catalog, query, sort, stats) { … }`; Aufklapp-Zustände mit
  `rememberSaveable`.

## 3. Farb-Tokens

| Token | Light | Dark | Verwendung | M3-Rolle (Standard-Theme) |
|---|---|---|---|---|
| bg/canvas | `#F5F5F5` | `#1E1E1E` | Arbeitsfläche, Editor-Hintergrund | `background` |
| bg/panel | `#FFFFFF` | `#2C2C2C` | Panels, Sheets, Dialoge | `surface`, `surfaceContainer` |
| bg/elevated | `#F0F0F0` | `#383838` | Suchfeld, Chips, aktive Segmente | `surfaceContainerHigh` |
| bg/hover | `#E6E6E6` | `#444444` | Pressed/Hover, ausgewählte Zeile | `surfaceContainerHighest` |
| border/default | `#E5E5E5` | `#3E3E3E` | 1-dp-Linien, Kartenrahmen | `outlineVariant` |
| text/primary | `#1E1E1E` | `#FFFFFF` | Titel, Fließtext | `onSurface` |
| text/secondary | `#757575` | `#B3B3B3` | Metadaten, Platzhalter | `onSurfaceVariant` |
| accent/brand | `#0D99FF` | `#0D99FF` | Primäre Aktionen, Links, Fokus | `primary` (`onPrimary` = Weiß) |
| accent/brand-hover | `#007BE5` | `#007BE5` | Pressed-Zustand primär | `primary` gedämpft |
| accent/blueprint | `#9747FF` | `#9747FF` | Specs, Entwickler-Infos, Sandbox/Code-Badge | `tertiary` |
| status/success | `#14AE5C` | `#14AE5C` | „Installiert“, „Aktiv“, Sync ok | eigene Rolle `success` |
| status/warning | `#FFCD29` | `#FFCD29` | Sternbewertung | eigene Rolle `rating` |
| status/error | `#F24822` | `#F24822` | Roter Problem-Marker, Fehler | `error` |

Regeln:
- Erfolg/Bewertung gibt es in M3 nicht → als `StoreTokens.Status` (siehe §7) lesen, nie hart im Composable.
- Hintergründe von Badges/Chips mit Akzentfarbe: 10–15 % Alpha der Akzentfarbe, Text in voller Akzentfarbe,
  Rahmen 20 % (Blueprint: `bg-figma-blue/10 … border-…/20`).
- Text auf Akzentflächen immer Weiß; Kontrast ≥ 4.5 : 1 (WCAG AA) prüfen, `#0D99FF` auf Weiß nur für Text ≥ 14 sp fett
  oder Icons verwenden.
- Problem-Marker bleibt **rot** in jedem Theme (Signalfarbe, `colorScheme.error`).

## 4. Typografie

| Stil | Blueprint | Compose (sp) | M3-Slot |
|---|---|---|---|
| Heading / Hero | 18 px, 700, −0.02em | 18 sp, Bold, letterSpacing −0.36 sp | `titleLarge` (Store) |
| Store-Titel | 15 px, 600, −0.01em | 15 sp, SemiBold | `titleMedium` |
| Karten-Titel | 13 px, 600, −0.01em | 13–14 sp, SemiBold | `titleSmall` / `bodyMedium`+SemiBold |
| Body / Beschreibung | 12 px, 400, Zeilenhöhe 1.45 | 12–13 sp, lineHeight 18 sp | `bodySmall` |
| Badge / Caption | 11 px, 500, +0.01em | 11 sp, Medium | `labelSmall` |
| Specs / Code | JetBrains Mono | `FontFamily.Monospace` bzw. gebündelte JetBrains Mono | — |

- UI-Schrift: Inter, wenn gebündelt; sonst `FontFamily.Default` (Roboto). Keine Webfonts nachladen.
- Auf dem Handy nie unter 11 sp; Touch-Lesbarkeit geht vor Blueprint-Pixelwerten (Desktop-px ≈ dp, aber Systemschrift-
  Skalierung respektieren).
- Beschreibungen max. 2 Zeilen (`maxLines = 2, overflow = Ellipsis`), Titel 1 Zeile.

## 5. Abstände, Radien, Größen

- Spacing-Skala (dp): **4, 8, 12, 16, 20, 24** – keine Zwischenwerte außer 6 (Chip-Gap) und 14 (Karten-Padding).
- Radien (dp): **6** Chips · **8** Buttons/Inputs/Typ-Badge · **12** Karten/App-Icons · **16** Modals/Sheets.
- Rahmen: 1 dp `outlineVariant`; Trennlinien `HorizontalDivider()`.
- Touch-Ziele mindestens 48 dp (Icon-Buttons), auch wenn das Symbol 18–24 dp groß ist.
- Icons: App-Icon 48 dp (Karte), 56 dp (Detail), 32 dp (kompakte Zeile, Radius 8); Symbol darin 18–24 dp.

## 6. Komponenten

### 6.1 Kopfzeile (Header_Navigation)
Vertical, Padding 16, Gap 12, untere 1-dp-Linie.
- Top-Row: Titel („Plugins“) · Segment „Entdecken | Installiert (n)“ · Suche · Sortierung.
- Drawer: Titel + Icon-Buttons (Sortieren, „+“ Archiv installieren, „Store öffnen“), darunter Suchfeld volle Breite.
- Suche: Höhe 40–48 dp, Hintergrund `bg/elevated`, Fokus-Rahmen `accent/brand`, Lupe links, Löschen rechts.
- Sortierung (`StoreSort`): Relevanz · Downloads · Bewertung · Name · Aktualisiert · Neu (Standard: Name, persistiert).

### 6.2 Filter-Chips (Filter_Chips_Row)
Horizontal scrollbar, Gap 6, Radius 6, 11 sp Medium. Aktiv: invertiert (`onSurface` als Fläche, `surface` als Text);
inaktiv: `bg/elevated`, Text `text/secondary`. Erster Chip „Alle“. Kategorien = Store-Taxonomie (§8).

### 6.3 Hero „Empfohlen“ (Hero_Editors_Choice) – nur Vollansicht
Horizontal, Padding 20, Gap 20, Radius 12, dunkler Verlauf `#161B26 → #1E2538 → #271D3B`, dezentes Punktraster in
`accent/brand`. Inhalt: Badge „Empfohlen“, Icon 48 dp mit Verlauf brand→blueprint, Titel 18 sp, Kurztext, primärer
Button + Status-Pill (grüner Punkt „Installiert & bereit“). Nur sichtbar ohne Suche/Filter im Tab „Entdecken“.
Im Drawer und auf schmalen Screens (< 600 dp) ausblenden.

### 6.4 Plugin-Karte (Plugin_Card) – Vollansicht
Horizontal, Padding 14, Gap 12, Radius 12, Rahmen 1 dp; Pressed: `bg/hover` + Rahmen `accent/brand` 50 %.
- App_Icon 48 × 48, Radius 12 (Typ-Farbe oder Verlauf).
- Meta_Stack (Vertical, Gap 4–6):
  1. Titel (1 Zeile) + Verifiziert-Häkchen (`accent/brand`) + Aktions-Button rechts.
  2. Autor/Kategorie (11 sp, `text/secondary`).
  3. Beschreibung (2 Zeilen).
  4. Footer: ★ Bewertung (`status/warning`), ↓ Downloads (kompakt „16.7K“), rechts Status („Installiert“ grün) und
     Typ-Badge.
- Aktions-Button: nicht installiert → sekundär („Installieren“, `bg/elevated` + Rahmen); installiert → primär
  (`accent/brand`, z. B. „Einstellungen“/„Öffnen“); Programm fehlt → rot „Server installieren“.

### 6.5 Kompakte Zeile – Drawer (bereits umgesetzt: StoreSidebarPanel)
Höhe ~56 dp, Padding start 12 / vertikal 6. Typ-Badge 32 dp · Name (1 Zeile) · „v1.2.0 · ↓ 16.7K“ (labelSmall) ·
rechts 48-dp-Aktion: Download-Icon, Fortschrittskreis 20 dp, ✓ (`primary`/`success`), rotes Download-Icon bei
fehlendem Programm, OpenInNew bei Browser-Download. Installiert-Zeile: ⋮-Menü statt Aktion, zweite Zeile zeigt
Zustand; bei Problem in `error` + roter Punkt am Badge.

### 6.6 Abschnitts-Kopf (Drawer)
Aufklappbar, Pfeil ▸/▾, „Entdecken (n)“ / „Installiert (n)“ in `titleSmall`, Problem-Zähler als roter Marker rechts.
Suche öffnet beide Abschnitte.

### 6.7 Detailansicht (Slide-Over → ModalBottomSheet)
Auf dem Handy `ModalBottomSheet` (Radius 16 oben), auf Tablets Seitenpanel max. 680 dp.
- Kopf: Icon 56 dp (Radius 14), Titel 16 sp Bold + Verifiziert, „von Autor · Kategorie“, Zeile ★ · Nutzer · Typ.
- Aktionen: primär (Installieren/Einstellungen), sekundär (Entfernen) – `StoreItemActions`.
- Tabs: Übersicht · Änderungen · Bewertungen (Unterstrich 2 dp `accent/brand`).
- Übersicht: Beschreibung, **Voraussetzungen & Berechtigungen** als Häkchenliste (grün) – z. B. „lädt Programm
  rust-analyzer“, „Netzwerkzugriff“, „Sandbox-Plugin“.
- Metadaten-Block: Version (mono), letztes Update, Lizenz, Homepage ↗.

### 6.8 Rückmeldung
Toasts des Blueprints → `Snackbar` (unten, kurz). Leerzustand: gestrichelter Rahmen Radius 12, zwei Textzeilen,
Button „Filter zurücksetzen“.

## 7. Compose-Umsetzung (Referenz)

```kotlin
// Modul: :core:designsystem
package com.codeforge.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Store-/Panel-Tokens im Figma-UI3-Stil; Farben nur für das Standard-Theme und Status-Rollen. */
object StoreTokens {

    /** UI3-Flächen für Hell- und Dunkelmodus. */
    @Immutable
    data class Surfaces(
        val canvas: Color,
        val panel: Color,
        val elevated: Color,
        val hover: Color,
        val border: Color,
        val textPrimary: Color,
        val textSecondary: Color,
    )

    /** Helle UI3-Flächen. */
    val Light = Surfaces(
        canvas = Color(0xFFF5F5F5), panel = Color(0xFFFFFFFF), elevated = Color(0xFFF0F0F0),
        hover = Color(0xFFE6E6E6), border = Color(0xFFE5E5E5),
        textPrimary = Color(0xFF1E1E1E), textSecondary = Color(0xFF757575),
    )

    /** Dunkle UI3-Flächen. */
    val Dark = Surfaces(
        canvas = Color(0xFF1E1E1E), panel = Color(0xFF2C2C2C), elevated = Color(0xFF383838),
        hover = Color(0xFF444444), border = Color(0xFF3E3E3E),
        textPrimary = Color(0xFFFFFFFF), textSecondary = Color(0xFFB3B3B3),
    )

    /** Akzent- und Statusfarben (in beiden Modi gleich). */
    object Accent {
        val Brand = Color(0xFF0D99FF)
        val BrandPressed = Color(0xFF007BE5)
        val Blueprint = Color(0xFF9747FF)
        val Success = Color(0xFF14AE5C)
        val Rating = Color(0xFFFFCD29)
        val Error = Color(0xFFF24822)
    }

    /** Abstands-Skala. */
    object Space {
        val Xs: Dp = 4.dp
        val S: Dp = 8.dp
        val M: Dp = 12.dp
        val L: Dp = 16.dp
        val Xl: Dp = 20.dp
        val Xxl: Dp = 24.dp
        val ChipGap: Dp = 6.dp
        val CardPadding: Dp = 14.dp
    }

    /** Eckenradien. */
    object Radius {
        val Chip: Dp = 6.dp
        val Button: Dp = 8.dp
        val Card: Dp = 12.dp
        val Modal: Dp = 16.dp
    }
}
```

Mapping ins Standard-Theme (in `ColorSchemes.kt`, nur wenn kein Nutzer-/Extension-Theme aktiv):
`background = canvas`, `surface/surfaceContainer = panel`, `surfaceContainerHigh = elevated`,
`surfaceContainerHighest = hover`, `outlineVariant = border`, `onSurface = textPrimary`,
`onSurfaceVariant = textSecondary`, `primary = Brand`, `tertiary = Blueprint`, `error = Error`.
Composables lesen **immer `MaterialTheme.colorScheme`** (bzw. `StoreTokens.Accent.Success/Rating` für die zwei
Status-Rollen) – keine Hex-Werte in Feature-Modulen.

## 8. Abbildung Blueprint → CodeForgeMobile

| Blueprint | CodeForgeMobile |
|---|---|
| Kategorien UI & Design Systems, Code & Dev, AI & Automation, Icons & Assets, Accessibility | Store-Taxonomie: Themes, Icons, Sprachen, Grammatiken, Snippets, Sprachserver, Formatierer, Bundles, Vorlagen, Werkzeuge, Plugins |
| Preis-Tag (Kostenlos/Freemium/Pro) | Typ-Badge (PluginType) bzw. „Sandbox“/„Code“ in `accent/blueprint` |
| „Ausführen“ / „In Figma öffnen“ | „Einstellungen“, „Öffnen“ (Tool/Befehl), bei Vorlagen „Projekt erstellen“ |
| „Speichern“ / Gespeichert-Tab | „Installieren“ / Abschnitt „Installiert“ |
| Verifiziert-Badge | offizielle CodeForge-Pakete (`com.codeforge.plugin.*`) |
| Berechtigungen | `requires` (Programme), Netzwerk, Sandbox vs. Code-Plugin, LSP-Server |
| Toast | Snackbar |
| Auto-Layout-X-Ray, Token-Export, Canvas-Dot-Grid | nicht in der App; Token-Export nur im Web-Store/Doku |
| Desktop-Modal 1080 × 720 | Store-Screen; 2-Spalten-Grid ab Breite ≥ 600 dp (`WindowSizeClass` Medium) |
| In-Editor-Drawer 360 × 640 | `StoreSidebarPanel` in der Workspace-Seitenleiste |

## 9. Web-Store (store-site)

Gleiche Tokens als CSS Custom Properties, Dark über `.dark`/`prefers-color-scheme`:

```css
:root {
  --cf-bg-canvas: #F5F5F5; --cf-bg-panel: #FFFFFF; --cf-bg-elevated: #F0F0F0; --cf-bg-hover: #E6E6E6;
  --cf-border: #E5E5E5; --cf-text: #1E1E1E; --cf-text-2: #757575;
  --cf-brand: #0D99FF; --cf-brand-pressed: #007BE5; --cf-blueprint: #9747FF;
  --cf-success: #14AE5C; --cf-rating: #FFCD29; --cf-error: #F24822;
  --cf-radius-chip: 6px; --cf-radius-btn: 8px; --cf-radius-card: 12px; --cf-radius-modal: 16px;
}
.dark {
  --cf-bg-canvas: #1E1E1E; --cf-bg-panel: #2C2C2C; --cf-bg-elevated: #383838; --cf-bg-hover: #444444;
  --cf-border: #3E3E3E; --cf-text: #FFFFFF; --cf-text-2: #B3B3B3;
}
```
Kein Tailwind-CDN im ausgelieferten Store; Schriften lokal oder Systemschrift; Sortierstandard „Name“ (localStorage).

## 10. Prüfliste vor dem Commit

1. Nur `MaterialTheme.colorScheme`/`StoreTokens` – keine Hex-Literale in `:feature:*`.
2. Abstände/Radien aus der Skala; Touch-Ziele ≥ 48 dp.
3. Light und Dark geprüft; Text auf `#0D99FF` nur Weiß; Kontrast AA.
4. Drawer: kein Hero, eine Zeile je Paket, Suche öffnet beide Abschnitte, roter Marker bei Problemen.
5. UiState immutable, Logik im ViewModel/`StoreQuery`, Listen mit stabilen Keys.
6. Strings zweisprachig (en/de) über `core/resources`, CHANGELOG-Eintrag DE/EN.
7. Detekt (KDoc, Komplexität ≤ 15, `when`-Klammern), Unit-Tests für reine Funktionen (z. B. `compactCount`).
