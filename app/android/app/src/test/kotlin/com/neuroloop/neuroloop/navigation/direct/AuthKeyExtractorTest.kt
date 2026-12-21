package com.neuroloop.neuroloop.navigation.direct

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AuthKeyExtractorTest {

    private val k1 = "00112233445566778899aabbccddeeff"
    private val k2 = "FFEEDDCCBBAA99887766554433221100"
    private val k3 = "0123456789abcdef0123456789abcdef"

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            entries.forEach { (name, data) ->
                z.putNextEntry(ZipEntry(name))
                z.write(data)
                z.closeEntry()
            }
        }
        return bos.toByteArray()
    }

    private fun gz(data: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(data) }
        return bos.toByteArray()
    }

    private fun extract(bytes: ByteArray, name: String = "log.zip") =
        AuthKeyExtractor.extract(ByteArrayInputStream(bytes), name)

    @Test
    fun jsonStyleMainLog() {
        val log = """
            2026-12-01 10:00:01 I/Device: bind ok {"did":"123","model":"Xiaomi Smart Band 9 A1B2","mac":"C6:12:34:56:78:9A","encryptKey": "$k1","authKey": null}
        """.trimIndent()
        val c = extract(zip("XiaomiFit.main.log" to log.toByteArray())).single()
        assertEquals(k1, c.key)
        assertEquals("C6:12:34:56:78:9A", c.mac)
        assertTrue(c.model!!.startsWith("Xiaomi Smart Band 9"))
    }

    @Test
    fun transferLogTokenStyleInNestedZipAndGzip() {
        val transfer = "WearApiCall_8010_8010|isSupportLargeMtu=true, deviceInfo DeviceInfo(name=Xiaomi Smart Band 9 C3D4, " +
            "token=$k2, did=998877, mac=D1:22:33:44:55:66)"
        val inner = zip("Transfer.device.log.gz" to gz(transfer.toByteArray()))
        val c = extract(zip("logs/wearablelog_2026.zip" to inner, "readme.txt" to "nothing".toByteArray())).single()
        assertEquals(k2.lowercase(), c.key)
        assertEquals("D1:22:33:44:55:66", c.mac)
    }

    @Test
    fun plainTextLogAndPrefixedKey() {
        val log = "authKey=0x$k3, macAddress=C6:AA:BB:CC:DD:EE"
        val c = extract(log.toByteArray(), "XiaomiFit.device.log").single()
        assertEquals(k3, c.key)
        assertEquals("C6:AA:BB:CC:DD:EE", c.mac)
    }

    @Test
    fun newestKeyWithMacComesFirstAndDuplicatesMerge() {
        val log = buildString {
            appendLine("""old bind "encryptKey":"$k1" mac=C6:00:00:00:00:01""")
            appendLine("""noise token=$k3 something""")
            appendLine("""new bind "encryptKey":"$k2" mac=C6:00:00:00:00:02""")
            appendLine("""again "encryptKey":"$k1" """)
        }
        val list = extract(zip("XiaomiFit.main.log" to log.toByteArray()))
        assertEquals(listOf(k1, k2.lowercase(), k3), list.map { it.key })
        assertEquals("C6:00:00:00:00:01", list[0].mac) // gộp: lần xuất hiện cũ có MAC
        assertNull(list[2].mac)
    }

    /** ContentResolver có thể trả từng ít byte một — vẫn phải nhận ra file zip. */
    @Test
    fun zipFromStreamThatReturnsOneByteAtATime() {
        val data = zip("XiaomiFit.main.log" to """"encryptKey":"$k1" mac=C6:00:00:00:00:09""".toByteArray())
        val slow = object : java.io.InputStream() {
            private val src = ByteArrayInputStream(data)
            override fun read() = src.read()
            override fun read(b: ByteArray, off: Int, len: Int) = if (len == 0) 0 else src.read(b, off, 1)
        }
        assertEquals(k1, AuthKeyExtractor.extract(slow, "slow.zip").single().key)
    }

    @Test
    fun ignoresZeroKeysAndNonKeyHex() {
        val log = """
            "encryptKey":"00000000000000000000000000000000"
            sessionId=$k1
            sha=${k1}ab
        """.trimIndent()
        assertTrue(extract(log.toByteArray(), "a.log").isEmpty())
    }
}
