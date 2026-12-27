package com.codeforge.plugin.projectcolors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProjectColorFileTest {
    @Test
    fun `round trip`() {
        val c = ProjectColor(Swatch.BLUE, "codeforge-dark")
        assertEquals(c, ProjectColorFile.parse(ProjectColorFile.format(c)))
    }

    @Test
    fun `tolerates junk and case`() {
        assertEquals(ProjectColor(Swatch.GREEN), ProjectColorFile.parse("""{"color":"Green","x":1}"""))
        assertEquals(ProjectColor(), ProjectColorFile.parse("kein json"))
    }

    @Test
    fun `status text`() {
        assertEquals("\uD83D\uDFE6 pod", ProjectColorFile.status(ProjectColor(Swatch.BLUE), "pod"))
        assertNull(ProjectColorFile.status(ProjectColor(scheme = "x"), "pod"))
    }
}
