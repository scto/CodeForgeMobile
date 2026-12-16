package com.codeforge.plugin.mediaviewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTest {
    @Test
    fun formatsAndText() {
        assertTrue(Media.isAudio("a.MP3") && Media.isVideo("b.webm") && !Media.isMedia("c.txt"))
        assertFalse(Media.isVideo("a.mp3"))
        assertEquals("3:07", Media.duration(187_000))
        assertEquals("1:02:03", Media.duration(3_723_000))
        assertEquals("320 kbit/s", Media.bitrate(320_000))
    }
}
