package com.codeforge.core.domain.extension

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionApiLevelTest {
    private fun manifest(api: Int, vararg perms: String) =
        """{"id": "dev.x", "name": "X", "version": "1.0.0", "apiVersion": $api, "entryPointClass": "dev.x.P", """ +
            """"permissions": [${perms.joinToString { "\"$it\"" }}]}"""

    @Test
    fun newPermissionNeedsItsApiLevel() {
        val result = PluginManifestParser.parse(manifest(5, "git.credentials"))
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("apiVersion 9"))
        assertTrue(PluginManifestParser.parse(manifest(9, "git.credentials")).isSuccess)
    }

    @Test
    fun olderMismatchStaysCompatible() {
        assertTrue(PluginManifestParser.parse(manifest(4, "files.read")).isSuccess)
        assertEquals(setOf("files.read"), PluginPermissions.newerThan(setOf("files.read", "commands"), 4))
    }

    @Test
    fun everyPermissionHasKnownLevel() {
        PluginPermissions.SINCE_API.forEach { (perm, api) ->
            assertTrue(perm, perm in PluginPermissions.ALL && api in 2..PluginApiVersion.CURRENT)
        }
    }
}
