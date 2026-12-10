# Smali/Dalvik – Regeln für den Smali-LSP

Grundlage: Dalvik-Bytecode- und Instruktionsformat-Spezifikation (source.android.com, „Dalvik bytecode“,
„Dalvik executable instruction formats“) und die Syntax von smali/baksmali (JesusFreke/Google, apktool).

## Inhalt

1. Dateiaufbau und Direktiven
2. Registermodell (`.registers`, `.locals`, `p`→`v`)
3. Typdeskriptoren und Prototypen
4. Instruktionsformate und Registerbreiten
5. Wide-Werte (`J`/`D`)
6. `invoke-*`
7. Labels, Sprünge, `.catch`, Payloads
8. Weitere Prüfungen
9. Testtabelle

---

## 1. Dateiaufbau und Direktiven

```smali
.class public final Lcom/example/Foo;          # genau einmal, zuerst
.super Ljava/lang/Object;                       # Pflicht (außer java/lang/Object)
.source "Foo.kt"                                # optional
.implements Ljava/lang/Runnable;               # 0..n

.field private static final TAG:Ljava/lang/String; = "Foo"
.field private count:I

.method public constructor <init>()V
    .registers 1                                # oder .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method
```

- Weitere Direktiven: `.annotation <visibility> <Typ>` … `.end annotation`, `.subannotation` … `.end subannotation`,
  `.param pN[, "name"]` (optional mit Annotation-Block und `.end param`), `.local vN, "name":Typ[, "sig"]`,
  `.end local vN`, `.restart local vN`, `.line N`, `.prologue`, `.epilogue`, `.source "…"`,
  `.enum`, `.array-data N` … `.end array-data`, `.packed-switch <first>` … `.end packed-switch`,
  `.sparse-switch` … `.end sparse-switch`, `.catch`, `.catchall`.
- Kommentare beginnen mit `#` bis Zeilenende (nicht in Strings).
- Methodenkopf: `.method <access-flags>* <name>(<params>)<return>`; Zugriffs-Flags u. a. `public private
  protected static final synchronized bridge varargs native abstract strictfp synthetic constructor
  declared-synchronized`. `abstract`/`native` → kein Code, keine `.registers`/`.locals` erlaubt.

## 2. Registermodell

- Eine Methode hat `total` Register `v0 … v(total−1)`.
- **`ins`** = Parameter-Wörter: `this` (1, wenn **nicht** `static`) + Summe der Breiten der Parameter.
  Breite: `J` und `D` = **2**; alles andere = 1 – **auch `[J` und `[D`** (Array-Referenz = 1 Wort).
- Die Parameter liegen in den **letzten** `ins` Registern: `locals = total − ins`.
- `.registers N` → `total = N`. `.locals L` → `total = L + ins`. Nie beide; eine von beiden ist bei Methoden mit
  Code Pflicht. `.registers N` mit `N < ins` → Fehler.
- **Aliasing**: `pK` ≡ `v(locals + K)` = `v(L + K)`. Bei nicht-statischen Methoden ist `p0` = `this`.
- Ein Wide-Parameter belegt zwei `p`-Register: Parameter `J` bei `p1` belegt `p1` und `p2`; der nächste Parameter
  ist `p3`.
- `pK` mit `K ≥ ins` → Fehler; `vN` mit `N ≥ total` → Fehler. Maximal 65535 Register.

Beispiel: `.method public foo(IJ[DLjava/lang/String;)V` mit `.locals 3`

| Wort | Parameter | p | v |
|---|---|---|---|
| 0 | this (`Lcom/example/Foo;`) | p0 | v3 |
| 1 | `I` | p1 | v4 |
| 2–3 | `J` | p2, p3 | v5, v6 |
| 4 | `[D` | p4 | v7 |
| 5 | `Ljava/lang/String;` | p5 | v8 |

`ins = 6`, `total = 9`. Als `static`: `ins = 5`, `p0` = `I` = `v3`, `p1/p2` = `J`, …

## 3. Typdeskriptoren und Prototypen

| Deskriptor | Java |
|---|---|
| `V` | void (nur Rückgabe) |
| `Z` `B` `S` `C` `I` `J` `F` `D` | boolean byte short char int long float double |
| `Lpkg/Name;` | `pkg.Name`; Inner Class `Lpkg/Outer$Inner;` → `pkg.Outer.Inner` (bzw. `Outer$Inner`) |
| `[T` | `T[]`, bis 255 Dimensionen; `[V` ist ungültig |

- Prototyp `(<param-deskriptoren ohne Trenner>)<return>`: `(IJ[Ljava/lang/String;)Z` →
  `boolean (int, long, String[])`.
- Member-Referenzen: Methode `Lpkg/Foo;->bar(IJ)[Ljava/lang/String;` → `String[] pkg.Foo.bar(int, long)`;
  Feld `Lpkg/Foo;->count:I` → `int pkg.Foo.count`. Namen dürfen `$`, `-`, `<init>`, `<clinit>` und
  Unicode-Buchstaben enthalten (obfuskierter Code) – den Lexer dafür nicht auf ASCII beschränken.
- Fehler: fehlendes `;`, leerer Klassenname `L;`, unbekannter Buchstabe, `V` als Parameter.

## 4. Instruktionsformate und Registerbreiten

Registerbreite = maximal adressierbarer Index: 4 Bit → `v0..v15`, 8 Bit → `v0..v255`, 16 Bit → `v0..v65535`.
**Geprüft wird der `v`-Index nach `p`-Umrechnung** (`p3` mit `locals = 16` → `v19` → zu groß für 4 Bit).

| Format | Registerbreiten | Opcodes (Auswahl, smali-Namen) |
|---|---|---|
| 10x | – | `nop`, `return-void` |
| 12x | A:4, B:4 | `move`, `move-wide`, `move-object`, `array-length`, `neg-*`, `not-*`, `int-to-*`, `long-to-*`, `float-to-*`, `double-to-*`, alle `*/2addr` (`add-int/2addr` …) |
| 11n | A:4 | `const/4` |
| 11x | A:8 | `move-result`, `move-result-wide`, `move-result-object`, `move-exception`, `return`, `return-wide`, `return-object`, `monitor-enter`, `monitor-exit`, `throw` |
| 22x | A:8, B:16 | `move/from16`, `move-wide/from16`, `move-object/from16` |
| 32x | A:16, B:16 | `move/16`, `move-wide/16`, `move-object/16` |
| 21s / 21h / 31i / 51l | A:8 | `const/16`, `const/high16`, `const`, `const-wide/16`, `const-wide/32`, `const-wide/high16`, `const-wide` |
| 21c | A:8 | `const-string`, `const-class`, `check-cast`, `new-instance`, `sget*`, `sput*`, `const-method-handle`, `const-method-type` |
| 31c | A:8 | `const-string/jumbo` |
| 22c | A:4, B:4 | `instance-of`, `new-array`, `iget`, `iget-wide`, `iget-object`, `iget-boolean/-byte/-char/-short`, `iput*` |
| 23x | A:8, B:8, C:8 | `cmpl-float`, `cmpg-float`, `cmpl-double`, `cmpg-double`, `cmp-long`, `aget*`, `aput*`, Binärops `add-int` … `rem-double` |
| 22b | A:8, B:8 | `*-int/lit8` |
| 22s | A:4, B:4 | `*-int/lit16` (`add-int/lit16`, `rsub-int` …) |
| 22t | A:4, B:4 | `if-eq`, `if-ne`, `if-lt`, `if-ge`, `if-gt`, `if-le` |
| 21t | A:8 | `if-eqz`, `if-nez`, `if-ltz`, `if-gez`, `if-gtz`, `if-lez` |
| 10t / 20t / 30t | – | `goto`, `goto/16`, `goto/32` |
| 31t | A:8 | `fill-array-data`, `packed-switch`, `sparse-switch` (Label auf Payload) |
| 35c | bis 5 × 4 | `invoke-virtual`, `invoke-super`, `invoke-direct`, `invoke-static`, `invoke-interface`, `filled-new-array`, `invoke-custom` |
| 3rc | Start:16, Anzahl ≤ 255 | `*/range`-Varianten |
| 45cc / 4rcc | wie 35c / 3rc | `invoke-polymorphic`, `invoke-polymorphic/range` |

Diagnose-Text mit Vorschlag: 12x → `…/from16`; 22c/22t/12x-Arithmetik → Wert vorher in ein niedriges Register
`move…/from16` kopieren; 35c → `…/range`.

## 5. Wide-Werte (`J`/`D`)

- Ein Wide-Wert belegt `vN` und `vN+1`; `vN+1 < total` muss gelten.
- Wide-Opcodes: `move-wide*`, `move-result-wide`, `return-wide`, `const-wide*`, `aget-wide`/`aput-wide`,
  `iget-wide`/`iput-wide`, `sget-wide`/`sput-wide`, `cmp-long` (Operanden B/C), `cmpl/cmpg-double` (B/C),
  `*-long`, `*-double` (inkl. `/2addr`), Konvertierungen von/nach `long`/`double` (jeweils die Wide-Seite).
- Bei 4-Bit-Formaten muss nur `vN` in 4 Bit passen (`v15` + `v16` als Paar ist in 12x zulässig, da nur `A`
  codiert wird) – aber `vN+1` muss existieren.
- `return-wide`/`return` müssen zum Rückgabetyp passen (`J`/`D` ↔ `-wide`, Referenz ↔ `-object`, `V` ↔
  `return-void`).

## 6. `invoke-*`

- Syntax: `invoke-virtual {v1, v2, v3}, Lpkg/Foo;->bar(IJ)V`; Range: `invoke-virtual/range {v10 .. v13}, …`;
  leer: `{}` (nur `invoke-static` ohne Parameter).
- **Anzahl Register = Parameter-Wörter des Prototyps + 1 (Receiver), außer bei `invoke-static`/`invoke-custom`.**
  Wide-Parameter zählen doppelt und müssen als **zwei aufeinanderfolgende Register** übergeben werden
  (`{p0, v4, v5}` für `(J)V` mit Receiver).
- Nicht-`/range`: höchstens 5 Register, **jedes ≤ v15** (nach `p`-Umrechnung). Typischer Fehler:
  `invoke-virtual {p0, p1}` in einer Methode mit `.locals 16` → `p0 = v16`.
- `/range`: aufsteigend zusammenhängend (`{v3 .. v5}`, auch `{p0 .. p2}`), Start ≤ 65535, Anzahl ≤ 255,
  Endregister < `total`.
- `invoke-direct` für `<init>`/private, `invoke-static` für statische, `invoke-super`, `invoke-interface` nur auf
  Interfaces – workspace-weit prüfbar, sonst nicht melden.
- Nach `invoke-*`/`filled-new-array` darf direkt `move-result*` folgen; `move-result*` an anderer Stelle →
  Warnung.

## 7. Labels, Sprünge, `.catch`, Payloads

- Label-Definition: Zeile `:name` (Name `[A-Za-z0-9_$-]+`). Gültigkeitsbereich: **die umschließende Methode**.
- Verwendung: `goto :l`, `if-* …, :l`, `packed-switch vAA, :pswitch_data_0`, `fill-array-data vAA, :array_0`,
  in `.catch`, in Switch-Payloads (`:pswitch_0`). Undefiniert → Fehler, doppelt → Fehler, unbenutzt → Hinweis.
- `.catch Ljava/io/IOException; {:try_start_0 .. :try_end_0} :catch_0` und
  `.catchall {:try_start_0 .. :try_end_0} :catchall_0`: alle drei Labels müssen in der Methode existieren,
  Start vor Ende; der Handler beginnt typischerweise mit `move-exception vAA` (Warnung, wenn nicht).
- Payloads `.packed-switch 0x0` … `.end packed-switch`, `.sparse-switch` (`0x5 -> :sswitch_0`),
  `.array-data 4` … `.end array-data` stehen am Methodenende hinter einem Label; Einträge sind Labels bzw. Werte.
- Rename eines Labels ändert Definition und alle Verwendungen **nur innerhalb derselben `.method`**.

## 8. Weitere Prüfungen

- `.end method` fehlt → Fehler am Methodenkopf, Methode endet beim nächsten `.method`.
- Code nach `return*`/`throw`/`goto` ohne Label davor → Hinweis „unerreichbar“.
- Methoden ohne `return*`/`throw`/`goto` am Ende → Fehler „fällt aus der Methode“.
- `const/4` Literal −8…7, `const/16` −32768…32767, `/lit8` −128…127, `/lit16` 16 Bit → sonst Fehler.
- Doppelte Methoden (Name + Prototyp) oder Felder (Name + Typ) in einer Klasse → Fehler.
- `.class`-Deskriptor ↔ Dateipfad (`smali/com/example/Foo.smali` ↔ `Lcom/example/Foo;`) abweichend → Hinweis
  (apktool benennt bei Kollisionen um).

## 9. Testtabelle

| # | Situation | Erwartung |
|---|---|---|
| 1 | `.method public foo(IJ)V` + `.locals 2` | `ins = 4` (this, I, J×2), `total = 6`, `p0 = v2`, `p1 = v3`, `p2/p3 = v4/v5` |
| 2 | `.method public static foo(IJ)V` + `.locals 2` | `ins = 3`, `p0 = v2` (int), `p1/p2 = v3/v4` |
| 3 | `.method public foo([J[D)V` + `.locals 0` | `ins = 3` (Arrays Breite 1), `p1 = v1`, `p2 = v2` |
| 4 | `.registers 20`, `move-object v0, v18` | Fehler `register-width` (12x, 4 Bit) |
| 5 | `.registers 20`, `move-object/from16 v0, v18` | ok |
| 6 | `.locals 16` (nicht statisch), `invoke-virtual {p0, p1}, …(I)V` | Fehler: `p0 = v16`, `p1 = v17` > v15 |
| 7 | wie 6 mit `invoke-virtual/range {p0 .. p1}` | ok |
| 8 | `iget v0, p0, …` mit `.locals 16` | Fehler (22c B = `v16`) |
| 9 | `if-eq v1, v17, :l` | Fehler (22t) |
| 10 | `if-eqz v200, :l` | ok (21t, 8 Bit) |
| 11 | `goto :nope` ohne `:nope` | Fehler `undefined-label` |
| 12 | `:a` in Methode 1 und 2 | ok; Rename in Methode 1 ändert Methode 2 nicht |
| 13 | `.catch …{:try_start_0 .. :try_end_0} :catch_0` ohne `:catch_0` | Fehler `catch-range` |
| 14 | `invoke-static {v0, v1}, LA;->f(J)V` | ok (Wide-Paar) |
| 15 | `invoke-static {v0}, LA;->f(J)V` | Fehler `invoke-arity` |
| 16 | `move-wide v0, v2` bei `.registers 3` | Fehler `wide-pair` (v3 existiert nicht) |
| 17 | `Lpkg/Foo;->bar(IJ)[Ljava/lang/String;` | Hover `String[] pkg.Foo.bar(int, long)` |
