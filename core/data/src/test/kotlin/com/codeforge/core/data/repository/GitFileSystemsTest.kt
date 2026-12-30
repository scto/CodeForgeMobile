package com.codeforge.core.data.repository

import org.eclipse.jgit.util.FS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class GitFileSystemsTest {

    @Test
    fun sharedStorageNoSymlinks() {
        val fs = GitFileSystems.forDirectory(File("/storage/emulated/0/app"))
        assertFalse(fs.supportsSymlinks())
        assertFalse(fs.newInstance().supportsSymlinks())
        assertFalse(fs.supportsExecute())
        assertFalse(fs.newInstance().supportsExecute())
    }

    @Test
    fun appStorageDetectedFs() {
        assertEquals(FS.DETECTED, GitFileSystems.forDirectory(File("/data/data/com.codeforge.app/files/home/p")))
    }
}
