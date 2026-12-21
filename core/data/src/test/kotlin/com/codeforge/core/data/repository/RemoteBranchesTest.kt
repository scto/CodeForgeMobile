package com.codeforge.core.data.repository

import org.eclipse.jgit.lib.ObjectId
import org.eclipse.jgit.lib.ObjectIdRef
import org.eclipse.jgit.lib.Ref
import org.eclipse.jgit.lib.SymbolicRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteBranchesTest {
    private val a = ObjectId.fromString("1111111111111111111111111111111111111111")
    private val b = ObjectId.fromString("2222222222222222222222222222222222222222")

    private val main = head("refs/heads/main", a)
    private val dev = head("refs/heads/dev", b)
    private val tag = head("refs/tags/v1", b)

    @Test
    fun symbolicHeadNamesDefault() {
        val refs = mapOf(main.name to main, dev.name to dev, tag.name to tag, "HEAD" to SymbolicRef("HEAD", main))
        val result = remoteBranchesOf(refs)
        assertEquals(listOf("dev", "main"), result.branches)
        assertEquals("main", result.defaultBranch)
    }

    @Test
    fun plainHeadMatchesById() {
        val refs = mapOf(main.name to main, dev.name to dev, "HEAD" to head("HEAD", b))
        assertEquals("dev", remoteBranchesOf(refs).defaultBranch)
        assertNull(remoteBranchesOf(mapOf(main.name to main)).defaultBranch)
    }
}

private fun head(name: String, id: ObjectId): Ref = ObjectIdRef.PeeledNonTag(Ref.Storage.NETWORK, name, id)
