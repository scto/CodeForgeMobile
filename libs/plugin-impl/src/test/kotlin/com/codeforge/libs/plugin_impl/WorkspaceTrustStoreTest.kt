package com.codeforge.libs.plugin_impl

import com.codeforge.core.domain.workspace.WorkspaceFolderRef
import com.codeforge.core.domain.workspace.WorkspaceSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WorkspaceTrustStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun persistsDecisions() {
        val file = File(tmp.root, "trust.json")
        val s = WorkspaceSession(null, listOf(WorkspaceFolderRef("/p")))
        val store = WorkspaceTrustStore(file)
        assertFalse(store.isDecided(s))
        store.setTrusted(s, false)
        assertTrue(store.isDecided(s))
        assertFalse(store.isTrusted(s))
        store.setTrusted(s, true)
        val reloaded = WorkspaceTrustStore(file)
        assertTrue(reloaded.isTrusted(s))
        assertEquals(2, store.revision.value)
    }
}
