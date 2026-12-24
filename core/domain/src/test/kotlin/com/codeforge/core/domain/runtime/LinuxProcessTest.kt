package com.codeforge.core.domain.runtime

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LinuxProcessTest {

    @After
    fun reset() {
        LinuxProcess.wrapper = null
    }

    @Test
    fun unwrappedStaysUnchanged() {
        val p = LinuxProcess.prepare(listOf("/usr/bin/java", "-version"), mapOf("A" to "1"))
        assertEquals(listOf("/usr/bin/java", "-version"), p.command)
        assertEquals(mapOf("A" to "1"), p.environment)
    }

    @Test
    fun systemProgramsStayDirect() {
        LinuxProcess.wrapper = LinuxProcess.Wrapper { c, e, d -> LinuxProcess.Prepared(listOf("proot") + c, e, d) }
        assertEquals(listOf("/system/bin/logcat"), LinuxProcess.prepare(listOf("/system/bin/logcat")).command)
        assertEquals(listOf("proot", "java"), LinuxProcess.prepare(listOf("java")).command)
    }

    @Test
    fun whichSearchesGuestRoot() {
        val root = Files.createTempDirectory("rootfs").toFile()
        val java = File(root, "usr/bin/java").apply { parentFile.mkdirs(); writeText("#!/bin/sh"); setExecutable(true) }
        assertNull(LinuxProcess.which("java", emptyList()))
        LinuxProcess.wrapper = object : LinuxProcess.Wrapper {
            override fun wrap(command: List<String>, environment: Map<String, String>, workingDirectory: File?) = null
            override fun guestRoot(): String = root.path
        }
        assertEquals(java.path, LinuxProcess.which("java", emptyList()))
        assertEquals(java.path, LinuxProcess.which("/usr/bin/java", emptyList()))
        root.deleteRecursively()
    }
}
