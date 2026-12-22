// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingUiStateTest {
    @Test
    fun requiredPermissions() {
        assertFalse(OnboardingUiState().requiredPermissionsGranted)
        assertFalse(OnboardingUiState(storagePermissionGranted = true).requiredPermissionsGranted)
        assertFalse(OnboardingUiState(notificationPermissionGranted = true).requiredPermissionsGranted)
        assertTrue(OnboardingUiState(storagePermissionGranted = true, notificationPermissionGranted = true).requiredPermissionsGranted)
    }

    @Test
    fun storageNeedsReserve() {
        val components = SetupPlan.components(setOf(SetupProfile.KOTLIN_JAVA), SetupPlanTest.CATALOG)
        val need = SetupPlan.estimate(components).installedMb
        assertTrue(OnboardingUiState(components = components, storage = StorageInfo(64_000, need + 2_000L)).enoughStorage)
        assertFalse(OnboardingUiState(components = components, storage = StorageInfo(64_000, need + 100L)).enoughStorage)
    }
}
