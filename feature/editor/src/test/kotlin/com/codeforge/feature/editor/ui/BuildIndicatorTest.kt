package com.codeforge.feature.editor.ui

import com.codeforge.core.domain.runtime.IdeFinished
import com.codeforge.core.domain.runtime.IdeProgressKind
import com.codeforge.core.domain.runtime.IdeProgressRegistry
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class BuildIndicatorTest {
    @Test
    fun runningWinsOverLastResult() {
        assertEquals(BuildIndicator.RUNNING, buildIndicator(running = true, lastFailed = true))
        assertEquals(BuildIndicator.FAILED, buildIndicator(running = false, lastFailed = true))
        assertEquals(BuildIndicator.SUCCEEDED, buildIndicator(running = false, lastFailed = false))
        assertEquals(BuildIndicator.IDLE, buildIndicator(running = false, lastFailed = null))
    }

    @Test
    fun registryReportsFinishedBuilds() = runBlocking {
        val next = async { IdeProgressRegistry.finished.first { it.title == "assembleTest" } }
        yield()
        val id = IdeProgressRegistry.begin(IdeProgressKind.GRADLE, "assembleTest")
        IdeProgressRegistry.end(id, failed = true)
        assertEquals(IdeFinished(IdeProgressKind.GRADLE, "assembleTest", true), next.await())
    }
}
