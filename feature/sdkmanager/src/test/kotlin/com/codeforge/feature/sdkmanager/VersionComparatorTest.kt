package com.codeforge.feature.sdkmanager

import org.junit.Assert.assertEquals
import org.junit.Test

class VersionComparatorTest {
    @Test
    fun ndkNewestFirst() {
        val sorted = listOf("r20", "r29", "r27c", "r27b", "r30").sortedWith(SdkManagerViewModel.VersionComparator.reversed())
        assertEquals(listOf("r30", "r29", "r27c", "r27b", "r20"), sorted)
    }

    @Test
    fun numericVersions() {
        val sorted = listOf("36", "37.0.1", "37.0.3", "36.1", "9").sortedWith(SdkManagerViewModel.VersionComparator.reversed())
        assertEquals(listOf("37.0.3", "37.0.1", "36.1", "36", "9"), sorted)
    }
}
