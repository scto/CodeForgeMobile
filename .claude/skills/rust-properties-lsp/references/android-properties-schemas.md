# .properties – Syntax-Kantenfälle und Android-Dateiprofile

Grundlage: `java.util.Properties.load(Reader/InputStream)` (JDK 8–21, Verhalten unverändert), Gradle- und
AGP-Doku (Stand AGP 9.0, Gradle 9.x). Bei Zweifeln gilt: Das Verhalten von Java ist die Spezifikation – ein
LSP, der etwas anderes anzeigt als das, was Gradle liest, ist schlimmer als keiner.

## Inhalt

1. Syntax nach `java.util.Properties`
2. Escapes und `\uXXXX`
3. Zeilenfortsetzung
4. Duplikate, Leerwerte, Kodierung
5. Fallen-Tabelle (Testfälle)
6. Profil `gradle.properties`
7. Profil `local.properties`
8. Profil `gradle/wrapper/gradle-wrapper.properties`
9. Profil `keystore.properties`
10. I18n-Bundles

---

## 1. Syntax nach `java.util.Properties`

- **Zeilenenden**: `\n`, `\r`, `\r\n`. Leerzeichen im Sinne der Spezifikation: Space, `\t`, `\f`.
- **Natürliche Zeile vs. logische Zeile**: Eine logische Zeile besteht aus einer oder mehreren natürlichen
  Zeilen (Fortsetzung, §3).
- **Leerzeilen** (nur Whitespace) werden ignoriert.
- **Kommentare**: erstes Nicht-Whitespace-Zeichen einer *natürlichen* Zeile ist `#` oder `!`. Kommentare gibt es
  nur zeilenweise – `key=value # Kommentar` hat den Wert `value # Kommentar`. Eine Kommentarzeile, die mit `\`
  endet, setzt **nicht** fort.
- **Key**: beginnt beim ersten Nicht-Whitespace-Zeichen und endet vor dem ersten **unmaskierten** `=`, `:` oder
  Whitespace.
- **Trenner**: nach dem Key wird Whitespace übersprungen, dann **höchstens ein** `=` oder `:`, dann wieder
  Whitespace. Alles danach ist der Wert (inkl. weiterer `=`/`:`).
  - `key=value`, `key = value`, `key:value`, `key value`, `key\t=\tvalue` → alle (`key`, `value`)
  - `key==value` → (`key`, `=value`)
  - `key = = value` → (`key`, `= value`)
  - `key` → (`key`, ``) ; `key=` → (`key`, ``)
  - `=value` → (``, `value`) – leerer Key, erlaubt, aber meist ein Fehler (Warnung `empty-key`)
- **Nachgestellter Whitespace im Wert bleibt erhalten** (`key=a␣␣` → `a␣␣`) – Hinweis-Diagnose sinnvoll, weil
  unsichtbar und oft ungewollt (Passwörter!).

## 2. Escapes und `\uXXXX`

In Key **und** Wert:

| Quelle | Ergebnis |
|---|---|
| `\t` `\n` `\r` `\f` | Tab, LF, CR, FF |
| `\uXXXX` | UTF-16-Code-Unit, genau 4 Hex-Ziffern `[0-9a-fA-F]` |
| `\\` | `\` |
| `\=` `\:` `\#` `\!` `\ ` (Backslash-Space) | das Zeichen selbst (so kommen `=`, `:`, Leerzeichen in Keys) |
| `\x` für jedes andere Zeichen | `x` – der Backslash verschwindet still (`C:\Users` → `C:Users`) |

- **`\u` ohne 4 Hex-Ziffern** (`\u12G4`, `\u12`, `\u` am Zeilenende, `\U0041` ist dagegen nur `U0041`):
  Java wirft `IllegalArgumentException: Malformed \uxxxx encoding.` → **Error**, Range = `\u` + die
  folgenden bis zu 4 Zeichen. Gradle bricht dann den Build ab.
- `\u` nach einer geraden Anzahl Backslashes ist kein Escape (`\\u12G4` = Text `\u12G4`).
- Surrogatpaare: Zeichen außerhalb der BMP als zwei Escapes (`\uD83D\uDE00`). Einzelne, ungepaarte Surrogate
  → Warnung.
- `\b` ist **kein** Escape (wird zu `b`).

## 3. Zeilenfortsetzung

- Eine natürliche Zeile endet mit einer **ungeraden** Anzahl Backslashes → der letzte maskiert den
  Zeilenumbruch, die logische Zeile geht weiter. **Gerade** Anzahl → literal Backslashes, keine Fortsetzung.
  - `a=b\` → Fortsetzung; `a=b\\` → Wert `b\`, keine Fortsetzung; `a=b\\\` → Wert `b\` + Fortsetzung.
- Führender Whitespace der Folgezeile wird verworfen; der Rest wird angehängt (ohne Zeilenumbruch).
- **Die Folgezeile ist nie ein Kommentar**: 
  ```
  key = a \
    # kein Kommentar
  ```
  → Wert `a # kein Kommentar`. Häufige Falle – Hinweis-Diagnose.
- Eine leere (oder nur Whitespace enthaltende) Folgezeile beendet die logische Zeile; Fortsetzung am Dateiende
  ebenfalls → `dangling-continuation` (Warnung).
- JDK-Eigenheiten (beobachtet bei einem Differenztest gegen OpenJDK 21 `Properties.load(Reader)`, als
  Regressionstests übernehmen):
  - Eine Zeile, die nur aus `\` besteht, gefolgt vom Dateiende bzw. nur einem einzelnen `\n` oder `\r`, erzeugt
    einen Eintrag mit leerem Key; bei `\r\n` nicht.
  - Folgt auf eine Zeile, die nur aus `\` besteht, eine `#`-Zeile, ist diese ein echter Kommentar.
- Wer unsicher ist, prüft den Parser per Differenztest: Zufallseingaben aus kritischen Zeichen
  (`\ = : # ! u 0 G space \t \n \r a`) gegen ein kleines Java-Programm mit `Properties.load(Reader)`.
- Fortsetzungen können mitten im Key stehen (`ke\⏎  y=v` → Key `key`).
- Reihenfolge in Java: erst werden die natürlichen Zeilen zur logischen Zeile verbunden, **dann** wird
  dekodiert. Deshalb ist `\u00\⏎  41` gültig und ergibt `A`. Der Parser muss das genauso machen (Escape-
  Dekodierung auf dem verbundenen Text mit Offset-Tabelle zurück in die Quelle); eine Hinweis-Diagnose
  „Escape über Zeilengrenze“ ist sinnvoll, ein Fehler wäre falsch.

## 4. Duplikate, Leerwerte, Kodierung

- **Duplikate**: Vergleich auf dem **dekodierten** Key (`a\=b` und `a\u003db` sind derselbe Key `a=b`). Java
  behält den **letzten** Wert. Diagnose an jedem späteren Vorkommen, `relatedInformation` auf die
  Erstdefinition („zuerst definiert in Zeile N“). Groß-/Kleinschreibung unterscheidet Keys.
- **Kodierung**:
  - `Properties.load(InputStream)` liest **ISO-8859-1**; so lesen Gradle (`gradle.properties`,
    `gradle-wrapper.properties`) und AGP (`local.properties`) die Dateien. Nicht-Latin-1-Zeichen kommen als
    Mojibake an → Hinweis + Quick-Fix `\uXXXX`.
  - `PropertyResourceBundle` (I18n, Java 9+) liest UTF-8 und fällt bei ungültigem UTF-8 auf ISO-8859-1 zurück.
  - Der LSP bekommt den Text als String vom Client – Kodierungsfragen sind nur Diagnosen, kein Lesefehler.
- **BOM** am Dateianfang wird von `Properties` als Teil des ersten Keys gelesen → Warnung.

## 5. Fallen-Tabelle (direkt als Testfälle verwenden)

| # | Quelle | Erwartung (Key → Wert / Diagnose) |
|---|---|---|
| 1 | `a\=b=c` | `a=b` → `c` |
| 2 | `a\:b:c` | `a:b` → `c` |
| 3 | `key\ with\ space = v` | `key with space` → `v` |
| 4 | `k = v # x` | `k` → `v # x` |
| 5 | `  # comment` / `! comment` | Kommentare |
| 6 | `k=a\⏎   b\⏎   c` | `k` → `abc` |
| 7 | `k=a\\⏎b=c` | `k` → `a\`, `b` → `c` |
| 8 | `k=a\\\⏎ b` | `k` → `a\b` |
| 9 | `k=\u0041\u00e4` | `k` → `Aä` |
| 10 | `k=\u12G4` | Error `malformed-unicode-escape` auf `\u12G4` |
| 11 | `k=\u12` (Zeilenende) | Error `malformed-unicode-escape` |
| 12 | `k=C:\Users\me` | `k` → `C:Usersme`, Hinweis `useless-escape` ×2 |
| 13 | `k=a⏎k=b` | Warnung `duplicate-key` an Zeile 2, related → Zeile 1; Wert `b` |
| 14 | `k=a \⏎# x` | `k` → `a # x`, Hinweis „Fortsetzung in Kommentarzeile“ |
| 15 | `k=a\` (Dateiende) | Warnung `dangling-continuation` |
| 16 | `key` | `key` → `` |
| 17 | `k==v` | `k` → `=v` |
| 18 | `k\tv` | `k` → `v` |
| 19 | `\#notcomment=1` | `#notcomment` → `1` |
| 20 | `k=😀` (in gradle.properties) | Hinweis `non-latin1`; Diagnose-Spalte in UTF-16 korrekt |

## 6. Profil `gradle.properties`

Gilt für `gradle.properties` im Projekt- und Modulordner sowie `~/.gradle/gradle.properties`. Key-Menge ist
**offen** (eigene Projekt-Properties sind erlaubt) → unbekannte Keys nur melden, wenn sie wie Tippfehler eines
bekannten Keys aussehen (Präfix `org.gradle.`/`android.`/`kotlin.` + Levenshtein ≤ 2 → „meintest du …?“).

### `org.gradle.*` (Gradle 8/9)

| Key | Typ | Hinweis |
|---|---|---|
| `org.gradle.jvmargs` | string (JVM-Args) | Default `-Xmx512m -XX:MaxMetaspaceSize=384m` |
| `org.gradle.daemon` | bool | Default `true` |
| `org.gradle.daemon.idletimeout` | int (ms) | |
| `org.gradle.parallel` | bool | |
| `org.gradle.caching` | bool | |
| `org.gradle.caching.debug` | bool | |
| `org.gradle.configuration-cache` | bool | ab Gradle 8.1 stabil |
| `org.gradle.configuration-cache.problems` | enum `fail`/`warn` | |
| `org.gradle.configureondemand` | bool | inkubierend, mit Configuration Cache nicht sinnvoll → Hinweis |
| `org.gradle.console` | enum `auto`/`plain`/`rich`/`verbose`/`colored` | |
| `org.gradle.logging.level` | enum `quiet`/`warn`/`lifecycle`/`info`/`debug` | |
| `org.gradle.warning.mode` | enum `all`/`fail`/`summary`/`none` | |
| `org.gradle.workers.max` | int ≥ 1 | |
| `org.gradle.priority` | enum `low`/`normal` | |
| `org.gradle.vfs.watch` | bool | |
| `org.gradle.java.home` | Pfad | Windows-Pfad-Falle wie §7 |
| `org.gradle.java.installations.paths` | Pfadliste (Komma) | |
| `org.gradle.java.installations.auto-download` | bool | |
| `org.gradle.debug` | bool | |
| `org.gradle.unsafe.configuration-cache` | bool | **deprecated** → Ersatz `org.gradle.configuration-cache` (Quick-Fix) |
| `org.gradle.unsafe.configuration-cache-problems` | enum | **deprecated** → `org.gradle.configuration-cache.problems` |

### `android.*` (AGP 8.x/9.x)

Typ fast immer `bool`. Status je AGP-Version:

| Key | Status |
|---|---|
| `android.useAndroidX` | AGP 9: Default `true` → Eintrag `=true` redundant (Hinweis) |
| `android.enableJetifier` | nur nötig für alte Support-Library-Abhängigkeiten; `true` kostet Build-Zeit → Hinweis |
| `android.nonTransitiveRClass` | seit AGP 8.0 Default `true` → `=true` redundant |
| `android.nonFinalResIds` | seit AGP 8.0 Default `true` → `=true` redundant |
| `android.defaults.buildfeatures.buildconfig` | seit AGP 8.0 Default `false`; **deprecated** → `buildFeatures { buildConfig = true }` im Modul |
| `android.defaults.buildfeatures.aidl` | **in AGP 9.0 entfernt** → Error `removed-key`, Ersatz `buildFeatures { aidl = true }` |
| `android.defaults.buildfeatures.renderscript` | **in AGP 9.0 entfernt** → Error, Ersatz `buildFeatures { renderScript = true }` |
| `android.defaults.buildfeatures.resvalues` | AGP 9: Default `false` (vorher `true`) |
| `android.defaults.buildfeatures.shaders` | AGP 9: Default `false` (vorher `true`) |
| `android.r8.integratedResourceShrinking` | **AGP 9: Fehler, wenn gesetzt** → `removed-key` |
| `android.enableNewResourceShrinker.preciseShrinking` | **AGP 9: Fehler, wenn gesetzt** → `removed-key` |
| `android.newDsl` | AGP 9: Default `true`; `=false` ist Opt-out, **deprecated**, entfällt mit AGP 10 → Warnung |
| `android.builtInKotlin` | AGP 9: Default `true`; `=false` ist Opt-out → Hinweis |
| `android.uniquePackageNames` | AGP 9: Default `true` |
| `android.dependency.useConstraints` | AGP 9: Default `false` (vorher `true`) |
| `android.enableAppCompileTimeRClass` | AGP 9: Default `true` |
| `android.sdk.defaultTargetSdkToCompileSdkIfUnset` | AGP 9: Default `true` |
| `android.onlyEnableUnitTestForTheTestedBuildType` | AGP 9: Default `true` |
| `android.default.androidx.test.runner` | AGP 9: Default `true` |
| `android.proguard.failOnMissingFiles` | AGP 9: Default `true` |
| `android.r8.optimizedResourceShrinking` | AGP 9: Default `true` |
| `android.r8.strictFullModeForKeepRules` | AGP 9: Default `true` |
| `android.r8.proguardAndroidTxt.disallowed` | AGP 9: Default `true` |
| `android.r8.globalOptionsInConsumerRules.disallowed` | AGP 9: Default `true` |
| `android.sourceset.disallowProvider` | AGP 9: Default `true` |
| `android.custom.shader.path.required` | AGP 9: Default `true` |
| `android.enableR8.fullMode` | `false` = ProGuard-Kompatibilitätsmodus |
| `android.useNewJarCreator`, `android.disableAutomaticComponentCreation`, `android.enableBuildCache`, `android.enableR8`, `android.enableD8` | seit AGP 7/8 erzwungen oder entfernt → `deprecated-key`/`removed-key`, Zeile entfernen |

Das Profil muss die AGP-Version kennen, um „redundant“ vs. „nötig“ zu unterscheiden: aus
`gradle/libs.versions.toml` (`agp = "…"`) oder `build.gradle(.kts)` (`com.android.application` … `version`)
best effort lesen; unbekannt → nur `removed-key` für AGP-9-Fehler-Flags als Warnung statt Error.

### `kotlin.*` (Auswahl)

`kotlin.code.style` (`official`/`obsolete`), `kotlin.incremental` (bool), `kotlin.daemon.jvmargs` (string),
`kotlin.mpp.androidSourceSetLayoutVersion` (deprecated), `kotlin.native.ignoreDisabledTargets` (bool),
`ksp.useKSP2` (bool).

## 7. Profil `local.properties`

Von Android Studio erzeugt, **nicht ins VCS** (Hinweis, wenn kein `.gitignore`-Eintrag existiert – optional).

| Key | Typ | Regel |
|---|---|---|
| `sdk.dir` | Pfad | Pflicht für CLI-Builds ohne `ANDROID_HOME` (fehlt → Hinweis) |
| `ndk.dir` | Pfad | **deprecated** (seit AGP 4.x) → Warnung + Tag `DEPRECATED`; Ersatz `android.ndkVersion` bzw. `android.ndkPath` im Modul |
| `cmake.dir` | Pfad | erlaubt |
| `flutter.sdk`, `flutter.buildMode`, `flutter.versionName`, `flutter.versionCode` | Flutter | erlaubt |

**Windows-Backslash-Falle**: `sdk.dir=C:\Users\me\AppData\Local\Android\Sdk` wird von Java zu
`C:UsersmeAppDataLocalAndroidSdk` (jeder `\` verschwindet). Noch schlimmer: `C:\users\…` enthält `\u` →
`malformed-unicode-escape`, Build bricht ab. Richtig ist, was Android Studio schreibt:
`sdk.dir=C\:\\Users\\me\\AppData\\Local\\Android\\Sdk` (Doppelpunkt-Maskierung optional) oder Vorwärts-
schrägstriche `C:/Users/me/...`.

Erkennung `unescaped-windows-path` (für alle Pfad-Keys: `sdk.dir`, `ndk.dir`, `cmake.dir`,
`org.gradle.java.home`, `flutter.sdk`, `storeFile`): Rohwert enthält einen Backslash, dem weder ein weiterer
Backslash folgt noch einer vorausgeht, **und** der Wert sieht nach Pfad aus (`^[A-Za-z]:` oder `\\` am Anfang).
Quick-Fixes: (1) jeden einzelnen `\` verdoppeln und `:` nach dem Laufwerksbuchstaben maskieren (preferred),
(2) `\` → `/`.

Pfad existiert nicht (nur wenn der Server lokal läuft und der Pfad absolut ist) → Hinweis.

## 8. Profil `gradle/wrapper/gradle-wrapper.properties`

Geschlossene Key-Menge → unbekannte Keys sind Warnungen.

| Key | Typ | Regel |
|---|---|---|
| `distributionBase` | enum `GRADLE_USER_HOME`/`PROJECT` | |
| `distributionPath` | string | |
| `distributionUrl` | URL | **Pflicht**; Muster `https\://services.gradle.org/distributions/gradle-<ver>-(bin|all).zip`; `http` → Warnung; `\:` ist korrekt (Escape), unmaskiertes `:` ebenfalls gültig |
| `distributionSha256Sum` | 64 Hex | Format prüfen; fehlt → Hinweis (Supply-Chain) |
| `zipStoreBase` | enum wie `distributionBase` | |
| `zipStorePath` | string | |
| `networkTimeout` | int (ms) | |
| `validateDistributionUrl` | bool | |

Hover auf `distributionUrl`: Gradle-Version extrahieren und anzeigen. Kein Netzwerkzugriff aus dem LSP.

## 9. Profil `keystore.properties`

Konvention (nicht von AGP gelesen, sondern vom eigenen `build.gradle(.kts)`): `storeFile` (Pfad, relativ zum
Modul), `storePassword`, `keyAlias`, `keyPassword`.

- Fehlende der vier Keys → Warnung.
- Datei liegt im Repo ohne `.gitignore`-Eintrag → Warnung „Secrets im VCS“ (Werte **nie** in Hover, Logs oder
  Diagnosen ausgeben, nur maskiert `••••`).
- `storeFile` mit Windows-Pfad → §7-Regel.
- Nachgestellter Whitespace in Passwörtern → Warnung (unsichtbar, häufigster Signierfehler).

## 10. I18n-Bundles

Erkennung: `<basis>.properties` plus `<basis>_<lang>[_<REGION>].properties` im selben Ordner (z. B.
`messages.properties`, `messages_de.properties`, `messages_de_CH.properties`).

- Keys der Locale-Datei, die in der Basis fehlen → `i18n-extra-key`; fehlende Übersetzungen →
  `i18n-missing-key` (Information, an Datei-Anfang oder per Code-Lens).
- `MessageFormat`-Platzhalter `{0}`, `{1,number}` müssen je Key in allen Locales dieselbe Menge sein → Warnung.
- Einfache Anführungszeichen in `MessageFormat`-Texten müssen verdoppelt werden (`don''t`), sonst fallen
  Platzhalter weg → Hinweis, wenn ein Wert Platzhalter **und** ein einzelnes `'` enthält.
- Kodierung siehe §4 (UTF-8 seit Java 9 für Bundles).
