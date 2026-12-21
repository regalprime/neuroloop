package com.neuroloop.neuroloop.navigation.direct

import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Mật mã cho phiên với vòng tay Xiaomi (thông số giao thức, tự cài đặt):
 * - KDF: HMAC-SHA256 kiểu HKDF với nhãn "miwear-auth" → khoá giải/mã 16 byte + nonce 4 byte.
 * - Bước xác nhận: AES-128-CCM, thẻ 4 byte (Android không có sẵn CCM nên tự cài trên AES/ECB).
 * - Sau xác thực: AES-128-CTR với IV = chính khoá, khởi tạo lại cho mỗi gói.
 */
object WearCrypto {

    class SessionKeys(
        val dec: ByteArray,
        val enc: ByteArray,
        val decNonce: ByteArray,
        val encNonce: ByteArray,
    )

    private val LABEL = "miwear-auth".toByteArray(Charsets.US_ASCII)

    fun hmacSha256(key: ByteArray, vararg data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        data.forEach { mac.update(it) }
        return mac.doFinal()
    }

    fun deriveKeys(authKey: ByteArray, phoneNonce: ByteArray, deviceNonce: ByteArray): SessionKeys {
        val prk = hmacSha256(phoneNonce + deviceNonce, authKey)
        val okm = ByteArray(64)
        var prev = ByteArray(0)
        var filled = 0
        var counter = 1
        while (filled < okm.size) {
            prev = hmacSha256(prk, prev, LABEL, byteArrayOf(counter.toByte()))
            val n = minOf(prev.size, okm.size - filled)
            System.arraycopy(prev, 0, okm, filled, n)
            filled += n
            counter++
        }
        return SessionKeys(
            dec = okm.copyOfRange(0, 16),
            enc = okm.copyOfRange(16, 32),
            decNonce = okm.copyOfRange(32, 36),
            encNonce = okm.copyOfRange(36, 40),
        )
    }

    /** Chữ ký vòng tay phải gửi kèm nonce của nó — sai nghĩa là auth key sai. */
    fun deviceSign(keys: SessionKeys, phoneNonce: ByteArray, deviceNonce: ByteArray): ByteArray =
        hmacSha256(keys.dec, deviceNonce, phoneNonce)

    fun appSign(keys: SessionKeys, phoneNonce: ByteArray, deviceNonce: ByteArray): ByteArray =
        hmacSha256(keys.enc, phoneNonce, deviceNonce)

    /** Nonce 12 byte cho CCM: nonce 4 byte ‖ 0u32 ‖ bộ đếm u32 (LE, ở bước xác thực = 0). */
    fun authNonce(nonce4: ByteArray, counter: Int = 0): ByteArray {
        val n = ByteArray(12)
        System.arraycopy(nonce4, 0, n, 0, 4)
        for (i in 0 until 4) n[8 + i] = (counter ushr (8 * i)).toByte()
        return n
    }

    /** AES-CTR, IV = khoá (đúng như vòng tay làm), keystream bắt đầu lại mỗi lần gọi. */
    fun ctr(key: ByteArray, data: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/CTR/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(key.copyOf()))
        return c.doFinal(data)
    }

    // ---------- AES-CCM (NIST SP 800-38C) ----------

    fun ccmEncrypt(
        key: ByteArray,
        nonce: ByteArray,
        plaintext: ByteArray,
        aad: ByteArray = ByteArray(0),
        tagLen: Int = 4,
    ): ByteArray {
        val aes = ecb(key)
        val tag = cbcMac(aes, nonce, plaintext, aad, tagLen)
        val out = ByteArray(plaintext.size + tagLen)
        ctrXor(aes, nonce, plaintext, out)
        val s0 = aes.doFinal(counterBlock(nonce, 0))
        for (i in 0 until tagLen) out[plaintext.size + i] = (tag[i].toInt() xor s0[i].toInt()).toByte()
        return out
    }

    /** @return bản rõ, hoặc null nếu thẻ xác thực sai. */
    fun ccmDecrypt(
        key: ByteArray,
        nonce: ByteArray,
        data: ByteArray,
        aad: ByteArray = ByteArray(0),
        tagLen: Int = 4,
    ): ByteArray? {
        if (data.size < tagLen) return null
        val aes = ecb(key)
        val cLen = data.size - tagLen
        val plain = ByteArray(cLen)
        ctrXor(aes, nonce, data.copyOfRange(0, cLen), plain)
        val expected = cbcMac(aes, nonce, plain, aad, tagLen)
        val s0 = aes.doFinal(counterBlock(nonce, 0))
        var diff = 0
        for (i in 0 until tagLen) {
            diff = diff or ((data[cLen + i].toInt() xor s0[i].toInt()) xor expected[i].toInt())
        }
        return if (diff and 0xFF == 0) plain else null
    }

    private fun ecb(key: ByteArray): Cipher =
        Cipher.getInstance("AES/ECB/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES")) }

    private fun counterBlock(nonce: ByteArray, i: Int): ByteArray {
        val q = 15 - nonce.size
        val b = ByteArray(16)
        b[0] = (q - 1).toByte()
        System.arraycopy(nonce, 0, b, 1, nonce.size)
        var v = i
        for (k in 15 downTo 16 - q) {
            b[k] = v.toByte()
            v = v ushr 8
        }
        return b
    }

    private fun ctrXor(aes: Cipher, nonce: ByteArray, input: ByteArray, out: ByteArray) {
        var off = 0
        var i = 1
        while (off < input.size) {
            val s = aes.doFinal(counterBlock(nonce, i++))
            val n = minOf(16, input.size - off)
            for (k in 0 until n) out[off + k] = (input[off + k].toInt() xor s[k].toInt()).toByte()
            off += n
        }
    }

    private fun cbcMac(aes: Cipher, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray, tagLen: Int): ByteArray {
        require(nonce.size in 7..13) { "nonce CCM phải 7..13 byte" }
        require(tagLen in 4..16 && tagLen % 2 == 0) { "độ dài thẻ CCM sai" }
        require(aad.size < 0xFF00) { "AAD quá dài" }
        val q = 15 - nonce.size
        val b0 = ByteArray(16)
        b0[0] = ((if (aad.isNotEmpty()) 0x40 else 0) or (((tagLen - 2) / 2) shl 3) or (q - 1)).toByte()
        System.arraycopy(nonce, 0, b0, 1, nonce.size)
        var len = plaintext.size.toLong()
        for (k in 15 downTo 16 - q) {
            b0[k] = len.toByte()
            len = len ushr 8
        }

        var x = aes.doFinal(b0)
        fun absorb(data: ByteArray) {
            var off = 0
            while (off < data.size) {
                val block = ByteArray(16)
                val n = minOf(16, data.size - off)
                System.arraycopy(data, off, block, 0, n)
                for (k in 0 until 16) block[k] = (block[k].toInt() xor x[k].toInt()).toByte()
                x = aes.doFinal(block)
                off += n
            }
        }
        if (aad.isNotEmpty()) {
            absorb(byteArrayOf((aad.size ushr 8).toByte(), aad.size.toByte()) + aad)
        }
        absorb(plaintext)
        return x.copyOf(tagLen)
    }

    /** "0x" + 32 hex hoặc 32 hex → 16 byte. Sai định dạng → null. */
    fun parseAuthKey(text: String): ByteArray? {
        val s = text.trim().removePrefix("0x").removePrefix("0X")
        if (s.length != 32 || !s.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return ByteArray(16) { i -> s.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }
}
