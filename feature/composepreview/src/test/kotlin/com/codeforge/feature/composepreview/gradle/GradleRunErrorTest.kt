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
    fun detectsAndroidAllFetch() {
        val lines = listOf(
            "java.lang.AssertionError: Failed to fetch maven artifact org.robolectric:android-all-instrumented:17-x-i7",
            "Caused by: java.net.UnknownHostException: gcp.mirrors.maven.org",
        )
        assertEquals(GradleRunError.AndroidAllDownload("gcp.mirrors.maven.org"), GradleRunError.classify(lines))
        assertEquals(
            GradleRunError.AndroidAllDownload(null),
            GradleRunError.classify(listOf("Failed to fetch maven artifact org.robolectric:android-all:1"))
        )
    }

    @Test
    fun skipsTaskStatusLines() {
        val lines = listOf(
            "> Task :build-logic:convention:checkKotlinGradlePluginConfigurationErrors SKIPPED",
            "BUILD FAILED in 12s",
            "e: Unresolved reference 'Variant'",
        )
        assertEquals(GradleRunError.Message("e: Unresolved reference 'Variant'"), GradleRunError.classify(lines))
        assertNull(GradleRunError.classify(listOf("> Task :a:b FAILED")))
    }

    @Test
    fun otherMessagesAndEmpty() {
        assertEquals(GradleRunError.Message("Task not found"), GradleRunError.classify(listOf("Task not found\nmore")))
        assertNull(GradleRunError.classify(emptyList()))
    }
}
