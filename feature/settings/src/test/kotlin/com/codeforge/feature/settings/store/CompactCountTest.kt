// Modul: :feature:settings
package com.codeforge.feature.settings.store

import org.junit.Assert.assertEquals
import org.junit.Test

class CompactCountTest {
    @Test
    fun formatsLikeAcode() {
        assertEquals("950", compactCount(950))
        assertEquals("1K", compactCount(1_000))
        assertEquals("1.07K", compactCount(1_070))
        assertEquals("16.7K", compactCount(16_700))
        assertEquals("359K", compactCount(359_200))
        assertEquals("2.5M", compactCount(2_500_000))
    }
}
