package com.codeforge.feature.filetree

import java.io.File
import java.nio.file.attribute.PosixFilePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileAttributesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun posixWithOctal() {
        assertEquals("rwxr-x--- (750)", FileAttributesReader.formatPosix(PosixFilePermissions.fromString("rwxr-x---")))
        assertEquals("rw-r--r-- (644)", FileAttributesReader.formatPosix(PosixFilePermissions.fromString("rw-r--r--")))
    }

    @Test
    fun mimeTypes() {
        assertEquals("text/x-kotlin", FileMimeTypes.forName("A.kt", false))
        assertEquals("inode/directory", FileMimeTypes.forName("src", true))
        assertEquals("application/octet-stream", FileMimeTypes.forName("noext", false))
    }

    @Test
    fun folderContentsRecursive() {
        val dir = tmp.newFolder("d")
        File(dir, "a.txt").writeText("abc")
        File(dir, "sub").mkdir()
        File(dir, "sub/b.txt").writeText("de")
        val c = FileAttributesReader.contents(dir)
        assertEquals(2, c.files)
        assertEquals(1, c.folders)
        assertEquals(5L, c.bytes)
        assertFalse(c.truncated)
    }
}
