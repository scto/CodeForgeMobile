package com.codeforge.core.data.repository

import com.codeforge.core.domain.extension.RequirementContribution
import com.codeforge.core.domain.extension.RequirementManager
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstalledByLedgerTest {
    private val dir: File = Files.createTempDirectory("ledger").toFile()
    private val ledger = InstalledByLedger(File(dir, InstalledByLedger.FILE_NAME))
    private val node = RequirementContribution(RequirementManager.PKG, "nodejs")
    private val pyright = RequirementContribution(RequirementManager.NPM, "pyright")

    @Test
    fun releasesUnsharedOnly() {
        ledger.add("python-suite", node)
        ledger.add("python-suite", pyright)
        ledger.add("bash-suite", node)
        val released = ledger.release("python-suite")
        assertEquals(listOf("npm:pyright"), released.map { it.key })
        assertEquals(listOf("bash-suite"), ledger.entries().map { it.owner })
        assertEquals(listOf("pkg:nodejs"), ledger.release("bash-suite").map { it.key })
        assertTrue(ledger.entries().isEmpty())
    }

    @Test
    fun unknownOwnerReleasesNothing() {
        ledger.add("a", node)
        ledger.add("a", node)
        assertEquals(1, ledger.entries().size)
        assertTrue(ledger.release("b").isEmpty())
    }
}
