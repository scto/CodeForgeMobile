package com.codeforge.libs.terminal_engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UbuntuSupportTest {

    @Test fun picksNewestPointRelease() {
        val sums = """
            7b2dced6dd56ad5e4a813fa25c8de307b655fdabc6ea9213175a92c48dabb048 *ubuntu-base-24.04.3-base-arm64.tar.gz
            04207713ece899c3740823d33690441ad3a7f0ded1101aca744e2b0f37ac7ff2 *ubuntu-base-24.04.4-base-arm64.tar.gz
            a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2 *ubuntu-base-24.04.5-base-arm64.tar.gz
            1111111111111111111111111111111111111111111111111111111111111111 *ubuntu-base-24.04.9-base-amd64.tar.gz
        """.trimIndent()
        assertEquals(
            "ubuntu-base-24.04.5-base-arm64.tar.gz" to "a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2",
            pickUbuntuBase(sums, "arm64"),
        )
        assertNull(pickUbuntuBase(sums, "armhf"))
    }

    @Test fun parsesAptIndex() {
        val index = """
            Package: libtalloc
            Version: 2.6.0
            Filename: pool/main/libt/libtalloc/libtalloc_2.6.0_aarch64.deb
            SHA256: 9e1a28ccd53d96cf3f45ee51275f006f642cada4ee551dc38a1a96d4978d753d

            Package: proot
            Version: 5.1.107.105
            Depends: libandroid-shmem, libtalloc
            Filename: pool/main/p/proot/proot_5.1.107.105_aarch64.deb
            SHA256: da329490a50b9708d3be17357013cb3cd1c20b84c1849b51d437cb19ea2b1439
        """.trimIndent()
        val parsed = AptIndex.parse("https://repo", index)
        assertEquals("https://repo/pool/main/p/proot/proot_5.1.107.105_aarch64.deb", parsed.getValue("proot").url)
        assertEquals("9e1a28ccd53d96cf3f45ee51275f006f642cada4ee551dc38a1a96d4978d753d", parsed.getValue("libtalloc").sha256)
    }

    @Test fun speedOverWindow() {
        val w = SpeedWindow(windowMs = 5_000)
        assertEquals(0, w.add(0, 0))
        assertEquals(1_000, w.add(1_000, 1_000))
        assertEquals(1_000, w.add(2_000, 2_000))
        // Nach 6 s fällt der erste Messpunkt aus dem Fenster: (10 000 − 1 000) Bytes in 5 s
        assertEquals(1_800, w.add(6_000, 10_000))
    }
}
