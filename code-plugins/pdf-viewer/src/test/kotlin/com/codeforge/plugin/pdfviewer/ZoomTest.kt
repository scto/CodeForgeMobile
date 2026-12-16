package com.codeforge.plugin.pdfviewer

import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomTest {
    @Test
    fun stepsAndWidth() {
        assertEquals(1.25f, Zoom.next(1f, up = true))
        assertEquals(0.75f, Zoom.next(1f, up = false))
        assertEquals(3f, Zoom.next(3f, up = true))
        assertEquals(0.5f, Zoom.next(0.5f, up = false))
        assertEquals(1024, Zoom.renderWidth(1080, 1f))
        assertEquals(2112, Zoom.renderWidth(1080, 2f))
        assertEquals(64, Zoom.renderWidth(10, 1f))
    }
}
