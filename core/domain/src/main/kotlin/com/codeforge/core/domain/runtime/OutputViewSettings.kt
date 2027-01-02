// Modul: :core:domain
package com.codeforge.core.domain.runtime

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Ausgabe-Reiter des unteren Panels, die sich einzeln einstellen lassen. */
enum class OutputPane { BUILD, LOGCAT, PROBLEMS, TESTS }

/**
 * Darstellung eines Ausgabe-Reiters (Einstellungen → Build & Ausführen → Log-Ausgabe).
 *
 * @property colors Zeilen farbig hervorheben; aus = einheitliche Textfarbe.
 * @property lineNumbers laufende Zeilennummer vor jeder Zeile.
 * @property showTime Uhrzeit (HH:mm:ss.SSS) vor jeder Zeile.
 * @property showDate Datum (yyyy-MM-dd) vor jeder Zeile.
 * @property coloredTags Logcat: Tag in einer festen Farbe je Tag statt in Textfarbe.
 * @property showProcessIds Logcat: Prozess- und Thread-ID im Kopf der Zeile.
 * @property wrapLines lange Zeilen umbrechen statt abschneiden.
 * @property dimGradleDetails Build: Gradle-Detailzeilen (`--info`, z. B. „Stored cache entry“) gedämpft darstellen.
 */
data class OutputPaneSettings(
    val colors: Boolean = true,
    val lineNumbers: Boolean = false,
    val showTime: Boolean = false,
    val showDate: Boolean = false,
    val coloredTags: Boolean = true,
    val showProcessIds: Boolean = true,
    val wrapLines: Boolean = false,
    val dimGradleDetails: Boolean = true,
)

/**
 * Einstellungen aller Ausgabe-Reiter und eigene Farben je [OutputTone] (ARGB; fehlend = Farbe des App-Themes).
 */
data class OutputViewSettings(
    val panes: Map<OutputPane, OutputPaneSettings> = emptyMap(),
    val toneColors: Map<OutputTone, Long> = emptyMap(),
)

/** Einstellungen des Reiters [pane] (Standardwerte, wenn nichts gespeichert ist). */
fun OutputViewSettings.pane(pane: OutputPane): OutputPaneSettings = panes[pane] ?: OutputPaneSettings()

/** Kopie mit geänderten Einstellungen für [pane]. */
fun OutputViewSettings.withPane(pane: OutputPane, change: (OutputPaneSettings) -> OutputPaneSettings): OutputViewSettings =
    copy(panes = panes + (pane to change(pane(pane))))

/** Kopie mit eigener Farbe für [tone]; `null` setzt auf die Theme-Farbe zurück. */
fun OutputViewSettings.withToneColor(tone: OutputTone, argb: Long?): OutputViewSettings =
    copy(toneColors = if (argb == null) toneColors - tone else toneColors + (tone to argb))

/** Vorsatz einer Ausgabezeile: Zeilennummer, Datum, Uhrzeit (je nach [OutputPaneSettings]). */
object OutputLinePrefix {
    private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val TIME = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")

    /** Ob überhaupt ein Vorsatz entsteht. */
    fun isActive(settings: OutputPaneSettings): Boolean = settings.lineNumbers || settings.showDate || settings.showTime

    /**
     * Vorsatz für Zeile [index] (0-basiert) mit Zeitstempel [epochMillis] (0 = unbekannt, dann ohne Datum/Zeit).
     * Die Zeilennummer wird auf [digits] Stellen rechtsbündig aufgefüllt, damit die Spalten untereinander stehen.
     */
    fun format(
        settings: OutputPaneSettings,
        index: Int,
        epochMillis: Long,
        digits: Int = 1,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String = buildString {
        if (settings.lineNumbers) append((index + 1).toString().padStart(digits)).append("  ")
        if (epochMillis > 0 && (settings.showDate || settings.showTime)) {
            val time = Instant.ofEpochMilli(epochMillis).atZone(zone)
            if (settings.showDate) append(DATE.format(time)).append(' ')
            if (settings.showTime) append(TIME.format(time)).append(' ')
            append(' ')
        }
    }

    /** Vorsatz aus einem Logcat-Zeitstempel (`MM-dd HH:mm:ss.SSS`), ohne Jahr, wie ihn logcat liefert. */
    fun formatLogcat(settings: OutputPaneSettings, index: Int, timestamp: String, digits: Int = 1): String = buildString {
        if (settings.lineNumbers) append((index + 1).toString().padStart(digits)).append("  ")
        val date = timestamp.substringBefore(' ', "")
        val time = timestamp.substringAfter(' ')
        if (settings.showDate && date.isNotEmpty()) append(date).append(' ')
        if (settings.showTime && time.isNotEmpty()) append(time).append(' ')
    }

    /** Stellenzahl der größten Zeilennummer bei [count] Zeilen. */
    fun digitsFor(count: Int): Int = count.coerceAtLeast(1).toString().length
}

/** Feste Farbe je Logcat-Tag aus einer kleinen Palette (gleicher Tag = gleiche Farbe, auch nach Neustart). */
object LogTagColors {
    /** Rollen, aus denen die Tag-Farbe gewählt wird (ohne Fehler/Warnung, damit Tags nicht wie Fehler aussehen). */
    val TONES = listOf(OutputTone.STEP, OutputTone.SUCCESS, OutputTone.HEADER, OutputTone.LINK, OutputTone.ACCENT)

    /** Anzahl der Tag-Farben. */
    const val PALETTE_SIZE = 8
    private const val HASH_PRIME = 31

    /** Palettenplatz (0 bis [size]-1) für [tag]; stabil, unabhängig von `String.hashCode` der Laufzeit. */
    fun slot(tag: String, size: Int = PALETTE_SIZE): Int {
        var h = 0
        for (c in tag) {
            val next = h * HASH_PRIME + c.code
            h = next and Int.MAX_VALUE
        }
        return h % size
    }
}
