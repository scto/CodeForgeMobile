# SweetEditorCompose in CodeForgeMobile

Quelle: [lumkit/SweetEditorCompose](https://github.com/lumkit/SweetEditorCompose) (Module `editor` und `highlight`),
Lizenz **AGPL-3.0** (`libs/sweeteditor/LICENSE`). Native Kerne: SweetEditor und SweetLine (FinalScave) aus den
Maven-AARs `io.github.lumkit:sweeteditor-compose-android-jni` und `sweetline-compose-android-jni` 0.1.7.

CodeForgeMobile steht unter GPL-3.0; §13 der GPLv3 erlaubt die Verbindung mit AGPLv3-Code. Der übernommene Teil
behält seine AGPL-Bedingungen.

## Warum Quellen statt Maven

Die veröffentlichten Artefakte brauchen Kotlin 2.4.20 und Compose Multiplatform 1.12.1; die App baut mit Kotlin 2.2.
Die Kotlin-Quellen (commonMain + jniMain + androidMain) werden deshalb als reines Android-Modul `:libs:sweeteditor`
übernommen und mit der App kompiliert; `expect`/`actual` fallen dabei weg.

## Aktualisieren

```bash
git clone https://github.com/lumkit/SweetEditorCompose /tmp/sweet
# AARs (…-android-jni-<version>.aar) nach /tmp/sweetaar laden
python3 third_party/sweeteditor/vendor.py /tmp/sweet /tmp/sweetaar
```

`patches/` enthält die Anpassungen (Syntaxen aus Android-Assets statt Compose-Resources). Stand: `UPSTREAM_COMMIT`.

## Einschränkungen (Stufe 1)

- Native Bibliotheken nur für arm64-v8a und x86_64; auf anderen Geräten zeichnet Sora.
- Angebunden: Hervorhebung (SweetLine, 18 Sprachen), Themes aus den App-Farben, Zeilennummern, Faltung, Suche,
  Diagnosen und Inlay-Hints. Vervollständigung, Hover, Lesezeichen, Minimap und Tree-sitter folgen.
