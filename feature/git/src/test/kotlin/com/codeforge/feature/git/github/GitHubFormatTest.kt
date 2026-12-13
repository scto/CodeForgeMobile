package com.codeforge.feature.git.github

import org.junit.Assert.assertEquals
import org.junit.Test

class GitHubFormatTest {
    @Test
    fun ages() {
        val now = 10_000_000_000L
        assertEquals(GitHubFormat.AgeUnit.NOW to 0L, GitHubFormat.age(now - 5_000, now))
        assertEquals(GitHubFormat.AgeUnit.MINUTES to 5L, GitHubFormat.age(now - 5 * 60_000L, now))
        assertEquals(GitHubFormat.AgeUnit.DAYS to 5L, GitHubFormat.age(now - 5 * 86_400_000L, now))
        assertEquals(GitHubFormat.AgeUnit.YEARS to 1L, GitHubFormat.age(now - 400 * 86_400_000L, now))
    }

    @Test
    fun rateLimitHelpers() {
        assertEquals(58L, GitHubFormat.minutesUntil(resetEpochSeconds = 3_480, nowMillis = 1_000))
        assertEquals(0L, GitHubFormat.minutesUntil(resetEpochSeconds = 1, nowMillis = 5_000))
        assertEquals(0.5f, GitHubFormat.usedFraction(2500, 5000), 0.0001f)
        assertEquals(0f, GitHubFormat.usedFraction(1, 0), 0.0001f)
    }
}
