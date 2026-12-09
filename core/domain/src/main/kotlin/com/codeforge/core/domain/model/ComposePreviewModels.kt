/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.model

/** Hell/Dunkel-Wahl der Vorschau; AUTO übernimmt `uiMode` aus der @Preview-Annotation (sonst hell). */
enum class PreviewThemeMode { AUTO, LIGHT, DARK }

/** Ausgewertete Parameter einer `@Preview(...)`-Annotation (nur die, die der Renderer berücksichtigt). */
data class PreviewOptions(
    val showBackground: Boolean = false,
    /** ARGB, z. B. 0xFF000000; `null` = Standard je nach Hell/Dunkel. */
    val backgroundColor: Long? = null,
    val widthDp: Int? = null,
    val heightDp: Int? = null,
    /** `true` bei `uiMode = UI_MODE_NIGHT_YES`, `false` bei NIGHT_NO, `null` = nicht angegeben. */
    val darkMode: Boolean? = null,
    /** `name = "…"` der Annotation (Beschriftung des Chips). */
    val name: String? = null,
    val fontScale: Float? = null,
    /** `locale = "de"` / `"de-CH"` / `"ar"` (Sprache und Schreibrichtung). */
    val locale: String? = null,
    /** Klasse aus `@PreviewParameter(Klasse::class)`: die Vorschau zeigt die Funktion je Wert des Providers. */
    val parameterProvider: String? = null,
    /** `limit` aus `@PreviewParameter` (höchstens so viele Werte). */
    val parameterLimit: Int? = null
)

/**
 * Eine `@Composable`-Funktion im Quelltext: Name, Startzeile, ob `@Preview` vorhanden ist, ob sie Parameter hat (nur parameterlose sind renderbar) und die Vorschau-Optionen.
 */
data class ComposableCandidate(
    val functionName: String,
    val hasPreviewAnnotation: Boolean,
    val startLine: Int,
    /**
     * `true`, wenn die Funktion Parameter hat, die die Vorschau nicht füllen kann. Ein einzelner Parameter mit
     * `@PreviewParameter` zählt nicht (die Werte liefert der Provider, siehe [PreviewOptions.parameterProvider]).
     */
    val hasParameters: Boolean = false,
    val options: PreviewOptions = PreviewOptions(),
    /** Nummer der Variante bei mehreren `@Preview` bzw. Multipreview-Annotationen (0 = erste). */
    val variant: Int = 0,
    /** Anzahl der Varianten derselben Funktion. */
    val variantCount: Int = 1
) {
    /** Eindeutiger Schlüssel (Funktion + Variante) für Auswahl und Listen. */
    val key: String get() = if (variant == 0) functionName else "$functionName#$variant"

    /** Beschriftung: Name der Variante, bei mehreren Varianten mit Funktionsnamen davor. */
    val label: String
        get() = if (variantCount <= 1) options.name ?: functionName else "$functionName · ${options.name ?: "#${variant + 1}"}"
}

/**
 * Ergebnis eines Vorschau-Renderings: PNG-Bytes (`null` bei Fehler), kompilierte Dateien und ob wegen eines Problems das Ersatz-Theme verwendet wurde ([fallbackReason]).
 */
data class PreviewRenderResult(
    val functionName: String,
    val imageBytes: ByteArray?,
    val compiledFiles: List<String> = emptyList(),
    val isFallbackTheme: Boolean = false,
    val fallbackReason: String? = null,
    /** Wie das Bild entstand (kompiliert oder interpretiert). */
    val engine: PreviewEngine = PreviewEngine.COMPILED,
    /** Dauer der Vorschau in Millisekunden (inkl. Kompilieren bzw. Interpretieren und Rendern). */
    val durationMs: Long = 0,
    /** Hinweis, warum der Interpreter nicht genutzt werden konnte (Rückfall auf kompiliert). */
    val engineNote: String? = null,
    /** Klassen und Ressourcen kamen aus einem aktuellen Gradle-Build des Projekts. */
    val usesBuildOutputs: Boolean = false
)

/** Weg, auf dem eine Vorschau entsteht. */
enum class PreviewEngine { COMPILED, INTERPRETED }
