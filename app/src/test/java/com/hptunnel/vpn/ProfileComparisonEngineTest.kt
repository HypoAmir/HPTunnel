package com.hptunnel.vpn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileComparisonEngineTest {
    private fun sample(latency: Long, jitter: Long, failures: Int, down: Double, up: Double) =
        DiagnosticsResult(latency, jitter, failures, down, up, 80, 1L, emptyList())

    @Test fun combinesTwoValidRoundsAndProducesBoundedScore() {
        val result = ProfileComparisonEngine.combine(
            "a", "A", "vpn.example:51820",
            listOf(sample(40, 4, 0, 80.0, 30.0), sample(60, 8, 10, 70.0, 25.0))
        )
        assertEquals(50L, result.latencyMs)
        assertEquals(6L, result.jitterMs)
        assertEquals(5, result.probeFailurePercent)
        assertEquals(2, result.validRounds)
        assertTrue(result.score in 0..100)
    }

    @Test fun refusesToScoreWhenOneRoundIsInvalid() {
        val result = ProfileComparisonEngine.combine(
            "a", "A", "vpn.example:51820",
            listOf(sample(40, 4, 0, 80.0, 30.0), sample(0, 0, 100, 0.0, 0.0).copy(latencyMs = null))
        )
        assertNull(result.score)
        assertEquals(1, result.validRounds)
    }

    @Test fun rankPutsScoredProfilesBeforeUnscoredProfiles() {
        val good = ProfileComparisonEngine.combine("good", "Good", "a:1", listOf(sample(30, 2, 0, 90.0, 40.0), sample(35, 3, 0, 90.0, 40.0)))
        val unknown = ProfileComparisonEngine.combine("unknown", "Unknown", "b:1", emptyList())
        assertEquals(listOf("good", "unknown"), ProfileComparisonEngine.rank(listOf(unknown, good)).map { it.profileId })
    }
}
