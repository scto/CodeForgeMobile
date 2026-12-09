/**
 * Modul: :core:data
 * @author Thomas Schmid
 */
package com.codeforge.core.data.repository

import com.codeforge.core.domain.model.ComposableCandidate
import com.codeforge.core.domain.model.PreviewOptions
import com.codeforge.core.domain.repository.ComposeSourceAnalyzer
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Heuristischer, zeilenbasierter Scanner — kein vollständiger Kotlin-Parser. Erkennt
 * `@Composable`-annotierte Funktionsdeklarationen anhand vorangehender Annotationszeilen.
 * Ausreichend für Editor-Live-Erkennung (Abschnitt 4 des Skills), aber nicht robust
 * gegen mehrzeilige Annotationsparameter oder stark verschachtelte KDoc-Blöcke.
 */
@Singleton
class ComposeSourceAnalyzerImpl @Inject constructor() : ComposeSourceAnalyzer {

    private val nonPreviewAnnotations = setOf("PreviewTest", "PreviewParameter")
    private val functionRegex = Regex("""^(?:(?:public|private|internal)\s+)?fun\s+([A-Za-z_][A-Za-z0-9_]*)\s*\(""")
    private val annotationClassRegex = Regex("""^(?:(?:public|private|internal)\s+)?annotation\s+class\s+([A-Za-z_][A-Za-z0-9_]*)""")
    private val annotationRegex = Regex("""^@(\w+)""")
    private val declarationRegex = Regex("""^(?:(?:public|private|internal|data|sealed|enum|abstract|open|annotation)\s+)*(?:class|object|interface|val|var|typealias)\b""")
    private val previewParameterRegex = Regex("""@PreviewParameter\s*\(\s*(?:provider\s*=\s*)?([A-Za-z_][\w.]*)::class(?:\s*,\s*(?:limit\s*=\s*)?(\d+))?""")

    // @Preview und Multi-Previews (@PreviewLightDark, @PreviewScreenSizes, eigene @…Preview(s)); nicht @PreviewTest
    // (Screenshot-Test) und @PreviewParameter (Parameter-Annotation).
    private fun isPreviewAnnotation(name: String, custom: Map<String, List<PreviewOptions>>): Boolean =
        name == "Preview" || name in custom ||
            (name !in nonPreviewAnnotations && (name.startsWith("Preview") || name.endsWith("Preview") || name.endsWith("Previews")))

    /** Eine gelesene Annotation: Name und (bei `@Preview`) der Argumenttext. */
    private data class Annotation(val name: String, val args: String)

    override fun findComposables(sourceCode: String): List<ComposableCandidate> {
        val lines = sourceCode.lines()
        val custom = customMultipreviews(lines)
        val results = mutableListOf<ComposableCandidate>()
        val pending = mutableListOf<Annotation>()
        var index = 0
        while (index < lines.size) {
            val line = lines[index].trim()
            when {
                line.isEmpty() -> {}
                annotationRegex.containsMatchIn(line) -> {
                    val (annotation, end) = readAnnotation(lines, index)
                    pending += annotation
                    index = end
                }
                functionRegex.containsMatchIn(line) -> {
                    if (pending.any { it.name == "Composable" }) {
                        val name = functionRegex.find(line)!!.groupValues[1]
                        val params = parameterText(lines, index, line.indexOf('(', functionRegex.find(line)!!.range.first))
                        results += candidates(name, index, pending, params, custom)
                    }
                    pending.clear()
                }
                // Annotationen über anderen Deklarationen (z. B. eigene Multipreview-Klassen) gelten nicht für Funktionen.
                declarationRegex.containsMatchIn(line) -> {
                    pending.clear()
                }
            }
            index++
        }
        return results
    }

    // Annotation ab [start] lesen; Argumente können über mehrere Zeilen gehen. Liefert die letzte Zeile der Annotation.
    private fun readAnnotation(lines: List<String>, start: Int): Pair<Annotation, Int> {
        val line = lines[start].trim()
        val name = annotationRegex.find(line)!!.groupValues[1]
        val sb = StringBuilder(line)
        var depth = line.count { it == '(' } - line.count { it == ')' }
        var index = start
        while (depth > 0 && index + 1 < lines.size) {
            index++
            val next = lines[index].trim()
            sb.append(' ').append(next)
            depth += next.count { it == '(' } - next.count { it == ')' }
        }
        return Annotation(name, sb.toString()) to index
    }

    // Parameterliste ab der öffnenden Klammer (auch über mehrere Zeilen).
    private fun parameterText(lines: List<String>, start: Int, openIndex: Int): String {
        val sb = StringBuilder()
        var depth = 0
        var index = start
        var col = openIndex
        while (index < lines.size) {
            val text = lines[index]
            while (col < text.length) {
                val c = text[col]
                if (c == '(') depth++
                if (c == ')') depth--
                if (depth == 0) return sb.toString().removePrefix("(")
                sb.append(c)
                col++
            }
            sb.append(' ')
            index++
            col = 0
        }
        return sb.toString().removePrefix("(")
    }

    private fun candidates(
        name: String,
        line: Int,
        annotations: List<Annotation>,
        params: String,
        custom: Map<String, List<PreviewOptions>>,
    ): List<ComposableCandidate> {
        val isPreview = annotations.any { isPreviewAnnotation(it.name, custom) }
        val providerMatch = previewParameterRegex.find(params)
        // Parameter ohne Standardwert, die keine Werte vom Provider bekommen, kann die Vorschau nicht füllen.
        val required = splitParameters(params).filter { p -> "=" !in p.substringAfter(':', "") }
        val unfillable = required.count { "@PreviewParameter" !in it }
        val hasParameters = params.isNotBlank() && (providerMatch == null || unfillable > 0)
        val variants = annotations.flatMap { variantsOf(it, custom) }.ifEmpty { listOf(PreviewOptions()) }
            .map { o ->
                if (providerMatch == null) {
                    o
                } else {
                    o.copy(parameterProvider = providerMatch.groupValues[1], parameterLimit = providerMatch.groupValues[2].toIntOrNull())
                }
            }
        return variants.mapIndexed { i, options ->
            ComposableCandidate(
                functionName = name, hasPreviewAnnotation = isPreview, startLine = line, hasParameters = hasParameters,
                options = options, variant = i, variantCount = variants.size,
            )
        }
    }

    // Parameter an Kommas der obersten Ebene trennen (Generics, Lambdas und Standardwerte mit Kommas bleiben ganz).
    private fun splitParameters(params: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var depth = 0
        params.forEach { c ->
            when (c) {
                '(', '<', '[', '{' -> depth++
                ')', '>', ']', '}' -> depth--
            }
            if (c == ',' && depth == 0) {
                out += cur.toString()
                cur.clear()
            } else {
                cur.append(c)
            }
        }
        out += cur.toString()
        return out.map { it.trim() }.filter { it.isNotEmpty() }
    }

    // Varianten einer Annotation: @Preview, eigene und eingebaute Multipreviews.
    private fun variantsOf(a: Annotation, custom: Map<String, List<PreviewOptions>>): List<PreviewOptions> = when (a.name) {
        "Preview" -> listOf(parsePreviewOptions(a.args))
        in custom -> custom.getValue(a.name)
        else -> MultiPreviews.BUILT_IN[a.name] ?: emptyList()
    }

    // Eigene Multipreview-Annotationen der Datei: `@Preview(...) … annotation class FooPreviews`.
    private fun customMultipreviews(lines: List<String>): Map<String, List<PreviewOptions>> {
        val result = LinkedHashMap<String, List<PreviewOptions>>()
        // Zwei Durchläufe, damit eigene Annotationen andere eigene Annotationen enthalten dürfen.
        repeat(2) {
            val pending = mutableListOf<Annotation>()
            var index = 0
            while (index < lines.size) {
                val line = lines[index].trim()
                when {
                    line.isEmpty() -> {}
                    annotationRegex.containsMatchIn(line) -> {
                        val (annotation, end) = readAnnotation(lines, index)
                        pending += annotation
                        index = end
                    }
                    annotationClassRegex.containsMatchIn(line) -> {
                        val variants = pending.flatMap { variantsOf(it, result) }
                        if (variants.isNotEmpty()) result[annotationClassRegex.find(line)!!.groupValues[1]] = variants
                        pending.clear()
                    }
                    else -> {
                        pending.clear()
                    }
                }
                index++
            }
        }
        return result
    }

    /** Liest die Optionen einer `@Preview`-Annotation (z. B. Größe, Hintergrundfarbe) aus [args]. */
    internal fun parsePreviewOptions(args: String): PreviewOptions {
        fun int(name: String) = Regex("""\b$name\s*=\s*(\d+)""").find(args)?.groupValues?.get(1)?.toIntOrNull()
        val color = Regex("""\bbackgroundColor\s*=\s*(0[xX][0-9A-Fa-f]+|\d+)L?""").find(args)?.groupValues?.get(1)?.let {
            val v = if (it.startsWith("0x", ignoreCase = true)) it.drop(2).toLongOrNull(16) else it.toLongOrNull()
            // Ohne Alpha-Anteil (z. B. 0xFFFFFF) wäre die Farbe unsichtbar → deckend machen
            v?.let { c -> if (c ushr 24 == 0L) c or 0xFF000000L else c }
        }
        val uiMode = Regex("""\buiMode\s*=\s*([^,)]+)""").find(args)?.groupValues?.get(1)?.trim()
        val dark = when {
            uiMode == null -> null
            "UI_MODE_NIGHT_YES" in uiMode || uiMode == "32" || uiMode.equals("0x20", ignoreCase = true) -> true
            "UI_MODE_NIGHT_NO" in uiMode || uiMode == "16" || uiMode.equals("0x10", ignoreCase = true) -> false
            else -> null
        }
        fun str(name: String) = Regex("""\b$name\s*=\s*"([^"]*)"""").find(args)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
        val device = Regex("""\bdevice\s*=\s*(?:"([^"]*)"|([\w.]+))""").find(args)?.let { m -> (m.groupValues[1].ifEmpty { m.groupValues[2] }).let(::deviceSize) }
        return PreviewOptions(
            showBackground = Regex("""\bshowBackground\s*=\s*true""").containsMatchIn(args),
            backgroundColor = color,
            // Ausdrücklich angegebene Maße gehen vor `device`
            widthDp = int("widthDp") ?: device?.first,
            heightDp = int("heightDp") ?: device?.second,
            darkMode = dark,
            name = str("name"),
            fontScale = Regex("""\bfontScale\s*=\s*([0-9]*\.?[0-9]+)f?""").find(args)?.groupValues?.get(1)?.toFloatOrNull()?.takeIf { it > 0f },
            locale = str("locale")
        )
    }

    /** `Devices.PHONE` usw. und `"spec:width=…dp,height=…dp"` → (Breite, Höhe) in dp; sonst `null`. */
    internal fun deviceSize(expr: String): Pair<Int, Int>? {
        val known = mapOf("PHONE" to (411 to 891), "TABLET" to (1280 to 800), "DESKTOP" to (1920 to 1080), "FOLDABLE" to (674 to 841))
        known.entries.firstOrNull { expr.endsWith("Devices.${it.key}") || expr == it.key }?.let { return it.value }
        val w = Regex("""width\s*=\s*([0-9]*\.?[0-9]+)dp""").find(expr)?.groupValues?.get(1)?.toFloatOrNull()
        val h = Regex("""height\s*=\s*([0-9]*\.?[0-9]+)dp""").find(expr)?.groupValues?.get(1)?.toFloatOrNull()
        return if (w != null && h != null) w.toInt() to h.toInt() else null
    }
}

/** Multipreview-Annotationen aus `androidx.compose.ui.tooling.preview` (Werte wie in Android Studio). */
internal object MultiPreviews {
    private val FONT_SCALES = listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 1.8f, 2f)

    val BUILT_IN: Map<String, List<PreviewOptions>> = mapOf(
        "PreviewLightDark" to listOf(
            PreviewOptions(name = "Light", darkMode = false, showBackground = true),
            PreviewOptions(name = "Dark", darkMode = true, showBackground = true),
        ),
        "PreviewScreenSizes" to listOf(
            PreviewOptions(name = "Phone", widthDp = 411, heightDp = 891, showBackground = true),
            PreviewOptions(name = "Phone - Landscape", widthDp = 891, heightDp = 411, showBackground = true),
            PreviewOptions(name = "Unfolded Foldable", widthDp = 673, heightDp = 841, showBackground = true),
            PreviewOptions(name = "Tablet", widthDp = 1280, heightDp = 800, showBackground = true),
            PreviewOptions(name = "Desktop", widthDp = 1920, heightDp = 1080, showBackground = true),
        ),
        "PreviewFontScale" to FONT_SCALES.map { f ->
            PreviewOptions(name = "${(f * 100).toInt()}%", fontScale = f)
        },
        "PreviewDynamicColors" to listOf(PreviewOptions(name = "Dynamic Colors")),
    )
}
