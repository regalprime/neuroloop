package com.neuroloop.neuroloop.navigation.direct

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Vòng tay đã thiết lập kết nối thẳng: địa chỉ Bluetooth, tên, và auth key.
 * Key được mã hoá AES-GCM bằng khoá nằm trong Android Keystore (không rời máy, không ghi log).
 */
object DirectBandConfig {

    data class Band(val mac: String, val name: String?, val keyTail: String, val lastTransport: String?)

    private const val PREFS = "neuroloop_band_direct"
    private const val ALIAS = "neuroloop_band_auth_key"
    private const val K_MAC = "mac"
    private const val K_NAME = "name"
    private const val K_KEY = "key"
    private const val K_IV = "iv"
    private const val K_TAIL = "tail"
    private const val K_TRANSPORT = "transport"
    private const val K_USE_DIRECT = "use_direct"
    private const val K_MIFIT_BLOCKED = "mifit_blocked"

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context): Band? {
        val p = prefs(context)
        val mac = p.getString(K_MAC, null) ?: return null
        if (!p.contains(K_KEY)) return null
        return Band(mac, p.getString(K_NAME, null), p.getString(K_TAIL, "") ?: "", p.getString(K_TRANSPORT, null))
    }

    fun isConfigured(context: Context) = load(context) != null

    /** @return false nếu key sai định dạng hoặc Keystore lỗi. */
    fun save(context: Context, mac: String, name: String?, keyHex: String): Boolean {
        val key = WearCrypto.parseAuthKey(keyHex) ?: return false
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val enc = cipher.doFinal(key)
            prefs(context).edit()
                .putString(K_MAC, mac.uppercase())
                .putString(K_NAME, name)
                .putString(K_KEY, Base64.encodeToString(enc, Base64.NO_WRAP))
                .putString(K_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .putString(K_TAIL, keyHex.trim().takeLast(4).uppercase())
                .remove(K_TRANSPORT)
                .apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun key(context: Context): ByteArray? {
        val p = prefs(context)
        val enc = p.getString(K_KEY, null) ?: return null
        val iv = p.getString(K_IV, null) ?: return null
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            cipher.doFinal(Base64.decode(enc, Base64.NO_WRAP))
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Dùng kết nối thẳng cả khi dẫn đường (Mi Fitness phải tắt). Mặc định tắt: dẫn đường đi qua Mi Fitness,
     * kết nối thẳng chỉ dùng một lần để cài app lên vòng tay.
     */
    fun useDirectLink(context: Context): Boolean = prefs(context).getBoolean(K_USE_DIRECT, false)

    /** Người dùng tắt công tắc → thử lại qua Mi Fitness (xoá luôn cờ "Mi Fitness không cho"). */
    fun setUseDirectLink(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(K_USE_DIRECT, value).apply {
            if (!value) putBoolean(K_MIFIT_BLOCKED, false)
        }.apply()
    }

    /** Mi Fitness từng trả danh sách vòng tay rỗng / từ chối → dùng nối thẳng. */
    fun miFitnessBlocked(context: Context): Boolean = prefs(context).getBoolean(K_MIFIT_BLOCKED, false)

    fun setMiFitnessBlocked(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(K_MIFIT_BLOCKED, value).apply()
    }

    /** Kênh thực dùng: nối thẳng nếu có key và (người dùng bật, hoặc Mi Fitness không cho). */
    fun effectiveDirect(context: Context): Boolean =
        com.neuroloop.neuroloop.navigation.map.LinkRoute.useDirect(
            hasKey = isConfigured(context),
            userDirect = useDirectLink(context),
            miFitnessBlocked = miFitnessBlocked(context),
        )

    fun rememberTransport(context: Context, kind: String) {
        prefs(context).edit().putString(K_TRANSPORT, kind).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
        try {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS)
        } catch (_: Exception) {
        }
    }

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }
}
