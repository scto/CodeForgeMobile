// Modul: :core:domain
package com.codeforge.core.domain.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SdkSetupOptionsTest {
    @Test
    fun `feste Zielumgebung als Kommando`() {
        assertEquals(
            "codeforge-env setup --jdk 21 --sdk 37.0.0 --platform 37.0 --ndk r29 --cmake 4.1.2",
            SdkSetupOptions().toCommand()
        )
    }

    @Test
    fun `Auswahl aus dem Onboarding`() {
        assertEquals(
            "codeforge-env setup --jdk 17 --sdk 36.0.0 --platform 36 --ndk r27 --cmake 3.22.1",
            SdkSetupOptions.fromChoice(android = "36", jdk = "17", ndk = "r27", cmake = "3.22.1").toCommand()
        )
        assertEquals(SdkSetupOptions(), SdkSetupOptions.fromChoice("37", "21", "r29", "4.1.2"))
        assertEquals(
            "codeforge-env setup --jdk 21 --sdk 37.0.0 --platform 37.0 --no-ndk --no-cmake",
            SdkSetupOptions.fromChoice("37", "21", SdkSetupOptions.SKIP, SdkSetupOptions.SKIP).toCommand()
        )
    }

    @Test
    fun `unsichere Versionsangaben werden abgelehnt`() {
        assertThrows(IllegalArgumentException::class.java) { SdkSetupOptions(jdk = "21; rm -rf /") }
    }
}
