package com.hptunnel.vpn.v2ray

import java.util.Base64
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class V2RayProfile(
    val id: String,
    val name: String,
    val protocol: String,
    val server: String,
    val port: Int?,
    val raw: String,
    val sourceUrl: String? = null
)

data class V2RaySubscription(
    val id: String,
    val name: String,
    val url: String,
    val info: SubscriptionInfo
)

data class SubscriptionInfo(
    val uploadBytes: Long? = null,
    val downloadBytes: Long? = null,
    val totalBytes: Long? = null,
    val expireEpochSeconds: Long? = null
) {
    val usedBytes: Long
        get() = ((uploadBytes ?: 0L) + (downloadBytes ?: 0L)).coerceAtLeast(0L)
    val usedFraction: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { (usedBytes.toDouble() / it).toFloat().coerceIn(0f, 1f) }
    val isUnlimited: Boolean
        get() = totalBytes == 0L
    val remainingBytes: Long?
        get() = totalBytes?.let { (it - (uploadBytes ?: 0L) - (downloadBytes ?: 0L)).coerceAtLeast(0L) }
    val remainingFraction: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { ((remainingBytes ?: 0L).toDouble() / it).toFloat().coerceIn(0f, 1f) }

    companion object {
        fun parse(header: String?): SubscriptionInfo {
            if (header.isNullOrBlank()) return SubscriptionInfo()
            val fields = header.split(';').mapNotNull { part ->
                val pair = part.trim().split('=', limit = 2)
                if (pair.size != 2) null else pair[0].trim().lowercase() to pair[1].trim().toLongOrNull()
            }.toMap()
            return SubscriptionInfo(
                uploadBytes = fields["upload"]?.coerceAtLeast(0L),
                downloadBytes = fields["download"]?.coerceAtLeast(0L),
                totalBytes = fields["total"]?.coerceAtLeast(0L),
                expireEpochSeconds = fields["expire"]?.coerceAtLeast(0L)
            )
        }
    }
}

object V2RayImportParser {
    private val supportedSchemes = setOf("vless", "vmess", "trojan", "ss")

    fun parse(text: String): List<V2RayProfile> {
        val source = text.trim().removePrefix("\uFEFF")
        require(source.isNotBlank()) { "No V2Ray configuration was supplied." }
        if (source.startsWith("{")) {
            val json = JSONObject(source)
            require(json.has("outbounds")) { "JSON does not look like an Xray configuration." }
            return listOf(V2RayProfile("xray-json-" + stableId(source), "Xray JSON", "json", "Custom config", null, source))
        }
        val lines = source.lineSequence().map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") }.toList()
        val direct = lines.filter { it.substringBefore("://").lowercase() in supportedSchemes }
        if (direct.isEmpty()) {
            val decoded = runCatching { decodeBase64(source) }.getOrNull()?.trim()
            if (!decoded.isNullOrBlank() && decoded.startsWith("{")) {
                val json = JSONObject(decoded)
                require(json.has("outbounds")) { "Base64 content is not an Xray JSON configuration." }
                return listOf(V2RayProfile("xray-json-" + stableId(decoded), "Xray JSON", "json", "Custom config", null, decoded))
            }
        }
        val candidates = if (direct.isNotEmpty()) direct else decodeSubscription(source)
        require(candidates.isNotEmpty()) { "No supported V2Ray links found. Supported schemes: vless, vmess, trojan, ss." }
        return candidates.distinct().mapIndexed { index, link -> parseLink(link, index) }
    }

    private fun decodeSubscription(source: String): List<String> {
        val compact = source.replace("\\s".toRegex(), "")
        val decoded = runCatching { decodeBase64(compact) }.getOrNull() ?: return emptyList()
        return decoded.lineSequence().map { it.trim() }
            .filter { it.substringBefore("://").lowercase() in supportedSchemes }.toList()
    }

    private fun parseLink(link: String, index: Int): V2RayProfile {
        val scheme = link.substringBefore("://").lowercase()
        require(scheme in supportedSchemes) { "Unsupported V2Ray link: $scheme" }
        if (scheme == "vmess") return parseVmess(link, index)
        val uri = URI(link)
        val fragment = uri.rawFragment?.let(::decode).orEmpty()
        val parsedUri = if (scheme == "ss") parseShadowsocksUri(uri) else uri
        val host = parsedUri.host?.takeIf { it.isNotBlank() }
            ?: error("The $scheme link has no valid server address.")
        val port = parsedUri.port.takeIf { it in 1..65535 }
            ?: error("The $scheme link has no valid server port.")
        val name = fragment.ifBlank { "$scheme-" + (index + 1) }
        return V2RayProfile(stableId(link), name, scheme, host, port, link)
    }

    private fun parseVmess(link: String, index: Int): V2RayProfile {
        val encoded = link.substringAfter("://").substringBefore('#').trim()
        val decoded = runCatching { decodeBase64(encoded) }
            .getOrElse { throw IllegalArgumentException("Invalid VMess base64 payload.") }
        val json = JSONObject(decoded)
        val host = json.optString("add").takeIf { it.isNotBlank() }
            ?: error("VMess link has no server address.")
        val port = json.optString("port").toIntOrNull()?.takeIf { it in 1..65535 }
            ?: error("VMess link has an invalid server port.")
        require(json.optString("id").isNotBlank()) { "VMess link has no UUID." }
        val name = json.optString("ps").ifBlank { "vmess-" + (index + 1) }
        return V2RayProfile(stableId(link), name, "vmess", host, port, link)
    }

    private fun parseShadowsocksUri(uri: URI): URI {
        val authority = uri.rawSchemeSpecificPart.substringBefore('?').substringBefore('#')
        if (authority.contains('@')) return uri
        val decoded = decodeBase64(authority)
        return URI("ss://$decoded")
    }

    private fun decodeBase64(value: String): String {
        val normalized = value.replace("\\s".toRegex(), "")
        val bytes = runCatching { Base64.getDecoder().decode(normalized) }
            .getOrElse { Base64.getUrlDecoder().decode(normalized) }
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun decode(value: String): String = runCatching { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }.getOrDefault(value)
    private fun stableId(value: String): String = value.hashCode().toUInt().toString(16).padStart(8, '0')
}
