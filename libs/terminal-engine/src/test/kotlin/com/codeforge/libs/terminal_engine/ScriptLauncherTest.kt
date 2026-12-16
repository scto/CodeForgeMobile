package com.codeforge.libs.terminal_engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScriptLauncherTest {
    private val p = "/data/data/com.codeforge.app/files/usr"

    @Test
    fun mapsMissingInterpreters() {
        assertEquals(listOf("$p/bin/bash"), ScriptLauncher.parse("#!/bin/bash", p) { false })
        assertEquals(listOf("$p/bin/python3", "-u"), ScriptLauncher.parse("#!/usr/bin/env python3 -u", p) { false })
        assertEquals(listOf("$p/bin/sh", "-e"), ScriptLauncher.parse("#! /bin/sh -e", p) { false })
    }

    @Test
    fun keepsBinaries() {
        assertNull(ScriptLauncher.parse("\u007FELF", p) { false })
        assertNull(ScriptLauncher.parse("#!/system/bin/sh", p) { it == "/system/bin/sh" })
    }
}
