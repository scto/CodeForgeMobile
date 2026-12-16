package com.codeforge.feature.composepreview.gradle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GradleRunErrorTest {
    @Test
    fun detectsNativeRuntimeError() {
        val msg = "java.lang.UnsatisfiedLinkError: /data/data/com.codeforge.app/files/home/.cache/composeai/" +
            "robolectric-native/sandbox-libraries/runtime-sdk37-linux-aarch64/libandroid_runtime.so: dlopen failed: " +
            "library \"libdl.so.2\" not found"
        assertEquals(GradleRunError.NativeRuntimeUnavailable, GradleRunError.classify(listOf("BUILD FAILED", msg)))
    }

    @Test
    fun otherMessagesAndEmpty() {
        assertEquals(GradleRunError.Message("Task not found"), GradleRunError.classify(listOf("Task not found\nmore")))
        assertNull(GradleRunError.classify(emptyList()))
    }
}
