package com.codeforge.core.domain.security

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VirusTotalTest {
    private val sha = "a".repeat(64)
    private val flagged = VirusTotalResult.Found(sha, VirusTotalStats(malicious = 3, suspicious = 1, undetected = 60))
    private val clean = VirusTotalResult.Found(sha, VirusTotalStats(harmless = 10, undetected = 60))

    @Test
    fun parsesAnalysisStats() {
        val body = """
            {"data":{"id":"$sha","attributes":{"meaningful_name":"x.zip",
            "last_analysis_stats":{"malicious":2,"suspicious":1,"harmless":0,"undetected":70,"timeout":0}}}}
        """.trimIndent()
        val r = VirusTotalReportParser.parse(sha, body) as VirusTotalResult.Found
        assertEquals(VirusTotalStats(2, 1, 0, 70), r.stats)
        assertEquals("x.zip", r.name)
        assertEquals(3, r.stats.detections)
    }

    @Test
    fun mapsHttpStatus() {
        assertEquals(VirusTotalResult.NotFound(sha), VirusTotalReportParser.forStatus(sha, 404))
        assertEquals(VirusTotalResult.Reason.QUOTA, (VirusTotalReportParser.forStatus(sha, 429) as VirusTotalResult.Failed).reason)
        assertEquals(VirusTotalResult.Reason.UNAUTHORIZED, (VirusTotalReportParser.forStatus(sha, 401) as VirusTotalResult.Failed).reason)
        assertTrue(VirusTotalReportParser.parse(sha, "kein json") is VirusTotalResult.Failed)
    }

    @Test
    fun policyFollowsMode() {
        val warn = VirusTotalSettings(VirusTotalMode.WARN, "k")
        val block = VirusTotalSettings(VirusTotalMode.BLOCK, "k")
        assertEquals(VirusTotalDecision.Warn(flagged), VirusTotalPolicy.decide(warn, flagged))
        assertEquals(VirusTotalDecision.Block(flagged), VirusTotalPolicy.decide(block, flagged))
        assertEquals(VirusTotalDecision.Allow(clean), VirusTotalPolicy.decide(block, clean))
        // Ohne Schlüssel oder ausgeschaltet: keine Prüfung.
        assertEquals(VirusTotalDecision.Allow(), VirusTotalPolicy.decide(VirusTotalSettings(VirusTotalMode.BLOCK, ""), flagged))
        assertEquals(VirusTotalDecision.Allow(), VirusTotalPolicy.decide(VirusTotalSettings(VirusTotalMode.OFF, "k"), flagged))
    }

    @Test
    fun unknownAndFailuresAllowed() {
        val unknown = VirusTotalResult.NotFound(sha)
        val failed = VirusTotalResult.Failed(sha, VirusTotalResult.Reason.NETWORK)
        val block = VirusTotalSettings(VirusTotalMode.BLOCK, "k")
        assertEquals(VirusTotalDecision.Allow(unknown), VirusTotalPolicy.decide(block, unknown))
        assertEquals(VirusTotalDecision.Block(unknown), VirusTotalPolicy.decide(block.copy(blockUnknown = true), unknown))
        assertEquals(VirusTotalDecision.Allow(failed), VirusTotalPolicy.decide(block.copy(blockUnknown = true), failed))
    }

    @Test
    fun hashesFiles() {
        val f = File.createTempFile("vtcheck", ".txt").apply { writeText("abc"); deleteOnExit() }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", f.sha256Hex())
        assertEquals("https://www.virustotal.com/gui/file/$sha", flagged.reportUrl)
    }
}
