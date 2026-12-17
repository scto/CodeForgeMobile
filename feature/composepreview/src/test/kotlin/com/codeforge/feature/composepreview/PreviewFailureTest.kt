package com.codeforge.feature.composepreview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewFailureTest {
    private val error = NoSuchMethodError(
        "No static method init-impl(Landroidx/compose/runtime/Composer;Ljava/lang/Object;Lkotlin/jvm/functions/Function2;)V " +
            "in class Landroidx/compose/runtime/Updater; or its super classes"
    )

    @Test
    fun `describes missing method`() {
        assertEquals("NoSuchMethodError: androidx.compose.runtime.Updater.init-impl", PreviewFailure.describe(error))
    }

    @Test
    fun `linkage error in chain`() {
        assertTrue(PreviewFailure.isLinkage(RuntimeException("wrap", error)))
        assertFalse(PreviewFailure.isLinkage(IllegalStateException("other")))
    }

    @Test
    fun `other errors stay unchanged`() {
        val e = IllegalArgumentException("x")
        assertTrue(PreviewFailure.wrap(e) === e)
    }
}
