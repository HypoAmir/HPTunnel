package com.hptunnel.vpn

import kotlin.math.roundToInt

/** Aggregated result for one saved WireGuard profile. Null means insufficient valid data. */
data class ProfileComparison(
    val profileId: String,
    val profileName: String,
    val endpoint: String,
    val latencyMs: Long?,
    val jitterMs: Long?,
    val probeFailurePercent: Int?,
    val downloadMbps: Double?,
    val uploadMbps: Double?,
    val score: Int?,
    val validRounds: Int,
    val totalRounds: Int,
    val notes: List<String>
)

data class ProfileComparisonReport(
    val results: List<ProfileComparison>,
    val recommendedProfileId: String?,
    val restoredOriginalTunnel: Boolean,
    val restoreError: String? = null
)

object ProfileComparisonEngine {
    private fun median(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }

    /** Two independent full diagnostic rounds are combined using medians to reduce transient spikes. */
    fun combine(id: String, name: String, endpoint: String, rounds: List<DiagnosticsResult>, totalRounds: Int = 2): ProfileComparison {
        val valid = rounds.filter { it.latencyMs != null }
        val latency = median(valid.mapNotNull { it.latencyMs?.toDouble() })?.roundToInt()?.toLong()
        val jitter = median(valid.mapNotNull { it.jitterMs?.toDouble() })?.roundToInt()?.toLong()
        val failures = median(valid.map { it.probeFailurePercent.toDouble() })?.roundToInt()
        val down = median(valid.mapNotNull { it.downloadMbps })
        val up = median(valid.mapNotNull { it.uploadMbps })
        // Strict ranking: both rounds need valid tunnel probes and both speed directions.
        // Missing speed data is not silently treated as zero throughput.
        val speedComplete = valid.size == totalRounds && valid.all { it.downloadMbps != null && it.uploadMbps != null }
        val score = if (latency == null || failures == null || valid.size < totalRounds || !speedComplete) null else {
            val latencyPart = (100.0 - latency / 8.0).coerceIn(0.0, 100.0) * 0.35
            val jitterPart = (100.0 - (jitter ?: 100L) / 5.0).coerceIn(0.0, 100.0) * 0.20
            val reliabilityPart = (100 - failures).coerceIn(0, 100) * 0.25
            val speedPart = (((down ?: 0.0).coerceAtMost(100.0) / 100.0 * 65.0) + ((up ?: 0.0).coerceAtMost(50.0) / 50.0 * 35.0)) * 0.20
            (latencyPart + jitterPart + reliabilityPart + speedPart).roundToInt().coerceIn(0, 100)
        }
        val notes = rounds.flatMap { it.notes }.distinct().toMutableList()
        if (valid.size < totalRounds) notes += "Only ${valid.size} of $totalRounds rounds had a valid HTTPS probe; score is provisional."
        if (valid.isEmpty()) notes += "No valid tunnel-routed HTTPS probe; this profile is not rankable."
        if (valid.isNotEmpty() && !speedComplete) notes += "Both download and upload measurements are required in every round for a comparable score."
        return ProfileComparison(id, name, endpoint, latency, jitter, failures, down, up, score, valid.size, totalRounds, notes)
    }

    fun rank(results: List<ProfileComparison>): List<ProfileComparison> = results.sortedWith(
        compareByDescending<ProfileComparison> { it.score != null }
            .thenByDescending { it.score ?: -1 }
            .thenBy { it.latencyMs ?: Long.MAX_VALUE }
            .thenBy { it.jitterMs ?: Long.MAX_VALUE }
    )
}
