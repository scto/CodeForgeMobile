package com.codeforge.core.domain.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OutputSectionsTest {

    private var seq = 0L

    private fun line(id: Long, text: String, level: OutputLevel, kind: IdeProgressKind = IdeProgressKind.INSTALL) =
        OutputLine(++seq, id, "tool$id", kind, text, level, 0L)

    @Test
    fun groupsPerSourceWithStatus() {
        val lines = listOf(
            line(1, "▶ a", OutputLevel.HEADER),
            line(2, "▶ b", OutputLevel.HEADER),
            line(1, "✔ a", OutputLevel.SUCCESS),
            line(2, "boom", OutputLevel.ERROR),
            line(3, "▶ c", OutputLevel.HEADER),
            line(9, "> Task :app", OutputLevel.INFO, IdeProgressKind.GRADLE),
        )
        val running = listOf(IdeProgress(3, IdeProgressKind.INSTALL, "c", percent = 40))
        val sections = OutputSections.group(lines, running)
        assertEquals(listOf(1L, 2L, 3L), sections.map { it.sourceId })
        assertEquals(SectionStatus.SUCCESS, sections[0].status)
        assertEquals(SectionStatus.FAILED, sections[1].status)
        assertEquals(1, sections[1].errors)
        assertEquals(SectionStatus.RUNNING, sections[2].status)
        assertEquals(40, sections[2].percent)
    }

    @Test
    fun noteGroupsBySource() {
        IdeOutputLog.clear()
        IdeProgressRegistry.note(IdeProgressKind.LSP, "kls", "gestartet", OutputLevel.SUCCESS)
        IdeProgressRegistry.note(IdeProgressKind.LSP, "kls", "Absturz", OutputLevel.ERROR)
        IdeProgressRegistry.note(IdeProgressKind.LSP, "zls", "gestartet", OutputLevel.SUCCESS)
        val sections = OutputSections.group(IdeOutputLog.snapshot(), emptyList())
        assertEquals(listOf("kls", "zls"), sections.map { it.title })
        assertEquals(SectionStatus.FAILED, sections[0].status)
        assertTrue(sections.all { it.sourceId < 0 })
        IdeOutputLog.clear()
    }

    @Test
    fun gradleIsNotLogged() {
        IdeOutputLog.clear()
        val id = IdeProgressRegistry.begin(IdeProgressKind.GRADLE, "assembleDebug")
        IdeProgressRegistry.log(id, "> Task :app:compileDebugKotlin")
        IdeProgressRegistry.end(id, failed = false)
        assertEquals(0, IdeOutputLog.size())
    }
}
