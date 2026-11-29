package com.hptunnel.vpn

import java.net.HttpURLConnection
import java.net.URI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.system.measureTimeMillis

/** Active HTTPS probes. Call only while the user has an active WireGuard tunnel. */
data class DiagnosticsResult(
    val latencyMs: Long?,
    val jitterMs: Long?,
    val probeFailurePercent: Int,
    val downloadMbps: Double?,
    val uploadMbps: Double?,
    val score: Int,
    val testedAtMillis: Long,
    val notes: List<String>
)

object TunnelDiagnostics {
    private const val TRACE_URL = "https://www.cloudflare.com/cdn-cgi/trace"
    private const val DOWNLOAD_URL = "https://speed.cloudflare.com/__down?bytes=3000000"
    private const val UPLOAD_URL = "https://speed.cloudflare.com/__up"

    fun run(): DiagnosticsResult {
        val notes = mutableListOf<String>()
        val samples = mutableListOf<Long>()
        var failures = 0
        repeat(6) {
            try {
                val elapsed = measureTimeMillis {
                    request(TRACE_URL, "GET") { input -> input.readBytes() }
                }
                samples += elapsed
            } catch (_: Exception) { failures++ }
            Thread.sleep(250)
        }
        val latency = samples.takeIf { it.isNotEmpty() }?.let { values ->
            val sorted = values.sorted()
            val mid = sorted.size / 2
            if (sorted.size % 2 == 1) sorted[mid] else ((sorted[mid - 1] + sorted[mid]) / 2.0).roundToInt().toLong()
        }
        val jitter = samples.takeIf { it.size >= 2 }?.let { values ->
            val deltas = values.zipWithNext { a, b -> kotlin.math.abs(a - b) }.sorted()
            val mid = deltas.size / 2
            if (deltas.size % 2 == 1) deltas[mid] else ((deltas[mid - 1] + deltas[mid]) / 2.0).roundToInt().toLong()
        }
        if (samples.isEmpty()) notes += "HTTPS probe failed; check tunnel routing and internet access."
        if (failures > 0) notes += "Probe failure rate is an HTTPS request failure rate, not ICMP packet loss."

        val download = try { measureDownload() } catch (_: Exception) {
            notes += "Download test unavailable."; null
        }
        val upload = try { measureUpload() } catch (_: Exception) {
            notes += "Upload test unavailable."; null
        }
        val failurePercent = (failures * 100.0 / 6.0).roundToInt()
        val score = score(latency, jitter, failurePercent, download, upload)
        return DiagnosticsResult(latency, jitter, failurePercent, download, upload, score, System.currentTimeMillis(), notes)
    }

    private fun measureDownload(): Double {
        var bytes = 0L
        val elapsed = measureTimeMillis {
            request(DOWNLOAD_URL, "GET") { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) { val n = input.read(buffer); if (n < 0) break; bytes += n }
            }
        }.coerceAtLeast(1L)
        require(bytes > 0) { "Empty download response" }
        return bytes * 8.0 / elapsed / 1000.0
    }

    private fun measureUpload(): Double {
        val payload = ByteArray(1_000_000)
        val elapsed = measureTimeMillis {
            val connection = (URI.create(UPLOAD_URL).toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 7000; readTimeout = 12000
                setRequestProperty("Content-Type", "application/octet-stream")
                setFixedLengthStreamingMode(payload.size)
            }
            try {
                connection.outputStream.use { it.write(payload) }
                val code = connection.responseCode
                require(code in 200..299) { "Upload endpoint returned HTTP $code" }
                connection.inputStream.use { it.readBytes() }
            } finally { connection.disconnect() }
        }.coerceAtLeast(1L)
        return payload.size * 8.0 / elapsed / 1000.0
    }

    private fun <T> request(url: String, method: String, consume: (java.io.InputStream) -> T): T {
        val connection = (URI.create(url).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = method; connectTimeout = 5000; readTimeout = 7000
            setRequestProperty("Cache-Control", "no-cache")
        }
        try {
            val code = connection.responseCode
            require(code in 200..299) { "HTTP $code" }
            return connection.inputStream.use(consume)
        } finally { connection.disconnect() }
    }

    private fun score(latency: Long?, jitter: Long?, failures: Int, down: Double?, up: Double?): Int {
        if (latency == null) return 0
        val latencyPart = (100.0 - latency / 8.0).coerceIn(0.0, 100.0) * 0.35
        val jitterPart = (100.0 - (jitter ?: 100L) / 5.0).coerceIn(0.0, 100.0) * 0.20
        val reliabilityPart = (100 - failures).coerceIn(0, 100) * 0.25
        val speedPart = (((down ?: 0.0).coerceAtMost(100.0) / 100.0 * 65.0) + ((up ?: 0.0).coerceAtMost(50.0) / 50.0 * 35.0)) * 0.20
        return (latencyPart + jitterPart + reliabilityPart + speedPart).roundToInt().coerceIn(0, 100)
    }
}
