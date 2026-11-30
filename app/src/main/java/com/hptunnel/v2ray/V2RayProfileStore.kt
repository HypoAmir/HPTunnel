package com.hptunnel.vpn.v2ray

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-GCM encrypted storage for V2Ray profiles and subscription metadata. */
class V2RayProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("hptunnel_v2ray_secure", Context.MODE_PRIVATE)
    private val alias = "hptunnel.v2ray.aes"
    private val profilesKey = "profiles"
    private val subscriptionNameKey = "subscription_name"
    private val subscriptionUrlKey = "subscription_url"
    private val subscriptionInfoKey = "subscription_info"

    @Synchronized
    fun saveProfiles(profiles: List<V2RayProfile>) {
        val array = JSONArray()
        profiles.forEach { profile ->
            array.put(JSONObject().apply {
                put("id", profile.id)
                put("name", profile.name)
                put("protocol", profile.protocol)
                put("server", profile.server)
                put("port", profile.port ?: JSONObject.NULL)
                put("raw", profile.raw)
                put("sourceUrl", profile.sourceUrl ?: JSONObject.NULL)
            })
        }
        prefs.edit().putString(profilesKey, encrypt(array.toString())).commit()
    }

    @Synchronized
    fun loadProfiles(): List<V2RayProfile> = runCatching {
        val raw = prefs.getString(profilesKey, null) ?: return emptyList()
        val array = JSONArray(decrypt(raw))
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            V2RayProfile(
                id = item.optString("id"),
                name = item.optString("name"),
                protocol = item.optString("protocol"),
                server = item.optString("server"),
                port = if (item.isNull("port")) null else item.optInt("port").takeIf { it in 1..65535 },
                raw = item.optString("raw"),
                sourceUrl = if (item.isNull("sourceUrl")) null else item.optString("sourceUrl").takeIf { it.isNotBlank() }
            ).takeIf { it.id.isNotBlank() && it.raw.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    @Synchronized
    fun saveSubscription(name: String, url: String, info: SubscriptionInfo) {
        val json = JSONObject().apply {
            put("upload", info.uploadBytes ?: JSONObject.NULL)
            put("download", info.downloadBytes ?: JSONObject.NULL)
            put("total", info.totalBytes ?: JSONObject.NULL)
            put("expire", info.expireEpochSeconds ?: JSONObject.NULL)
        }
        prefs.edit()
            .putString(subscriptionNameKey, name)
            .putString(subscriptionUrlKey, if (url.isBlank()) "" else encrypt(url))
            .putString(subscriptionInfoKey, encrypt(json.toString()))
            .apply()
    }

    fun subscriptionName(): String = prefs.getString(subscriptionNameKey, "").orEmpty()
    fun subscriptionUrl(): String = runCatching {
        prefs.getString(subscriptionUrlKey, "").orEmpty().takeIf { it.isNotBlank() }?.let(::decrypt).orEmpty()
    }.getOrDefault("")

    fun subscriptionInfo(): SubscriptionInfo = runCatching {
        val value = prefs.getString(subscriptionInfoKey, null) ?: return SubscriptionInfo()
        val json = JSONObject(decrypt(value))
        SubscriptionInfo(
            uploadBytes = json.optLongOrNull("upload"),
            downloadBytes = json.optLongOrNull("download"),
            totalBytes = json.optLongOrNull("total"),
            expireEpochSeconds = json.optLongOrNull("expire")
        )
    }.getOrDefault(SubscriptionInfo())

    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (isNull(key) || !has(key)) null else optLong(key).takeIf { it >= 0L }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val packed = ByteBuffer.allocate(4 + cipher.iv.size + encrypted.size)
            .putInt(cipher.iv.size).put(cipher.iv).put(encrypted).array()
        return Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val packed = ByteBuffer.wrap(Base64.decode(value, Base64.NO_WRAP))
        val ivSize = packed.int
        require(ivSize in 12..16 && packed.remaining() > ivSize)
        val iv = ByteArray(ivSize).also(packed::get)
        val encrypted = ByteArray(packed.remaining()).also(packed::get)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
