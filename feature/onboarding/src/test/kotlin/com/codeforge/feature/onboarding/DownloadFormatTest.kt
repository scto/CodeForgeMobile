// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import com.codeforge.core.domain.model.DownloadStats
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadFormatTest {
    @Test
    fun formatsBytesAndEta() {
        assertEquals("850 KB", DownloadFormat.bytes(870_400))
        assertEquals("12.3 MB", DownloadFormat.bytes(12_900_000))
        assertEquals("0:23", DownloadFormat.eta(23))
        assertEquals("1:02:10", DownloadFormat.eta(3_730))
    }

    @Test
    fun shortHidesUnknownSpeed() {
        assertEquals("", DownloadFormat.short(DownloadStats(10, 100, 0, -1)))
        assertEquals("3.0 MB/s · 0:05", DownloadFormat.short(DownloadStats(0, 100, 3_145_728, 5)))
        assertEquals("1.0 MB", DownloadFormat.progress(DownloadStats(1_048_576, 0, 0, -1)))
    }
}
