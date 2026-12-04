// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingUiStateTest {
    @Test
    fun `Loslegen braucht Speicher und App-Installation, Benachrichtigungen sind optional`() {
        assertFalse(OnboardingUiState().requiredPermissionsGranted)
        assertFalse(OnboardingUiState(storagePermissionGranted = true).requiredPermissionsGranted)
        assertFalse(OnboardingUiState(installPackagesGranted = true).requiredPermissionsGranted)
        assertTrue(OnboardingUiState(storagePermissionGranted = true, installPackagesGranted = true).requiredPermissionsGranted)
    }
}

class ToolchainChoiceTest {
    @org.junit.Test
    fun standardIstAndroid37() {
        org.junit.Assert.assertEquals(
            "codeforge-env setup --jdk 21 --sdk 37.0.0 --platform 37.0 --ndk r29 --cmake 4.1.2",
            ToolchainChoice().toOptions().toCommand()
        )
    }

    @org.junit.Test
    fun auswahlWirdUebergeben() {
        org.junit.Assert.assertEquals(
            "codeforge-env setup --jdk 25 --sdk 36.0.0 --platform 36 --ndk r30 --cmake 3.31.6",
            ToolchainChoice(android = "36", jdk = "25", ndk = "r30", cmake = "3.31.6").toOptions().toCommand()
        )
        org.junit.Assert.assertEquals(
            "codeforge-env setup --jdk 17 --sdk 37.0.0 --platform 37.0 --no-ndk --cmake 4.1.2",
            ToolchainChoice(jdk = "17", ndk = "").toOptions().toCommand()
        )
    }
}
