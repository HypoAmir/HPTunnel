package com.hptunnel.vpn

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypted local profile vault. Each profile is independently AES-GCM encrypted. */
class SecureConfigStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("hptunnel_secure", Context.MODE_PRIVATE)
    private val alias = "hptunnel.config.aes"
    private val idsKey = "profile_ids"
    private val activeKey = "active_profile_id"
    private val latencyPrefix = "latency_"
    private val protocolPrefix = "protocol_"
    private val namePrefix = "name_"

    @Synchronized fun save(config: String) {
        val id = getActiveProfileId() ?: "default"
        saveProfile(id, config)
        setActiveProfileId(id)
    }

    @Synchronized fun load(): String? {
        val id = getActiveProfileId() ?: return loadProfile("default")
        return loadProfile(id) ?: loadProfile("default")
    }

    @Synchronized fun clear() {
        getActiveProfileId()?.let { deleteProfile(it) }
        prefs.edit().remove("profile_default").remove(activeKey).apply()
    }

    @Synchronized fun saveProfile(id: String, config: String, displayName: String? = null) {
        require(id.matches(Regex("[A-Za-z0-9_-]{1,64}"))) { "Invalid profile id" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(config.toByteArray(Charsets.UTF_8))
        val packed = ByteBuffer.allocate(4 + cipher.iv.size + encrypted.size)
            .putInt(cipher.iv.size).put(cipher.iv).put(encrypted).array()
        val ids = linkedSetOf<String>().apply {
            addAll(prefs.getStringSet(idsKey, emptySet()) ?: emptySet())
            // migrate any legacy keys
            prefs.all.keys.filter { it.startsWith("profile_") }.forEach { add(it.removePrefix("profile_")) }
            add(id)
        }
        val ok = prefs.edit()
            .putString("profile_$id", Base64.encodeToString(packed, Base64.NO_WRAP))
            .putStringSet(idsKey, ids)
            .also { if (!displayName.isNullOrBlank()) it.putString("$namePrefix$id", displayName.trim()) }
            .commit()
        check(ok) { "Failed to persist profile" }
    }

    @Synchronized fun loadProfile(id: String): String? = runCatching {
        val encoded = prefs.getString("profile_$id", null) ?: return null
        val packed = ByteBuffer.wrap(Base64.decode(encoded, Base64.NO_WRAP))
        val ivSize = packed.int
        require(ivSize in 12..16 && packed.remaining() > ivSize)
        val iv = ByteArray(ivSize).also(packed::get)
        val encrypted = ByteArray(packed.remaining()).also(packed::get)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }.getOrNull()

    @Synchronized fun listProfiles(): List<StoredProfile> {
        val ids = linkedSetOf<String>().apply {
            addAll(prefs.getStringSet(idsKey, emptySet()) ?: emptySet())
            prefs.all.keys.filter { it.startsWith("profile_") }.forEach { add(it.removePrefix("profile_")) }
        }
        // Persist merged index for next launch
        if (ids.isNotEmpty()) {
            prefs.edit().putStringSet(idsKey, ids).apply()
        }
        return ids.mapNotNull { id ->
            val raw = loadProfile(id) ?: return@mapNotNull null
            val endpoint = Regex("(?im)^\\s*Endpoint\\s*=\\s*([^\\s#]+)")
                .find(raw)?.groupValues?.get(1) ?: "Unknown endpoint"
            val host = endpoint.substringBeforeLast(':', endpoint)
            val latency = prefs.getLong("$latencyPrefix$id", -1L).takeIf { it >= 0 }
            val savedName = prefs.getString("$namePrefix$id", null)
            val name = savedName?.takeIf { it.isNotBlank() } ?: host
            StoredProfile(id, name, endpoint, raw, latency,
                prefs.getString("$protocolPrefix$id", TunnelProtocol.AUTO.name) ?: TunnelProtocol.AUTO.name)
        }.sortedBy { it.name.lowercase() }
    }

    @Synchronized fun deleteProfile(id: String) {
        val ids = (prefs.getStringSet(idsKey, emptySet()) ?: emptySet()).toMutableSet()
        ids.remove(id)
        val editor = prefs.edit()
            .remove("profile_$id")
            .remove("$latencyPrefix$id")
            .remove("$protocolPrefix$id")
            .remove("$namePrefix$id")
            .putStringSet(idsKey, ids)
        if (getActiveProfileId() == id) editor.remove(activeKey)
        editor.apply()
    }

    @Synchronized fun setProfileProtocol(id: String, protocol: TunnelProtocol) {
        require(id.matches(Regex("[A-Za-z0-9_-]{1,64}"))) { "Invalid profile id" }
        prefs.edit().putString("$protocolPrefix$id", protocol.name).apply()
    }

    @Synchronized fun setActiveProfileId(id: String) {
        prefs.edit().putString(activeKey, id).apply()
    }

    @Synchronized fun getActiveProfileId(): String? = prefs.getString(activeKey, null)

    @Synchronized fun saveLatency(id: String, latencyMs: Long) {
        prefs.edit().putLong("$latencyPrefix$id", latencyMs).apply()
    }

    @Synchronized fun saveLatencies(map: Map<String, Long?>) {
        val editor = prefs.edit()
        map.forEach { (id, ms) -> editor.putLong("$latencyPrefix$id", ms ?: -1L) }
        editor.apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}

data class StoredProfile(
    val id: String,
    val name: String,
    val endpoint: String,
    val config: String,
    val latencyMs: Long? = null,
    val protocolOverride: String = TunnelProtocol.AUTO.name
)
