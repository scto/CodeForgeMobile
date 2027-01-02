package com.codeforge.core.domain.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class OutputViewSettingsTest {
    private val utc = ZoneId.of("UTC")

    @Test
    fun prefixHasNumberDateAndTime() {
        val settings = OutputPaneSettings(lineNumbers = true, showDate = true, showTime = true)
        val text = OutputLinePrefix.format(settings, index = 4, epochMillis = 1_767_225_600_123L, digits = 3, zone = utc)
        assertEquals("  5  2026-01-01 00:00:00.123  ", text)
    }

    @Test
    fun noTimeWithoutTimestamp() {
        val settings = OutputPaneSettings(showTime = true)
        assertEquals("", OutputLinePrefix.format(settings, 0, 0L, zone = utc))
        assertFalse(OutputLinePrefix.isActive(OutputPaneSettings()))
    }

    @Test
    fun logcatPrefixSplitsDateAndTime() {
        val settings = OutputPaneSettings(showDate = true, showTime = false, lineNumbers = true)
        assertEquals("12  01-01 ", OutputLinePrefix.formatLogcat(settings, 11, "01-01 23:40:05.123", digits = 2))
    }

    @Test
    fun paneAndToneChanges() {
        val changed = OutputViewSettings()
            .withPane(OutputPane.LOGCAT) { it.copy(coloredTags = false) }
            .withToneColor(OutputTone.ERROR, 0xFFFF0000)
        assertFalse(changed.pane(OutputPane.LOGCAT).coloredTags)
        assertTrue(changed.pane(OutputPane.BUILD).coloredTags)
        assertEquals(0xFFFF0000, changed.toneColors[OutputTone.ERROR])
        assertTrue(changed.withToneColor(OutputTone.ERROR, null).toneColors.isEmpty())
    }

    @Test
    fun tagSlotIsStable() {
        assertEquals(LogTagColors.slot("ActivityManager"), LogTagColors.slot("ActivityManager"))
        assertTrue(LogTagColors.slot("x") in 0 until LogTagColors.PALETTE_SIZE)
    }

    @Test
    fun gradleDetailLinesAreDimmed() {
        listOf(
            "Stored cache entry for ClasspathEntrySnapshotTransform: /data/x.jar with cache key 1",
            "Caching disabled for task ':build-logic:convention:pluginDescriptors' because:",
            "  Not worth caching",
            "Task ':build-logic:convention:processResources' is not up-to-date because:",
            ":build-logic:convention:pluginDescriptors (Thread[#82,included builds,5,main]) started.",
        ).forEach { line ->
            assertEquals(line, OutputTone.MUTED, OutputHighlighter.highlight(line).base)
            assertEquals(line, OutputTone.NORMAL, OutputHighlighter.highlight(line, dimDetails = false).base)
        }
        assertEquals(OutputTone.TASK, OutputHighlighter.highlight("> Task :app:compileDebugKotlin").base)
    }
}
