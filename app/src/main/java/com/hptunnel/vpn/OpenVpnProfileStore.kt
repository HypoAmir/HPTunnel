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

data class OpenVpnProfile(val id: String, val name: String, val config: String)

/** Separate encrypted vault for .ovpn profiles; never mixes them with WireGuard profiles. */
class OpenVpnProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("hptunnel_openvpn_profiles", Context.MODE_PRIVATE)
    private val alias = "hptunnel.openvpn.aes"
    private val idsKey = "profile_ids"
    private val activeKey = "active_profile_id"

    @Synchronized fun save(id: String, config: String, displayName: String? = null) {
        require(id.matches(Regex("[A-Za-z0-9_-]{1,64}")))
        require(config.contains("client", ignoreCase = true) && Regex("(?im)^\\s*remote\\s+\\S+").containsMatchIn(config))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val encrypted = cipher.doFinal(config.toByteArray(Charsets.UTF_8))
        val packed = ByteBuffer.allocate(4 + cipher.iv.size + encrypted.size).putInt(cipher.iv.size).put(cipher.iv).put(encrypted).array()
        val ids = (prefs.getStringSet(idsKey, emptySet()) ?: emptySet()).toMutableSet().apply { add(id) }
        prefs.edit().putString("profile_$id", Base64.encodeToString(packed, Base64.NO_WRAP))
            .putStringSet(idsKey, ids).putString("name_$id", displayName?.takeIf { it.isNotBlank() } ?: "OpenVPN server").commit()
    }

    @Synchronized fun list(): List<OpenVpnProfile> = (prefs.getStringSet(idsKey, emptySet()) ?: emptySet())
        .mapNotNull { id -> decrypt(id)?.let { OpenVpnProfile(id, prefs.getString("name_$id", "OpenVPN server") ?: "OpenVPN server", it) } }
        .sortedBy { it.name.lowercase() }

    @Synchronized fun setActive(id: String?) {
        val editor = prefs.edit()
        if (id.isNullOrBlank()) editor.remove(activeKey) else editor.putString(activeKey, id)
        editor.apply()
    }

    @Synchronized fun loadActive(): OpenVpnProfile? {
        val id = prefs.getString(activeKey, null) ?: return null
        return list().firstOrNull { it.id == id }
    }

    @Synchronized fun delete(id: String) {
        val ids = (prefs.getStringSet(idsKey, emptySet()) ?: emptySet()).toMutableSet().apply { remove(id) }
        val editor = prefs.edit().remove("profile_$id").remove("name_$id").putStringSet(idsKey, ids)
        if (prefs.getString(activeKey, null) == id) editor.remove(activeKey)
        editor.apply()
    }

    private fun decrypt(id: String): String? = runCatching {
        val bytes = Base64.decode(prefs.getString("profile_$id", null) ?: return null, Base64.NO_WRAP)
        val buffer = ByteBuffer.wrap(bytes)
        val ivSize = buffer.int
        require(ivSize in 12..16 && buffer.remaining() > ivSize)
        val iv = ByteArray(ivSize).also(buffer::get)
        val payload = ByteArray(buffer.remaining()).also(buffer::get)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(payload), Charsets.UTF_8)
    }.getOrNull()

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).build())
        }.generateKey()
    }
}
