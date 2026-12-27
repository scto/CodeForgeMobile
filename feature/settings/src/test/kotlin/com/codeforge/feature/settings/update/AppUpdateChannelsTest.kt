package com.codeforge.feature.settings.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppUpdateChannelsTest {
    private fun info(code: Long, pre: Boolean) = AppUpdateInfo(code, "v$code", "https://x/a.apk", "0".repeat(64), 1, "", pre)

    @Test
    fun betaWhenEnabledAndNewer() {
        val stable = info(31_600, false)
        val beta = info(31_601, true)
        assertEquals(stable, AppUpdateChannels.pick(stable, beta, includePrereleases = false))
        assertEquals(beta, AppUpdateChannels.pick(stable, beta, includePrereleases = true))
        assertEquals(stable, AppUpdateChannels.pick(stable, info(31_500, true), includePrereleases = true))
    }

    @Test
    fun missingEntries() {
        val beta = info(31_601, true)
        assertEquals(beta, AppUpdateChannels.pick(null, beta, includePrereleases = true))
        assertNull(AppUpdateChannels.pick(null, beta, includePrereleases = false))
        assertNull(AppUpdateChannels.pick(null, null, includePrereleases = true))
    }
}
