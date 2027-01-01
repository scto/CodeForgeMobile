# sora-editor (Fork mit Code-Folding)

CodeForgeMobile nutzt sora-editor aus dem Fork
[scto/codeforgemobile-sora-editor](https://github.com/scto/codeforgemobile-sora-editor) (0.24.7 mit Code-Folding,
Gutter-Faltmarken, Faltellipse). Der Fork ist nicht auf Maven Central; die gebauten Artefakte liegen hier unter
`maven/` und werden über ein lokales Maven-Repository eingebunden (`settings.gradle.kts`, nur Gruppe
`io.github.rosemoe`). Version: `0.24.7-cfm.1`.

`cfm.patch` passt den Fork beim Bauen an die App an:

| Änderung | Grund |
|---|---|
| Kotlin-Sprach-/API-Version 2.2 statt 2.4 | Die App kompiliert mit Kotlin 2.2.21 und kann Metadaten von 2.4 nicht lesen |
| `kotlin-stdlib` 2.2.21, `kotlin.stdlib.default.dependency=false` | gleiche Kotlin-Laufzeit wie die App |
| Signieren nur mit `CFM_SIGN=true`, feste Version `0.24.7-cfm.2` | lokales Bauen ohne Schlüssel und CI-SNAPSHOT |

compileSdk 37 und Build-Tools 37 übernimmt der Fork unverändert (die App kompiliert ebenfalls gegen 37).

Neu gegenüber `cfm.1` (Fork-Commit in `FORK_COMMIT`): Lesezeichen im Rand (`BookmarkContainer`), Syntax-Cache passend zum
sichtbaren Bereich (`ViewportAwareSpans`), Erweiterungs-API und Gruppen im Textaktionsfenster, Schutz vor veralteten
Tree-sitter-Bereichen, sicheres Schließen der Tree-sitter-Sprache, begrenzter Umgebungstext für die Tastatur.

Neu bauen (z. B. nach Änderungen am Fork):

```bash
ANDROID_HOME=/pfad/zum/sdk third_party/sora-editor/build.sh            # Commit aus FORK_COMMIT
ANDROID_HOME=/pfad/zum/sdk third_party/sora-editor/build.sh <commit>   # anderer Stand des Forks
```

Danach bei inhaltlichen Änderungen die Version in `cfm.patch` (`artifactVersion`) und in
`feature/editor/build.gradle.kts` erhöhen. Lizenz: LGPL 2.1 (wie sora-editor).
