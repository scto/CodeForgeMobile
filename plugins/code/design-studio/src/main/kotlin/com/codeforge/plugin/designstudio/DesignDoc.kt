/**
 * Plugin: Design-Studio – Dokumentformat `.cfdesign`.
 *
 * Ein Design ist ein SVG (`data-cfdesign="1"`), dessen Frames verschachtelte `<svg data-frame="Name">` mit x, y, Breite
 * und Höhe sind; der erste Kindknoten eines Frames ist sein Hintergrund (`data-frame-bg`). So bleibt die Datei in jedem
 * Browser und Vektorprogramm lesbar, und das SVG-Studio kann sie zeichnen. Alles hier ist reine Textlogik (DesignDocTest).
 */
package com.codeforge.plugin.designstudio

import androidx.compose.runtime.Immutable
import java.util.Locale

/** Ein Frame (Zeichenfläche) im Design. */
@Immutable
data class DesignFrame(val index: Int, val name: String, val x: Float, val y: Float, val width: Float, val height: Float)

/** Vorgabe für Frame-Größen. */
@Immutable
data class FramePreset(val label: String, val width: Int, val height: Int)

object DesignDoc {
    /** Dateiendung der Designs. */
    const val EXTENSION = "cfdesign"

    /** Gängige Größen für neue Frames. */
    val PRESETS = listOf(
        FramePreset("Smartphone", 360, 800),
        FramePreset("Smartphone groß", 412, 915),
        FramePreset("Tablet", 800, 1280),
        FramePreset("Desktop", 1440, 1024),
        FramePreset("Web", 1280, 800),
        FramePreset("App-Icon", 512, 512),
        FramePreset("Social-Post", 1080, 1080),
        FramePreset("Story", 1080, 1920),
        FramePreset("A4", 595, 842),
        FramePreset("Präsentation", 1920, 1080),
    )

    private const val NS = "http://www.w3.org/2000/svg"
    private const val GAP = 80
    private const val MARGIN = 40
    private val SVG_OPEN = Regex("""<svg\b[^>]*?(/?)>""")
    private val SVG_CLOSE = Regex("""</svg\s*>""")
    private val SVG_TAG = Regex("""<svg\b[^>]*?/?>|</svg\s*>""")
    private val DEFS = Regex("""<defs\b.*?</defs>""", RegexOption.DOT_MATCHES_ALL)
    private val XML_DECL = Regex("""<\?xml[^>]*\?>\s*|<!DOCTYPE[^>]*>\s*""")
    private val FRAME_ATTR = Regex("""\bdata-frame\s*=\s*"([^"]*)"""")

    /** Neues Design mit den Frames [frames] (Name, Breite, Höhe) nebeneinander. */
    fun create(frames: List<Triple<String, Int, Int>>): String {
        var x = MARGIN
        val body = StringBuilder()
        frames.forEach { (name, w, h) ->
            body.append(frameMarkup(name, x, MARGIN, w, h, "#FFFFFF", "")).append('\n')
            x += w + GAP
        }
        val width = (x - GAP + MARGIN).coerceAtLeast(MARGIN * 2)
        val height = (frames.maxOfOrNull { it.third } ?: 0) + MARGIN * 2
        return "<svg xmlns=\"$NS\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" data-cfdesign=\"1\" " +
            "width=\"$width\" height=\"$height\" viewBox=\"0 0 $width $height\">\n$body</svg>\n"
    }

    /** Ob [text] ein Design ist (Kennung oder mindestens ein Frame). */
    fun isDesign(text: String): Boolean = "data-cfdesign" in text || frames(text).isNotEmpty()

    /** Alle Frames in Dokumentreihenfolge. */
    fun frames(text: String): List<DesignFrame> = frameTags(text).mapIndexed { i, tag ->
        DesignFrame(
            index = i,
            name = FRAME_ATTR.find(tag.value)?.groupValues?.get(1).orEmpty().ifEmpty { "Frame ${i + 1}" }.let(::unescape),
            x = attr(tag.value, "x") ?: 0f,
            y = attr(tag.value, "y") ?: 0f,
            width = attr(tag.value, "width") ?: 0f,
            height = attr(tag.value, "height") ?: 0f,
        )
    }

    /** Frame [index] als eigenständiges SVG (Ursprung 0,0; Verläufe/Defs des Dokuments inklusive), sonst `null`. */
    fun frameSvg(text: String, index: Int): String? {
        val tag = frameTags(text).getOrNull(index) ?: return null
        val frame = frames(text)[index]
        val end = closingOf(text, tag) ?: return null
        val inner = text.substring(tag.range.last + 1, end.first).replace(" data-frame-bg=\"\"", "")
        val defs = DEFS.findAll(text).filter { d -> frameTags(text).none { f -> inside(text, f, d.range.first) } }
            .joinToString("\n") { "  " + it.value }
        val w = fmt(frame.width)
        val h = fmt(frame.height)
        val head = "<svg xmlns=\"$NS\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" width=\"$w\" height=\"$h\" viewBox=\"0 0 $w $h\">"
        return buildString {
            append(head).append('\n')
            if (defs.isNotEmpty()) append(defs).append('\n')
            append(inner.trimEnd().trimStart('\n')).append("\n</svg>\n")
        }
    }

    /** Ändert Name und Größe von Frame [index]; das Dokument wächst bei Bedarf mit. */
    fun updateFrame(text: String, index: Int, name: String, width: Int, height: Int): String {
        val tag = frameTags(text).getOrNull(index) ?: return text
        var open = tag.value
        open = setAttr(open, "data-frame", escape(name))
        open = setAttr(open, "width", "$width")
        open = setAttr(open, "height", "$height")
        return grow(text.replaceRange(tag.range, open))
    }

    /** Entfernt Frame [index] samt Inhalt. */
    fun removeFrame(text: String, index: Int): String {
        val tag = frameTags(text).getOrNull(index) ?: return text
        val end = closingOf(text, tag) ?: return text
        val start = text.lastIndexOf('\n', tag.range.first).let { if (it < 0 || text.substring(it + 1, tag.range.first).isNotBlank()) tag.range.first else it + 1 }
        val stop = if (text.getOrNull(end.last + 1) == '\n') end.last + 2 else end.last + 1
        return text.removeRange(start, stop)
    }

    /** Hängt einen leeren Frame rechts an. */
    fun addFrame(text: String, name: String, width: Int, height: Int): String {
        val right = frames(text).maxOfOrNull { it.x + it.width + GAP }?.toInt() ?: MARGIN
        val close = SVG_CLOSE.findAll(text).lastOrNull() ?: return text
        return grow(text.replaceRange(close.range, frameMarkup(name, right, MARGIN, width, height, "#FFFFFF", "") + "\n</svg>"))
    }

    /** Verpackt ein beliebiges SVG als Design mit einem Frame (Größe aus width/height bzw. viewBox). */
    fun wrap(svg: String, name: String): String {
        val (w, h, nested) = nestable(svg) ?: return create(listOf(Triple(name, PRESETS[0].width, PRESETS[0].height)))
        return insertIntoFrame(create(listOf(Triple(name, w, h))), 0, nested)
    }

    /** Hängt [svg] als neuen Frame [name] an (Import). */
    fun addSvgFrame(text: String, svg: String, name: String): String {
        val (w, h, nested) = nestable(svg) ?: return text
        val added = addFrame(text, name, w, h)
        return insertIntoFrame(added, frames(added).lastIndex, nested)
    }

    /** Fügt [markup] am Ende von Frame [index] ein (über allen anderen Elementen). */
    fun insertIntoFrame(text: String, index: Int, markup: String): String {
        val tag = frameTags(text).getOrNull(index) ?: return text
        val end = closingOf(text, tag) ?: return text
        val lineStart = text.lastIndexOf('\n', end.first - 1) + 1
        val at = if (text.substring(lineStart, end.first).isBlank()) lineStart else end.first
        return text.replaceRange(at, at, "    ${markup.trim()}\n")
    }

    /**
     * Ersetzt den Inhalt von Frame [index] durch [svg] (eingebettet, füllt den Frame); der Hintergrund des Frames
     * bleibt. Ungültiges SVG lässt den Text unverändert.
     */
    fun setFrameContent(text: String, index: Int, svg: String): String {
        val tag = frameTags(text).getOrNull(index) ?: return text
        val end = closingOf(text, tag) ?: return text
        val (_, _, nested) = nestable(svg) ?: return text
        val inner = text.substring(tag.range.last + 1, end.first)
        val bg = BG_RECT.find(inner)?.value?.let { "    $it\n" }.orEmpty()
        return text.replaceRange(tag.range.last + 1, end.first, "\n$bg    ${nested.trim()}\n  ")
    }

    /** Ob Frame [index] außer dem Hintergrund Inhalt hat. */
    fun hasContent(text: String, index: Int): Boolean {
        val tag = frameTags(text).getOrNull(index) ?: return false
        val end = closingOf(text, tag) ?: return false
        return text.substring(tag.range.last + 1, end.first).replace(BG_RECT, "").isNotBlank()
    }

    /** Zuletzt gespeicherter KI-Auftrag des Designs (Attribut `data-ai-prompt` am Wurzel-SVG). */
    fun aiPrompt(text: String): String = SVG_OPEN.find(text)?.value?.let { attrText(it, "data-ai-prompt") }?.let(::unescape).orEmpty()

    /** Speichert [prompt] als KI-Auftrag des Designs. */
    fun withAiPrompt(text: String, prompt: String): String {
        val root = SVG_OPEN.find(text) ?: return text
        val clean = prompt.replace('\n', ' ').trim().take(MAX_PROMPT)
        return text.replaceRange(root.range, setAttr(root.value, "data-ai-prompt", escape(clean)))
    }

    /** Bild ([dataUri], Pixelgröße) eingepasst und zentriert für Frame [frame]. */
    fun imageMarkup(dataUri: String, pixelWidth: Int, pixelHeight: Int, frame: DesignFrame): String {
        val scale = minOf(1f, frame.width * FIT / pixelWidth, frame.height * FIT / pixelHeight)
        val w = pixelWidth * scale
        val h = pixelHeight * scale
        return "<image href=\"$dataUri\" x=\"${fmt((frame.width - w) / 2)}\" y=\"${fmt((frame.height - h) / 2)}\" " +
            "width=\"${fmt(w)}\" height=\"${fmt(h)}\" preserveAspectRatio=\"xMidYMid meet\"/>"
    }

    // Breite, Höhe und das SVG als eingebettetes <svg width="100%" height="100%">.
    private fun nestable(svg: String): Triple<Int, Int, String>? {
        val clean = svg.replace(XML_DECL, "").trim()
        val root = SVG_OPEN.find(clean) ?: return null
        val box = attrText(root.value, "viewBox")?.split(Regex("[ ,]+"))?.mapNotNull { it.toFloatOrNull() }
        val w = attr(root.value, "width") ?: box?.getOrNull(2) ?: DEFAULT_SIZE
        val h = attr(root.value, "height") ?: box?.getOrNull(BOX_HEIGHT) ?: DEFAULT_SIZE
        var open = setAttr(setAttr(root.value, "width", "100%"), "height", "100%")
        if (box == null) open = setAttr(open, "viewBox", "0 0 ${fmt(w)} ${fmt(h)}")
        return Triple(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1), clean.replaceRange(root.range, open))
    }

    /** Dateiname-tauglicher Teil (`Mein Screen` → `mein-screen`). */
    fun slug(name: String): String = name.lowercase(Locale.ROOT)
        .map { c -> if (c.isLetterOrDigit()) c else '-' }.joinToString("")
        .replace(Regex("-+"), "-").trim('-').ifEmpty { "frame" }

    private fun frameMarkup(name: String, x: Int, y: Int, w: Int, h: Int, fill: String, content: String): String =
        "  <svg data-frame=\"${escape(name)}\" x=\"$x\" y=\"$y\" width=\"$w\" height=\"$h\" overflow=\"hidden\">\n" +
            "    <rect data-frame-bg=\"\" width=\"100%\" height=\"100%\" fill=\"$fill\"/>\n$content  </svg>"

    // Öffnende <svg …data-frame…>-Tags (nicht selbstschließend).
    private fun frameTags(text: String): List<MatchResult> =
        SVG_OPEN.findAll(text).filter { it.groupValues[1].isEmpty() && FRAME_ATTR.containsMatchIn(it.value) }.toList()

    // Bereich des passenden </svg> zu [open].
    private fun closingOf(text: String, open: MatchResult): IntRange? {
        var depth = 0
        SVG_TAG.findAll(text, open.range.first).forEach { m ->
            when {
                m.value.startsWith("</") -> depth--
                !m.value.endsWith("/>") -> depth++
            }
            if (depth == 0) return m.range
        }
        return null
    }

    private fun inside(text: String, frame: MatchResult, offset: Int): Boolean {
        val end = closingOf(text, frame) ?: return false
        return offset > frame.range.first && offset < end.first
    }

    // Root-viewBox/-Größe so erweitern, dass alle Frames hineinpassen.
    private fun grow(text: String): String {
        val root = SVG_OPEN.find(text) ?: return text
        val frames = frames(text)
        val needW = (frames.maxOfOrNull { it.x + it.width } ?: 0f) + MARGIN
        val needH = (frames.maxOfOrNull { it.y + it.height } ?: 0f) + MARGIN
        val box = attrText(root.value, "viewBox")?.split(Regex("[ ,]+"))?.mapNotNull { it.toFloatOrNull() }
        val curW = box?.getOrNull(2) ?: attr(root.value, "width") ?: 0f
        val curH = box?.getOrNull(BOX_HEIGHT) ?: attr(root.value, "height") ?: 0f
        if (needW <= curW && needH <= curH) return text
        val w = fmt(maxOf(needW, curW))
        val h = fmt(maxOf(needH, curH))
        var open = setAttr(root.value, "viewBox", "${fmt(box?.getOrNull(0) ?: 0f)} ${fmt(box?.getOrNull(1) ?: 0f)} $w $h")
        open = setAttr(setAttr(open, "width", w), "height", h)
        return text.replaceRange(root.range, open)
    }

    private fun attrText(tag: String, name: String): String? =
        Regex("""\s${Regex.escape(name)}\s*=\s*"([^"]*)"""").find(tag)?.groupValues?.get(1)

    private fun attr(tag: String, name: String): Float? = attrText(tag, name)?.trim()?.removeSuffix("px")?.toFloatOrNull()

    private fun setAttr(tag: String, name: String, value: String): String {
        val existing = Regex("""\s${Regex.escape(name)}\s*=\s*"[^"]*"""")
        if (existing.containsMatchIn(tag)) return existing.replaceFirst(tag, Regex.escapeReplacement(" $name=\"$value\""))
        val insertAt = if (tag.endsWith("/>")) tag.length - 2 else tag.length - 1
        return tag.substring(0, insertAt).trimEnd() + " $name=\"$value\"" + tag.substring(insertAt)
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;")

    private fun unescape(s: String) = s.replace("&lt;", "<").replace("&quot;", "\"").replace("&amp;", "&")

    private fun fmt(v: Float): String = if (v == v.toLong().toFloat()) v.toLong().toString() else "%.2f".format(Locale.ROOT, v).trimEnd('0')

    private val BG_RECT = Regex("""<rect\b[^>]*\bdata-frame-bg\b[^>]*/>""")
    private const val MAX_PROMPT = 2_000
    private const val DEFAULT_SIZE = 512f
    private const val FIT = 0.8f
    private const val BOX_HEIGHT = 3
}
