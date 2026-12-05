package com.codeforge.feature.build

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskScopeTest {
    @Test fun qualifiesOnlyPlainTasks() {
        assertEquals(listOf(":app:assembleDebug", ":lib:test"), TaskScope.qualify(listOf("assembleDebug", ":lib:test"), ":app"))
        assertEquals(listOf("assembleDebug"), TaskScope.qualify(listOf("assembleDebug"), null))
        assertEquals(listOf("assembleDebug"), TaskScope.qualify(listOf("assembleDebug"), ":"))
    }
}
