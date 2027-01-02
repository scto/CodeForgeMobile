package com.codeforge.core.domain.config

/** Typ eines Editor-Schlüssels in settings.json/workspace.json → `editor`. */
enum class EditorKeyType { BOOLEAN, NUMBER, TEXT, CHOICE }

/**
 * Ein Schlüssel des Abschnitts `editor`.
 *
 * @property key Name in der Datei (ohne `editor.`); für Plugins `editor.<key>`
 * @property type Werttyp
 * @property default Vorgabe der App als JSON-Text (`true`, `14`, `"sora"`)
 * @property title kurze Beschreibung (deutsch, erscheint als Kommentar und in der Konfiguration)
 * @property range erlaubter Zahlenbereich bei [EditorKeyType.NUMBER]
 * @property options erlaubte Werte bei [EditorKeyType.CHOICE]
 */
data class EditorConfigKey(
    val key: String,
    val type: EditorKeyType,
    val default: String,
    val title: String,
    val range: IntRange? = null,
    val options: List<String> = emptyList(),
)

/**
 * Alle Editor-Einstellungen, die settings.json/workspace.json (`editor`) und Plugins (`editor.<key>`) setzen können.
 * Eine Tabelle für Datei-Vorlage, Konfigurationsansicht und Übernahme in die App-Einstellungen, damit sie nicht
 * auseinanderlaufen. Schlüssel sind positiv benannt (`minimap`, nicht `minimapDisabled`).
 */
object EditorConfigKeys {
    /** Setzt die Formatierung beim Speichern für Kotlin, Java, XML und JSON zugleich. */
    const val FORMAT_ON_SAVE = "formatOnSave"

    /** Alle Schlüssel in der Reihenfolge der Vorlage. */
    val ALL: List<EditorConfigKey> = listOf(
        // Schrift und Darstellung
        num("fontSize", 14, 6..48, "Schriftgröße (sp)"),
        EditorConfigKey("fontFamily", EditorKeyType.TEXT, "\"\"", "Schriftart (leer = JetBrains Mono)"),
        bool("ligatures", true, "Schrift-Ligaturen"),
        num("lineSpacingPercent", 100, 50..300, "Zeilenabstand in Prozent"),
        bool("lineNumbers", true, "Zeilennummern"),
        bool("pinLineNumbers", false, "Zeilennummern beim waagerechten Scrollen fixieren"),
        bool("lineNumberClickSelectsLine", false, "Tippen auf die Zeilennummer markiert die Zeile"),
        bool("currentLineHighlight", true, "Aktuelle Zeile hervorheben"),
        bool("indentGuides", true, "Einrückungslinien"),
        bool("rainbowBrackets", true, "Farbige Klammerpaare"),
        bool("showNonPrintable", false, "Unsichtbare Zeichen zeigen"),
        bool("colorPreviews", true, "Farbvorschau bei Farbwerten"),
        num("rulerColumn", 0, 0..400, "Lineal-Spalte (0 = aus)"),
        bool("minimap", true, "Minimap"),
        bool("scrollbars", true, "Bildlaufleisten"),
        bool("stickyScroll", true, "Mitlaufende Kopfzeilen (Klassen, Funktionen)"),
        num("stickyScrollMaxLines", 3, 1..10, "Höchstzahl mitlaufender Kopfzeilen"),
        // Umbruch, Einrückung, Eingabe
        bool("wordWrap", false, "Zeilenumbruch"),
        bool("wordWrapText", false, "Zeilenumbruch in .txt-Dateien"),
        num("tabSize", 4, 1..16, "Tabulatorbreite"),
        bool("hardTabs", false, "Echte Tabulatoren statt Leerzeichen"),
        bool("autoClosePairs", true, "Klammern und Anführungszeichen automatisch schließen"),
        bool("backspaceDeletesTab", true, "Rücktaste löscht eine ganze Einrückungsstufe"),
        bool("deleteEmptyLineFast", true, "Leere Zeile mit einer Rücktaste entfernen"),
        bool("icuWordSelection", true, "Wortauswahl nach Sprachregeln (ICU)"),
        bool("keyboardSuggestions", false, "Wortvorschläge der Tastatur"),
        bool("hideSoftKeyboardWithHardwareKeyboard", false, "Bildschirmtastatur bei Hardware-Tastatur ausblenden"),
        bool("desktopShortcuts", true, "Tastenkürzel wie am Desktop (Strg+S, Strg+F …)"),
        bool("doubleShiftPalette", false, "Zweimal Umschalt öffnet die Befehlspalette"),
        bool("symbolBar", true, "Symbolleiste über der Tastatur"),
        // Cursor und Gesten
        bool("cursorAnimation", true, "Cursor-Animation"),
        bool("cursorBlink", true, "Blinkender Cursor"),
        bool("magnifier", true, "Lupe beim Verschieben des Cursors"),
        bool("pinchZoom", true, "Zoomen mit zwei Fingern"),
        bool("hoverOnTap", true, "Hover-Karte beim Antippen eines Symbols"),
        // Code-Intelligenz
        bool("codeFolding", true, "Code-Faltung"),
        bool("foldMarksAsLines", false, "Gefaltete Bereiche als Linie statt Symbol"),
        bool("inlayHints", true, "Inlay-Hinweise (Typen, Parameternamen)"),
        bool("treeSitter", true, "Tree-sitter für Hervorhebung und Struktur"),
        bool("projectIndexing", true, "Projekt indexieren (Suche, Navigation)"),
        num("lspMaxSessions", 3, 1..10, "Gleichzeitige Sprachserver"),
        num("lspIdleTimeoutMinutes", 10, 1..120, "Unbenutzte Sprachserver nach Minuten beenden"),
        bool("javaToKotlin", true, "Java beim Einfügen in Kotlin umwandeln (J2K)"),
        bool("xmlToCompose", true, "XML-Layouts nach Compose umwandeln (X2C)"),
        // Formatieren und Dateien
        bool(FORMAT_ON_SAVE, false, "Beim Speichern formatieren (Kotlin, Java, XML, JSON zugleich)"),
        bool("formatOnSave.kotlin", false, "Kotlin beim Speichern formatieren"),
        bool("formatOnSave.java", false, "Java beim Speichern formatieren"),
        bool("formatOnSave.xml", false, "XML beim Speichern formatieren"),
        bool("formatOnSave.json", false, "JSON beim Speichern formatieren"),
        bool("formatOnPaste", false, "Beim Einfügen formatieren"),
        bool("readOnlyDefault", false, "Dateien schreibgeschützt öffnen"),
        EditorConfigKey("engine", EditorKeyType.CHOICE, "\"sora\"", "Editor-Widget", options = listOf("sora", "xedit", "sweet")),
    )

    /** Schlüssel nach Name. */
    val BY_KEY: Map<String, EditorConfigKey> = ALL.associateBy { it.key }

    /** Zeile für die Datei-Vorlage: `// "fontSize": 14,   // Schriftgröße (sp) – 6–48`. */
    fun templateLine(entry: EditorConfigKey): String {
        val hint = when {
            entry.range != null -> " – ${entry.range.first}–${entry.range.last}"
            entry.options.isNotEmpty() -> " – " + entry.options.joinToString(" | ")
            else -> ""
        }
        return "// \"${entry.key}\": ${entry.default},   // ${entry.title}$hint"
    }
}

private fun bool(key: String, default: Boolean, title: String) = EditorConfigKey(key, EditorKeyType.BOOLEAN, "$default", title)
private fun num(key: String, default: Int, range: IntRange, title: String) =
    EditorConfigKey(key, EditorKeyType.NUMBER, "$default", title, range)
