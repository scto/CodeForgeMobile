package com.codeforge.libs.lsp_client

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LspUnsupportedTest {
    private fun err(s: String) = Json.parseToJsonElement(s) as JsonObject

    @Test
    fun detectsUnsupported() {
        assertTrue(LspUnsupported.matches(err("""{"code":-32601,"message":"Method not found"}""")))
        assertTrue(LspUnsupported.matches(err("""{"code":-32603,"message":"Internal error","data":"kotlin.NotImplementedError: An operation is not implemented"}""")))
        assertTrue(LspUnsupported.matches(err("""{"code":-32603,"message":"java.lang.UnsupportedOperationException"}""")))
    }

    @Test
    fun keepsRealErrors() {
        assertFalse(LspUnsupported.matches(err("""{"code":-32603,"message":"Project is already disposed"}""")))
    }
}
