# AIDL – Sprachregeln und Import-Auflösung

Referenz für die semantischen Prüfungen und den Resolver des AIDL-Language-Servers. Quelle der Regeln ist das
Verhalten des AOSP-`aidl`-Compilers (`system/tools/aidl`) und der Android-Doku zu AIDL/Stable AIDL.

## Inhalt

1. Dateiaufbau
2. Typsystem
3. Richtungs-Tags `in` / `out` / `inout`
4. `oneway`
5. Transaktions-IDs
6. Parcelable, Union, Enum, Konstanten
7. Annotationen (`@nullable`, `@Backing`, `@VintfStability`, weitere)
8. Import- und Typauflösung
9. Quellwurzeln: Gradle
10. Quellwurzeln: AOSP `Android.bp`
11. Testfälle (Kurzliste)

---

## 1. Dateiaufbau

```
package com.example.media;              // optional, aber praktisch immer vorhanden; genau einmal, zuerst
import com.example.media.Track;         // 0..n, nur voll qualifiziert, kein Wildcard-Import
@VintfStability                          // Annotationen vor der Deklaration
oneway interface IPlayer { … }           // genau EINE Top-Level-Deklaration je Datei
```

- Dateiname = Name der Top-Level-Deklaration + `.aidl`; Verzeichnis relativ zur Quellwurzel = Paket
  (`com/example/media/IPlayer.aidl`). Abweichung → `package-path-mismatch` (Fehler).
- Verschachtelte Typen sind erlaubt (`parcelable Outer { parcelable Inner { … } }`, auch in Interfaces); Zugriff
  als `Outer.Inner`, Import als `com.example.Outer.Inner`.
- Kommentare `//` und `/* */`; Javadoc `/** */` wird in generierten Code übernommen (für Hover nutzbar).

## 2. Typsystem

| Kategorie | Typen | Richtung | `@nullable` |
|---|---|---|---|
| Primitive | `boolean byte char int long float double` | nur `in` (implizit) | nein |
| Zeichenketten | `String`, `CharSequence` (nur Java/unstrukturiert) | nur `in` (implizit) | ja |
| Binder | `IBinder`, beliebiges AIDL-`interface` | nur `in` (implizit) | ja |
| Dateideskriptoren | `FileDescriptor`, `ParcelFileDescriptor` | Tag Pflicht; `in` empfohlen | ja |
| Arrays | `T[]` (Primitive, String, Parcelable, IBinder, …), `T[N]` nur mit `@FixedSize`-Kontext | Tag Pflicht | ja |
| Container | `List<T>`, `Map<String, V>` (untypisiert `List`/`Map` nur in unstrukturiertem/Java-Code, Warnung) | Tag Pflicht | ja |
| Parcelable | strukturiert (`parcelable X { … }`) oder unstrukturiert (`parcelable X;`) | Tag Pflicht | ja |
| Union | `union U { … }` | Tag Pflicht | ja |
| Enum | `@Backing(type="…") enum E { … }` | nur `in` (verhält sich wie Primitiv) | nein |
| Holder | `ParcelableHolder` | nur als Feld in Parcelables | – |
| `void` | nur Rückgabetyp | – | – |

Eingebaut (ohne Import nutzbar): alle Primitive, `void`, `String`, `CharSequence`, `List`, `Map`, `IBinder`,
`FileDescriptor`, `ParcelFileDescriptor`, `ParcelableHolder`. Alles andere braucht Import oder liegt im selben
Paket.

## 3. Richtungs-Tags `in` / `out` / `inout`

Bedeutung (Binder-Marshalling): `in` = Daten fließen nur zum Service; `out` = Service füllt ein vom Aufrufer
bereitgestelltes Objekt, das nach der Rückkehr zurückkopiert wird; `inout` = beides (doppelte Kosten).

Regeln:

1. **Nicht-primitive Parameter brauchen ein explizites Tag** → sonst `missing-direction` (Fehler).
   Betroffen: Parcelables, Unions, Arrays aller Art (auch `int[]`), `List`, `Map`, `FileDescriptor`,
   `ParcelFileDescriptor`. Quick-Fix: `in ` einfügen (preferred), alternativ `out `/`inout `.
2. **`out`/`inout` sind verboten** auf Primitiven, Enums, `String`, `CharSequence`, `IBinder` und Interfaces
   → `invalid-direction` (Fehler); diese Typen sind unveränderlich bzw. Referenzen. Ein explizites `in` ist
   erlaubt (redundant, höchstens Hinweis).
3. `out` auf **unstrukturierten** Parcelables ist erlaubt; auf Arrays fester Länge ebenso.
4. Richtungs-Tags gibt es nur bei Methodenparametern – nicht bei Feldern, Rückgabetypen oder Konstanten
   (`direction-not-allowed`).
5. In `oneway`-Methoden sind nur `in`-Parameter erlaubt (siehe 4).

Beispiele:

```aidl
void ok1(in Track t, out Track[] result, inout Bundle b);
void ok2(int a, String s, IBinder cb, in int[] raw);
void bad1(Track t);          // missing-direction
void bad2(out String s);     // invalid-direction
void bad3(inout int x);      // invalid-direction
```

## 4. `oneway`

- `oneway` an einer Methode oder am Interface (`oneway interface I { … }` → gilt für alle Methoden; ein
  zusätzliches `oneway` an einer Methode ist dann redundant, Warnung).
- Aufruf kehrt sofort zurück, keine Antwort-Parcel:
  - Rückgabetyp muss `void` sein → `oneway-return` (Fehler). Fixes: Rückgabetyp → `void`; oder `oneway`
    entfernen (nur bei Methoden-`oneway`; bei Interface-`oneway` Hinweis statt Fix).
  - Parameter dürfen nicht `out`/`inout` sein → `oneway-out-param` (Fehler). Fix: Tag zu `in` ändern.
- Für lokale (gleicher Prozess) Aufrufe ist `oneway` synchron – kein Diagnosegrund, nur Hover-Hinweis.

## 5. Transaktions-IDs

- Ohne explizite IDs: Methode an Position `i` (0-basiert, Deklarationsreihenfolge im Interface) erhält den
  Transaktionscode `IBinder.FIRST_CALL_TRANSACTION + i` = `1 + i`.
- Mit expliziten IDs: `void foo() = 5;` → Code `FIRST_CALL_TRANSACTION + 5` = `6`. Gültiger Bereich der
  angegebenen ID: `0 … 16777214` (Codes bis `LAST_CALL_TRANSACTION = 0x00ffffff`).
- **Alle oder keine** Methoden eines Interfaces haben IDs → sonst `mixed-ids` (Fehler).
- IDs müssen eindeutig sein → `duplicate-id` (Fehler, beide Stellen markieren, `relatedInformation`).
- Reserviert (Stable AIDL, versionierte Interfaces): `getInterfaceVersion` = `16777214`,
  `getInterfaceHash` = `16777213` (als Code `LAST_CALL_TRANSACTION - 1` bzw. `- 2`). Nutzer-IDs, die damit
  kollidieren, sind Fehler (`reserved-id`).
- Stabilität: Bei `@VintfStability` bzw. eingefrorenen Versionen dürfen Methoden nur **angehängt** werden;
  Umsortieren ändert IDs ohne explizite Nummern → Hover/Inlay-Hint mit dem berechneten Code hilft beim Review.

Berechnung für Hover/Inlay-Hints: `code = 1 + (explicit_id.unwrap_or(index))`.

## 6. Parcelable, Union, Enum, Konstanten

**Strukturiertes Parcelable**
```aidl
parcelable Track {
    String id;                 // Felder: Typ Name [= Default];
    @nullable String title;
    long durationMs = 0;
    Kind kind = Kind.AUDIO;
    const int MAX = 10;        // Konstanten erlaubt (int/long/String/…)
}
```
Felder ohne Richtungs-Tag; Defaultwerte müssen zum Typ passen; doppelte Feldnamen → Fehler.

**Unstrukturiertes Parcelable** (Forward-Declaration einer Java/C++-Klasse): `parcelable Bundle;` optional mit
`cpp_header "…"`, `ndk_header "…"`, `rust_type "…"`. Nicht in `@VintfStability`/Stable-AIDL-Graphen erlaubt
(außer mit `@JavaOnlyStableParcelable`/`@NdkOnlyStableParcelable`).

**Union**
```aidl
union Payload { int number; String text; byte[] raw; }
```
Mindestens ein Feld (`empty-union`); das erste Feld ist der Default-Zustand und muss einen Default haben können.

**Enum**
```aidl
@Backing(type="byte") enum Kind { AUDIO, VIDEO = 5, OTHER }
```
Werte zählen ab 0 bzw. ab dem letzten expliziten Wert + 1; müssen in den Backing-Typ passen.

**Konstanten in Interfaces**: `const int VERSION = 1;` und `const String NAME = "x";` – andere Typen nur
`int`, `long`, `float`, `double`, `byte`, `boolean`, `char`, `String`.

## 7. Annotationen

| Annotation | Ziel | Regel / Prüfung |
|---|---|---|
| `@nullable` | Parameter, Rückgabetyp, Feld | nicht auf Primitiven/Enums (`nullable-primitive`); `@nullable(heap=true)` nur für rekursive Parcelables (Rust/C++) |
| `@Backing(type="byte"\|"int"\|"long")` | `enum` | Pflicht an jedem Enum (`backing-type`); andere Typen ungültig; Enumeratoren müssen passen |
| `@VintfStability` | interface, parcelable, union, enum | alle verwendeten benutzerdefinierten Typen müssen ebenfalls `@VintfStability` sein (`vintf-stability`); keine unstrukturierten Parcelables; in `Android.bp` `stability: "vintf"` erwartet (Hinweis, wenn fehlt) |
| `@utf8InCpp` | `String`-Typen | nur auf `String`/`String[]`/`List<String>` |
| `@FixedSize` | parcelable, union | Felder nur Primitive/Enums/feste Arrays/andere `@FixedSize`-Typen |
| `@JavaOnlyStableParcelable`, `@NdkOnlyStableParcelable` | unstrukturiertes parcelable | erlaubt Nutzung in Stable AIDL |
| `@Descriptor(value="…")` | interface | überschreibt Descriptor |
| `@Hide`, `@SuppressWarnings(value={…})`, `@UnsupportedAppUsage`, `@JavaPassthrough(annotation="…")`, `@JavaDerive(equals=true, toString=true)`, `@RustDerive(…)`, `@EnforcePermission(…)`, `@RequiresNoPermission`, `@PermissionManuallyEnforced`, `@PropagateAllowBlocking`, `@SensitiveData` | diverse | bekannt → keine Diagnose; Parameter syntaktisch prüfen |

Unbekannte Annotation → `unknown-annotation` (Fehler, der Compiler lehnt sie ab).

## 8. Import- und Typauflösung

Reihenfolge für einen Typnamen `N` in Datei mit Paket `P`:

1. Eingebaute Typen (Abschnitt 2) → fertig, keine Definition.
2. `N` ist qualifiziert (`a.b.C` oder `a.b.C.Inner`) → direkt im Index suchen.
3. Ein Import endet auf `.N` (bzw. bei `N = Outer.Inner` auf `.Outer`) → dessen qualifizierter Name.
4. Typ im selben Paket: `P.N` im Index.
5. Verschachtelter Typ im umgebenden Typ der aktuellen Datei.
6. Sonst `unknown-type` (Fehler) bzw. für die Importzeile selbst `unresolved-import`.

Weitere Regeln: doppelte Imports → Warnung; ungenutzte Imports → Warnung (Quick-Fix entfernen); zwei Imports
mit gleichem einfachen Namen → Fehler.

Import → Datei: qualifizierten Namen in Pfad umsetzen (`com.example.Bar` → `com/example/Bar.aidl`) und gegen
jede Quellwurzel prüfen; bei verschachtelten Typen schrittweise Suffix abschneiden (`com/example/Outer.aidl`
für `com.example.Outer.Inner`). Index-Einträge haben Vorrang vor Platte (offene, ungespeicherte Dokumente).

## 9. Quellwurzeln: Gradle

- Standard-Layout: `<modul>/src/<sourceSet>/aidl`, `sourceSet` ∈ `main`, `debug`, `release`, Flavors,
  Kombinationen (`freeDebug`), `test`, `androidTest`. Alle vorhandenen Verzeichnisse sind Wurzeln.
- Abweichende Pfade aus `build.gradle(.kts)` lesen (best effort, Regex):
  `sourceSets { main { aidl.srcDirs("src/main/idl") } }` bzw. `aidl.setSrcDirs(listOf(…))` /
  `aidl.srcDirs = ['…']`.
- AIDL muss im Modul aktiviert sein (`buildFeatures { aidl = true }` ab AGP 8) – fehlt das, Hinweis-Diagnose
  im Workspace-Log, keine Fehler.
- Modulabhängigkeiten (`implementation(project(":core"))`) → deren `src/main/aidl` ebenfalls als Wurzel
  aufnehmen; AARs aus dem Gradle-Cache (`aidl/`-Ordner im AAR) optional.
- Module finden: jedes Verzeichnis mit `build.gradle(.kts)` unter den Workspace-Ordnern; `build/`, `.gradle/`,
  `node_modules/` überspringen.

## 10. Quellwurzeln: AOSP `Android.bp`

Blueprint-Dateien sind JSON-ähnlich (Module `typ { key: value, … }`), Kommentare `//` und `/* */`, Listen
mit Trailing-Komma. Ein kleiner eigener Parser (Tokenizer + rekursiver Abstieg) reicht; keine Variablen-
Auswertung über Dateigrenzen nötig.

```bp
aidl_interface {
    name: "android.hardware.foo",
    vendor_available: true,
    srcs: ["android/hardware/foo/*.aidl"],
    local_include_dir: "aidl",          // Wurzel = <dir von Android.bp>/aidl
    imports: ["android.hardware.common-V2"],
    stability: "vintf",
    backend: { rust: { enabled: true } },
    versions_with_info: [{ version: "1", imports: [] }],
}

java_library {
    name: "foo-lib",
    srcs: ["src/**/*.java", "aidl/**/*.aidl"],
    aidl: {
        local_include_dirs: ["aidl"],
        include_dirs: ["frameworks/native/aidl/binder"],   // relativ zur AOSP-Wurzel
    },
}

filegroup { name: "foo-aidl", srcs: ["x/**/*.aidl"], path: "x" }
```

Auflösung:

- `aidl_interface`: Wurzel = `<bp-dir>/<local_include_dir>` (fehlt es: `<bp-dir>`). `srcs` sind relativ zu
  `<bp-dir>`; Globs `*`/`**` unterstützen. `imports: ["name-V2"]` → anderes `aidl_interface` mit `name`
  (Versionssuffix `-V<n>` abschneiden) im Workspace-Index der Blueprint-Module → dessen Wurzel aufnehmen.
  Eingefrorene Versionen liegen unter `<bp-dir>/aidl_api/<name>/<version>/` – nur lesen, nicht als primäre
  Definition bevorzugen (`current` bzw. die Quellwurzel gewinnt).
- `aidl.local_include_dirs`: relativ zu `<bp-dir>`; `aidl.include_dirs`: relativ zur AOSP-Wurzel (Verzeichnis
  mit `build/soong` oder `.repo`; fehlt sie, Workspace-Wurzel annehmen).
- `filegroup` mit `path`: Wurzel = `<bp-dir>/<path>`.
- `stability: "vintf"` ↔ `@VintfStability`: Typ ohne Annotation in einem vintf-Modul → Hinweis.

## 11. Testfälle (Kurzliste)

```aidl
package com.example;
import com.example.Bar;
interface IOk { void a(in Bar b); int b(int x, String s); oneway void c(in Bar b); }   // keine Diagnose
interface IDir { void a(Bar b); void b(out String s); void c(inout int x); }           // 3 Fehler
oneway interface IOne { int a(); void b(out Bar b); }                                   // 2 Fehler
interface IIds { void a() = 1; void b(); }                                              // mixed-ids
interface IDup { void a() = 1; void b() = 1; }                                          // duplicate-id
@Backing(type="byte") enum E { A = 200 }                                                // Wert passt nicht
union U { }                                                                             // empty-union
```

Gradle-Fixture: `app/src/main/aidl/com/example/{IFoo,Bar}.aidl` – `goto_definition` auf `Bar` in IFoo →
`Bar.aidl`, Range = Name in `parcelable Bar`.
AOSP-Fixture: `hardware/foo/Android.bp` mit `local_include_dir: "aidl"` und
`hardware/foo/aidl/android/hardware/foo/IFoo.aidl` → Wurzel `hardware/foo/aidl`.
