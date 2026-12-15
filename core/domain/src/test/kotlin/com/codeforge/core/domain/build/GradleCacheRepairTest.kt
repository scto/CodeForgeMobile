package com.codeforge.core.domain.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GradleCacheRepairTest {

    private val home = "/data/data/com.codeforge.app/files/home/.gradle"

    @Test
    fun detectsCorruptTransforms() {
        val out = listOf(
            "> Failed to transform gradle-settings-api-9.5.3.jar (com.android.tools.build:gradle-settings-api:9.5.3) to match …",
            "   > Execution failed for MergeInstrumentationAnalysisTransform: $home/caches/9.9.4/transforms/978e80/transformed/analysis/instrumentation-dependencies.bin.",
            "      > java.lang.IllegalStateException: Could not deserialize analysis from a file: $home/caches/9.9.4/transforms/978e80/transformed/analysis/instrumentation-hierarchy.bin",
        )
        val d = GradleCacheRepair.diagnose(out, home)!!
        assertEquals(listOf("$home/caches/9.9.4/transforms"), d.dirs)
    }

    @Test
    fun ignoresOrdinaryFailures() {
        assertNull(GradleCacheRepair.diagnose(listOf("e: file.kt:3:1 Unresolved reference: foo", "BUILD FAILED"), home))
    }

    @Test
    fun onlyInsideGradleHome() {
        val out = listOf("Could not deserialize analysis from a file: /tmp/x/.gradle/caches/9.9.4/transforms/a.bin")
        assertNull(GradleCacheRepair.diagnose(out, home))
    }
}
