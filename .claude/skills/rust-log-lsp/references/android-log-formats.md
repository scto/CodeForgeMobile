# Android-Logformate – Muster für den Log-LSP

Muster als Beschreibung + Beispiel. Im Hotpath **keine Regex**: Präfix-Checks, `memchr` und ein gemeinsamer
`AhoCorasick`-Automat für die Anker (fett markiert). Regex nur für die Detailzerlegung einer einzelnen, schon
klassifizierten Zeile (Hover, Link-Auflösung).

## Inhalt

1. Logcat-Zeilenformate
2. Ringbuffer-Marker und Sonderzeilen
3. Java/Kotlin-Crashes und Stacktraces
4. Auflösung von Frames auf Workspace-Dateien
5. NDK-Tombstones
6. Signale und Codes (Hover-Texte)
7. ANR
8. Gradle-, Kotlinc-, Javac-, AAPT2-, R8-Fehler
9. Block-Automat
10. Anker-Liste für Aho-Corasick

---

## 1. Logcat-Zeilenformate

Level-Buchstaben: `V` Verbose, `D` Debug, `I` Info, `W` Warn, `E` Error, `F` Fatal, `A` Assert (alt), `S` Silent
(nur Filter).

| Format (`logcat -v …`) | Aufbau | Beispiel |
|---|---|---|
| `threadtime` (Standard) | `MM-DD HH:MM:SS.mmm␣PID␣TID␣L␣TAG␣␣: msg` – PID/TID rechtsbündig, Spaltenbreite variiert | `12-10 22:33:01.123  4321  4350 E AndroidRuntime: FATAL EXCEPTION: main` |
| `threadtime` + `-v year` | `YYYY-MM-DD …` | `2026-12-10 22:33:01.123  4321  4350 E …` |
| `threadtime` + `-v uid` | UID-Spalte vor PID (Name oder Zahl) | `12-10 22:33:01.123 u0_a123  4321  4350 E …` |
| `brief` | `L/TAG(␣␣PID): msg` | `E/AndroidRuntime( 4321): FATAL EXCEPTION: main` |
| `time` | `MM-DD HH:MM:SS.mmm L/TAG(␣PID): msg` | `12-10 22:33:01.123 E/AndroidRuntime( 4321): …` |
| `tag` | `L/TAG: msg` | `E/AndroidRuntime: FATAL EXCEPTION: main` |
| `process` | `L(␣PID) msg␣␣(TAG)` | `E( 4321) FATAL EXCEPTION: main  (AndroidRuntime)` |
| `thread` | `L(␣PID:␣TID) msg` | `E( 4321: 4350) FATAL EXCEPTION: main` |
| `long` | `[ MM-DD HH:MM:SS.mmm PID: TID L/TAG ]` dann Nachricht auf Folgezeilen, Leerzeile als Trenner | `[ 12-10 22:33:01.123  4321: 4350 E/AndroidRuntime ]` |
| Android Studio | `YYYY-MM-DD HH:MM:SS.mmm␣␣PID-TID␣␣TAG␣␣package␣␣L␣␣msg` | `2026-12-10 22:33:01.123  4321-4350  AndroidRuntime  com.example  E  FATAL EXCEPTION: main` |

Erkennung pro Zeile (billig):

- `threadtime`/`time`: Byte 0–1 Ziffern, Byte 2 `-`, Byte 5 Leerzeichen, Bytes 8/11 `:`; `-v year` mit 4 Ziffern.
- `brief`/`tag`: Byte 0 ∈ `VDIWEFA`, Byte 1 `/`.
- Tag-Ende in `threadtime`: erstes `: ` nach dem Level (`memchr::memmem`). Tags dürfen Leerzeichen enthalten,
  daher **nicht** am ersten Leerzeichen trennen.
- Nachricht = alles nach `: `. Mehrzeilige Nachrichten erscheinen als **mehrere Zeilen mit identischem Präfix**
  (gleicher Zeitstempel/PID/TID/Tag) – Stacktraces in Logcat sind genau so aufgebaut.
- Format pro Datei raten (erste 200 erkannten Zeilen, Mehrheit), aber je Zeile tolerant bleiben (gemischte Dateien).

## 2. Ringbuffer-Marker und Sonderzeilen

- `--------- beginning of main` / `system` / `crash` / `events` / `radio` / `kernel` / `security` / `stats`
  → Abschnitts-Symbol (`SymbolKind::NAMESPACE`), Folding bis zum nächsten Marker. **`beginning of crash`** ist ein
  starkes Signal: Blöcke darin bevorzugt melden.
- `--------- switch to main` (bei mehreren Puffern im Wechsel) → kein neuer Abschnitt, nur Markierung.
- `logcat: … read: unexpected EOF!` / `chatty  : uid=… identical 12 lines` / `expire N lines` → Hinweis „Log
  unvollständig / gekürzt“ (Hover), keine Fehler-Diagnose.
- `--------- beginning of kernel` + `<6>[ 123.456] …` (dmesg) → als Rohzeilen behandeln.

## 3. Java/Kotlin-Crashes und Stacktraces

Ein App-Absturz in Logcat (alle Zeilen mit Tag `AndroidRuntime`, Level `E`):

```
E AndroidRuntime: FATAL EXCEPTION: main
E AndroidRuntime: Process: com.example.app, PID: 4321
E AndroidRuntime: java.lang.RuntimeException: Unable to start activity ComponentInfo{com.example.app/com.example.app.MainActivity}: java.lang.NullPointerException
E AndroidRuntime: 	at android.app.ActivityThread.performLaunchActivity(ActivityThread.java:3782)
E AndroidRuntime: 	at android.app.ActivityThread.main(ActivityThread.java:8177)
E AndroidRuntime: Caused by: java.lang.NullPointerException: Attempt to invoke virtual method 'int java.lang.String.length()' on a null object reference
E AndroidRuntime: 	at com.example.app.MainActivity.onCreate(MainActivity.kt:42)
E AndroidRuntime: 	at android.app.Activity.performCreate(Activity.java:8595)
E AndroidRuntime: 	... 12 more
```

- Blockstart: **`FATAL EXCEPTION:`** (`FATAL EXCEPTION: main`, `FATAL EXCEPTION IN SYSTEM PROCESS: …`),
  Thread-Name danach. Folgezeile **`Process: <pkg>, PID: <n>`**.
- Exception-Zeile: `<fqcn>(: <message>)?` – erste Zeile nach `Process:`.
- Frames: Nachricht beginnt mit Tab oder Leerzeichen + **`at `**. Frame-Grammatik:
  `at <fqcn>.<method>(<source>)` mit `<source>` ∈ `File.kt:42` | `File.java:42` | `Unknown Source` |
  `Unknown Source:12` | `Native Method` | `SourceFile:12` (R8 ohne Mapping) | `D8$$SyntheticClass:0`.
  Methodennamen können `$`, `-`, `<init>`, `<clinit>`, Lambdas (`onCreate$lambda$0`) enthalten.
- **`Caused by: <fqcn>(: msg)?`** → Kind-Symbol; die Ursache mit dem ersten **App-Frame** ist für die
  Diagnose-Nachricht am wichtigsten („NullPointerException in MainActivity.kt:42“).
- **`... N more`** → Ende eines Frame-Laufs (gemeinsame Frames weggelassen).
- **`Suppressed: <fqcn>`** (eingerückt mit Tab) → Kind-Symbol.
- Blockende: erste Zeile, die nicht mehr zum selben Tag/PID gehört und kein Frame/`Caused by`/`...` ist; spätestens
  bei **`Force finishing activity`** (ActivityManager) oder **`Sending signal. PID: … SIG: 9`**.
- Nicht-fatal, aber typisch: `W System.err: java.io.IOException …` + `W System.err: 	at …` → Warn-Block
  (Diagnose-Schwere Warning, optional).
- Kotlin-Coroutines: `kotlinx.coroutines.…` Frames, `(Coroutine boundary)` → als Frame behandeln, nicht verlinken.
- Reine Stacktraces ohne Logcat-Präfix (z. B. aus Tests/Gradle): Zeile beginnt mit `\tat ` bzw. `Exception in
  thread "main" java.lang.IllegalStateException` → gleicher Automat ohne Präfixprüfung.

## 4. Auflösung von Frames auf Workspace-Dateien

- `(MainActivity.kt:42)` → Basename `MainActivity.kt`, Zeile **42 (1-basiert) → LSP `line: 41`**, `character: 0`.
- Paket aus dem FQCN (`com.example.app`) → Pfadsuffix `com/example/app/MainActivity.kt` bevorzugen.
  Kotlin-Dateien müssen nicht im Paketordner liegen → Fallback: nur Basename.
- Kotlin: Top-Level-Funktionen stehen in `MainActivityKt` (Klassenname mit `Kt`), Datei bleibt `MainActivity.kt`.
- Inner/Lambda-Klassen (`MainActivity$onCreate$1`) → äußere Klasse.
- Quellwurzeln: `**/src/<sourceSet>/{java,kotlin}`, KMP `**/src/<target>Main/kotlin`; `build/`, `.gradle/`,
  `.idea/` überspringen.
- Gradle/Kotlinc-Pfade sind absolut (`file:///home/u/proj/app/src/…`); liegen sie nicht im Workspace (anderer
  Rechner/CI), Pfad ab `/src/` bzw. Modulname abgleichen.
- Obfuskierte Frames (`a.b.c(SourceFile:12)`) → nur mit `mapping.txt` (R8) zuordenbar; Hinweis im Hover.

## 5. NDK-Tombstones

Logcat-Variante (Tag `DEBUG`, Level `F`) oder Datei `/data/tombstones/tombstone_NN`:

```
*** *** *** *** *** *** *** *** *** *** *** *** *** *** *** ***
Build fingerprint: 'google/oriole/oriole:14/AP2A.240805.005/12025142:user/release-keys'
Revision: 'MP1.0'
ABI: 'arm64'
Timestamp: 2026-12-10 22:33:01.123456789+0100
Process uptime: 12s
Cmdline: com.example.app
pid: 4321, tid: 4350, name: RenderThread  >>> com.example.app <<<
uid: 10123
signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0000000000000000
Cause: null pointer dereference
    x0  0000000000000000  x1  0000007fe5a1b2c0  …
backtrace:
      #00 pc 000000000004e8c0  /data/app/~~x/com.example.app-y/lib/arm64/libnative.so (Java_com_example_app_Native_crash+24) (BuildId: 3f5c…)
      #01 pc 0000000000355e30  /apex/com.android.art/lib64/libart.so (art_quick_generic_jni_trampoline+144)
```

- Blockstart: **`*** *** *** *** *** *** *** *** *** *** *** *** *** *** *** ***`**.
- Wichtige Zeilen: `pid: N, tid: N, name: X  >>> proc <<<`, **`signal N (SIGxxx), code N (CODE)`**,
  `fault addr`, `Abort message: '…'` (bei SIGABRT, oft die eigentliche Ursache), `Cause: …` (neuere Android-
  Versionen, z. B. „null pointer dereference“, „stack pointer is in a non-existent map; likely due to stack
  overflow“).
- Abschnitte (Folding, Kind-Symbole): `backtrace:`, `stack:`, `memory near xN:`, `code around pc:`,
  `memory map (N entries):`, `open files:`, `--- --- ---` (Thread-Trenner), `----- end -----`.
- Frames: `#NN pc <hex> <path> (<symbol>+<off>)? (BuildId: <hex>)?`. App-eigene Libs (`/data/app/…/lib/…`)
  hervorheben; Verlinkung auf C/C++-Quellen nur mit Symbolisierung (`ndk-stack`/`llvm-symbolizer`) – Hover-Hinweis.
- Ende: `----- end -----`, nächste Logzeile mit anderem Tag oder Leerzeile nach `memory map`.

## 6. Signale und Codes (Hover-Texte)

| Signal | Nr. | Codes | Bedeutung (Hover) |
|---|---|---|---|
| `SIGSEGV` | 11 | `SEGV_MAPERR` (1): Adresse nicht gemappt – meist Null-/Dangling-Pointer, Use-after-free, Stack-Overflow; `SEGV_ACCERR` (2): Zugriffsrechte verletzt (z. B. Schreiben in Read-only/Code); `SEGV_MTEAERR`/`SEGV_MTESERR` (8/9): MTE-Tag-Fehler (async/sync) | Ungültiger Speicherzugriff |
| `SIGABRT` | 6 | `SI_TKILL` (-6), `SI_QUEUE` | Prozess hat sich selbst abgebrochen (`abort()`, `__fortify_fail`, `CHECK`-Fehler, unbehandelte C++-Exception, ART-`JNI DETECTED ERROR`) – `Abort message` lesen |
| `SIGBUS` | 7 | `BUS_ADRALN` (1): falsch ausgerichteter Zugriff; `BUS_ADRERR` (2): nicht existierende physische Adresse, oft gekürzte gemappte Datei; `BUS_OBJERR` (3) | Bus-Fehler |
| `SIGILL` | 4 | `ILL_ILLOPC` (1), `ILL_ILLOPN` (2), … | Ungültige Instruktion (falsche ABI, `__builtin_trap`, Speicherkorruption im Code) |
| `SIGFPE` | 8 | `FPE_INTDIV` (1): Ganzzahl-Division durch 0; `FPE_FLTDIV` (3) | Arithmetikfehler |
| `SIGTRAP` | 5 | `TRAP_BRKPT` (1), `TRAP_TRACE` (2) | Breakpoint/`__builtin_trap` (auf arm64 oft absichtlicher Abbruch) |
| `SIGSYS` | 31 | `SYS_SECCOMP` (1) | Verbotener Systemaufruf (seccomp-Filter) |
| `SIGKILL` | 9 | – | Vom System beendet (LMK, `am force-stop`, ANR) – kein Tombstone |

Hover zeigt: Signalname + Nummer, Code-Erklärung, `fault addr`-Einordnung (`0x0`…`0xfff` → Null-Dereferenz),
nächster Schritt („Backtrace mit `ndk-stack -sym obj/local/arm64-v8a` symbolisieren“).

## 7. ANR

Logcat (Tag `ActivityManager`, Level `E`):

```
E ActivityManager: ANR in com.example.app (com.example.app/.MainActivity)
E ActivityManager: PID: 4321
E ActivityManager: Reason: Input dispatching timed out (… Waited 5001ms for MotionEvent)
E ActivityManager: Parent: com.example.app/.MainActivity
E ActivityManager: Load: 12.3 / 10.1 / 9.8
E ActivityManager: CPU usage from 0ms to 5012ms later …
```

- Blockstart **`ANR in `**; Diagnose-Nachricht = Prozess + `Reason:`.
- Gründe (Hover): `Input dispatching timed out` (Main-Thread > 5 s blockiert), `executing service`
  (Service-Callback zu langsam), `Broadcast of Intent` (BroadcastReceiver > 10 s/60 s),
  `ContentProvider not responding`, `Context.startForegroundService() did not then call Service.startForeground()`.
- Trace-Dateien (`/data/anr/traces.txt`, `anr_*`): `----- pid 4321 at 2026-12-10 22:33:01 -----`,
  `Cmd line: com.example.app`, Threads `"main" prio=5 tid=1 Blocked`, Zeilen `  | state=…`,
  `  at com.example.app.MainActivity.onCreate(MainActivity.kt:42)`, `  - waiting to lock <0x0a1b> … held by thread 12`,
  Ende `----- end 4321 -----`. Thread-Blöcke als Kind-Symbole + Folding; `"main"` mit Zustand `Blocked`/
  `Waiting`/`Native` als Diagnose hervorheben.

## 8. Gradle-, Kotlinc-, Javac-, AAPT2-, R8-Fehler

| Quelle | Muster | Beispiel |
|---|---|---|
| Task-Kopf | **`> Task :<path>[ <OUTCOME>]`**, OUTCOME ∈ `UP-TO-DATE`, `NO-SOURCE`, `SKIPPED`, `FROM-CACHE`, **`FAILED`** | `> Task :app:compileDebugKotlin FAILED` |
| Kotlin 2.x/1.9 | **`e: `**/`w: ` + `file:///abs/File.kt:L:C ` + Text | `e: file:///p/app/src/main/java/com/example/app/MainActivity.kt:42:13 Unresolved reference 'foo'.` |
| Kotlin alt | `e: /abs/File.kt: (L, C): Text` | `e: /p/app/…/MainActivity.kt: (42, 13): Unresolved reference: foo` |
| Javac | `/abs/File.java:L: error: Text` + Codezeile + `^`-Zeile | `/p/app/…/Util.java:12: error: cannot find symbol` |
| AAPT2 | **`AAPT: error:`** nach Pfad/Zeile | `ERROR: /p/app/src/main/res/layout/main.xml:12: AAPT: error: attribute android:foo not found.` |
| Ressourcen-Merger | `[path] /abs/res/values/strings.xml:3:5 … Error:` / `Resource compilation failed` | |
| KSP/KAPT | `e: [ksp] /abs/File.kt:12: …` / `error: [Dagger/MissingBinding] …` | |
| R8/D8 | `ERROR: R8: Missing class com.foo.Bar` / `Missing classes detected while running R8` | |
| Zusammenfassung | **`FAILURE: Build failed with an exception.`**, `* What went wrong:`, `* Try:`, `* Exception is:`, **`BUILD FAILED in 12s`**, `BUILD SUCCESSFUL in 3s`, `N actionable tasks: …` | |
| Deprecation | `Deprecated Gradle features were used in this build, making it incompatible with Gradle 10.` | Warnung |

- Blöcke: `> Task … FAILED` bis zum nächsten `> Task` oder `FAILURE:`/`BUILD FAILED` (Folding + Symbol);
  `* What went wrong:` bis zur nächsten `* `-Zeile.
- Zeilen/Spalten 1-basiert → LSP 0-basiert (`:42:13` → `line 41, character 12`).
- Diagnose je `e:`-/`error:`-Zeile, aggregiert pro Task; Nachricht = Fehlertext, `relatedInformation` → Quelldatei.

## 9. Block-Automat

```
Zustand Idle
  FATAL EXCEPTION            → Crash(start)
  *** *** *** …              → Tombstone(start)
  ANR in                     → Anr(start)
  ----- pid N at             → AnrTrace(start)
  > Task … FAILED            → TaskFailed(start)
  FAILURE: Build failed      → BuildFailure(start)
  e: / error: / AAPT: error  → einzelner BuildError (Block aus 1–3 Zeilen inkl. ^-Zeile)
Crash: Frame/Caused by/...more/Suppressed/Process:/Exception-Zeile → weiter; sonst Ende (Block schließen, neu klassifizieren)
Tombstone: bis ----- end ----- oder Tag-/Formatwechsel
Anr: bis Zeile ohne ActivityManager-Präfix
TaskFailed: bis nächstes > Task / FAILURE / BUILD FAILED
```

- In Logcat-Formaten gehören Folgezeilen zum Block nur bei **gleicher PID** (bei `threadtime` auch gleichem Tag)
  – andere Prozesse schreiben dazwischen. Zwischengeschobene fremde Zeilen beenden den Block nicht, sie werden
  übersprungen (Range bleibt zusammenhängend, Symbol enthält sie).
- Jeder Block: `{ kind, start_line, end_line, title, severity, primary_frame: Option<FrameRef> }` – 32 Bytes,
  kein `String` außer `title` (aus dem Quelltext geschnitten oder `Box<str>`).

## 10. Anker-Liste für Aho-Corasick

`FATAL EXCEPTION`, `Caused by: `, `Suppressed: `, `\tat `, `    at `, `... `, `Process: `,
`*** *** *** *** *** *** *** *** *** *** *** *** *** *** *** ***`, `signal `, `Abort message: `, `backtrace:`,
`ANR in `, `Reason: `, `----- pid `, `----- end `, `> Task `, ` FAILED`, `FAILURE: `, `BUILD FAILED`,
`* What went wrong:`, `e: `, `w: `, `: error: `, `AAPT: error`, `ERROR: R8`, `--------- beginning of `,
`Force finishing activity`, `chatty  : `.

Mit `MatchKind::LeftmostFirst` und `ascii_case_insensitive(false)`; die Zeilenklasse ergibt sich aus Anker +
Position (z. B. `e: ` nur am Zeilenanfang bzw. nach dem Logcat-Präfix).
