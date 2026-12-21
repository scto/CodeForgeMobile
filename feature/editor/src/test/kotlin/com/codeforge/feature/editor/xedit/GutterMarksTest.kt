package com.codeforge.feature.editor.xedit

import com.codeforge.core.domain.model.Breakpoint
import com.codeforge.core.domain.model.GitLineChange
import com.codeforge.core.domain.model.GitLineChangeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Randmarken des xedit-Editors: Zeilen werden 1-basiert. */
class GutterMarksTest {
    @Test
    fun mapsLines() {
        val marks = GutterMarks.build(
            listOf(Breakpoint("b", "/a.kt", 3, enabled = false)),
            listOf(GitLineChange(GitLineChangeKind.MODIFIED, 4, 2), GitLineChange(GitLineChangeKind.DELETED, 9, 0)),
            0,
        )
        assertEquals(false, marks.breakpoints[3])
        assertEquals(GitLineChangeKind.MODIFIED, marks.git[5])
        assertEquals(GitLineChangeKind.MODIFIED, marks.git[6])
        assertNull(marks.git[7])
        assertEquals(GitLineChangeKind.DELETED, marks.git[10])
        assertNull(marks.pausedLine)
    }
}
