package com.codeforge.feature.sdkmanager

import com.codeforge.core.domain.model.ToolItem
import com.codeforge.core.domain.model.ToolType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SdkQueuePlannerTest {

    private val items = mapOf(
        ToolType.PLATFORM to listOf(item("platforms;android-36", "36.0", true), item("platforms;android-37", "37.0")),
        ToolType.BUILD_TOOLS to listOf(
            item("build-tools;36.0.0", "36.0.0", true),
            item("build-tools;37.0.0", "37.0.0"),
            item("build-tools;37.0.3", "37.0.3"),
        ),
        ToolType.PLATFORM_TOOLS to listOf(item("platform-tools;36.0.0", "36.0.0", true)),
    )

    private fun item(id: String, version: String, installed: Boolean = false) = ToolItem(id, version, installed, null)

    @Test
    fun switchApiTo37() {
        val steps = SdkQueuePlanner.switchApi({ items[it].orEmpty() }, 37)
        assertEquals(
            listOf("platforms;android-36", "build-tools;36.0.0", "platforms;android-37", "build-tools;37.0.3"),
            steps.map { it.id },
        )
        assertEquals(listOf(SdkStepAction.UNINSTALL, SdkStepAction.UNINSTALL), steps.take(2).map { it.action })
        // Platform-Tools ohne Version 37 bleiben unangetastet.
        assertTrue(steps.none { it.type == ToolType.PLATFORM_TOOLS })
    }

    @Test
    fun toggleAddsReplacesAndRemoves() {
        val bt = item("build-tools;37.0.3", "37.0.3")
        val one = SdkQueuePlanner.toggle(emptyList(), bt, SdkStepAction.INSTALL)
        assertEquals(1, one.size)
        val replaced = SdkQueuePlanner.toggle(one, bt, SdkStepAction.UNINSTALL)
        assertEquals(SdkStepAction.UNINSTALL, replaced.single().action)
        assertTrue(SdkQueuePlanner.toggle(replaced, bt, SdkStepAction.UNINSTALL).isEmpty())
    }

    @Test
    fun removalsRunFirst() {
        val steps = listOf(
            SdkQueueStep("a", "1", ToolType.NDK, SdkStepAction.INSTALL),
            SdkQueueStep("b", "1", ToolType.NDK, SdkStepAction.UNINSTALL),
            SdkQueueStep("c", "1", ToolType.NDK, SdkStepAction.UNINSTALL, SdkStepStatus.DONE),
        )
        assertEquals(listOf("b", "a"), SdkQueuePlanner.executionOrder(steps).map { it.id })
    }

    @Test
    fun apiLevelsDescending() {
        assertEquals(listOf(37, 36), SdkQueuePlanner.apiLevels(items.getValue(ToolType.PLATFORM)))
    }
}
