package com.codeforge.core.domain.storage

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedStorageTest {

    @Test
    fun sharedStorageDetected() {
        assertTrue(SharedStorage.contains("/storage/emulated/0/Projekte/app"))
        assertTrue(SharedStorage.contains("/sdcard/app"))
        assertTrue(SharedStorage.contains("/sdcard"))
        assertTrue(SharedStorage.contains("/mnt/media_rw/1234-5678/app"))
    }

    @Test
    fun appStorageNotShared() {
        assertFalse(SharedStorage.contains("/data/data/com.codeforge.app/files/home/projects/app"))
        assertFalse(SharedStorage.contains("/data/user/0/com.codeforge.app/files/home"))
        assertFalse(SharedStorage.contains("/storagex/app"))
        assertFalse(SharedStorage.contains(""))
    }
}
