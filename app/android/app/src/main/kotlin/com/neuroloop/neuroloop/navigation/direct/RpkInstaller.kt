package com.neuroloop.neuroloop.navigation.direct

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class RpkInfo(val packageName: String, val versionCode: Long, val versionName: String?)

/** Đọc `manifest.json` trong file .rpk (file zip của Vela quick app). */
object RpkManifest {
    fun read(rpk: ByteArray): RpkInfo? = try {
        ZipInputStream(ByteArrayInputStream(rpk)).use { zip ->
            var entry = zip.nextEntry
            var info: RpkInfo? = null
            while (entry != null && info == null) {
                if (entry.name.trimStart('/') == "manifest.json") {
                    val o = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                    val pkg = o.optString("package")
                    if (pkg.isNotEmpty()) {
                        info = RpkInfo(pkg, o.optLong("versionCode", 1L), o.optString("versionName").ifEmpty { null })
                    }
                }
                entry = zip.nextEntry
            }
            info
        }
    } catch (_: Exception) {
        null
    }
}

sealed class InstallOutcome {
    /** [already] = vòng tay báo đã có đúng bản này. */
    data class Success(val already: Boolean = false) : InstallOutcome()
    /** [bandBusy] = vòng tay đang bị app khác (Mi Fitness) giữ kết nối. */
    data class Failed(val reason: String, val bandBusy: Boolean = false) : InstallOutcome()
}

/**
 * Cài quick app lên vòng tay:
 * 20/1 chuẩn bị cài → 22/0 chuẩn bị truyền khối (loại 64) → các khúc trên kênh 2 → chờ 20/2 kết quả.
 */
class RpkInstaller(private val session: WearSession, private val resultTimeoutMs: Long = 60_000) {

    suspend fun install(rpk: ByteArray, onProgress: (Int) -> Unit = {}): InstallOutcome {
        val info = RpkManifest.read(rpk) ?: return InstallOutcome.Failed("File .rpk không hợp lệ")
        return try {
            val prep = session.request(
                WearPackets.prepareInstall(info.packageName, info.versionCode, rpk.size),
                WearPackets.TYPE_APP, setOf(WearPackets.APP_PREPARE_INSTALL), 15_000,
            )
            val (status, hint) = WearPackets.installResponse(prep)
                ?: return InstallOutcome.Failed("Vòng tay trả lời lạ khi chuẩn bị cài")
            if (status == STATUS_DUPLICATED) return InstallOutcome.Success(already = true)
            if (status != STATUS_READY) return InstallOutcome.Failed(statusText(status))

            val md5 = MessageDigest.getInstance("MD5").digest(rpk)
            val mp = WearPackets.massPrepareResponse(
                session.request(
                    WearPackets.massPrepare(md5, rpk.size), WearPackets.TYPE_MASS, setOf(WearPackets.MASS_PREPARE), 15_000,
                ),
            ) ?: return InstallOutcome.Failed("Vòng tay trả lời lạ khi chuẩn bị truyền")
            if (mp.status == STATUS_DUPLICATED) return InstallOutcome.Success(already = true)
            if (mp.status != STATUS_READY) return InstallOutcome.Failed(statusText(mp.status))

            val slice = mp.sliceLength?.takeIf { it > 64 } ?: hint?.takeIf { it > 64 } ?: 4096
            val result = session.expect(WearPackets.TYPE_APP, setOf(WearPackets.APP_INSTALL_RESULT))
            val slices = Mass.slices(Mass.container(rpk), slice)
            onProgress(0)
            slices.forEachIndexed { i, s ->
                session.sendMass(s)
                onProgress((i + 1) * 100 / slices.size)
            }
            val code = WearPackets.installResult(session.awaitPacket(result, resultTimeoutMs))
            if (code == 0) InstallOutcome.Success() else InstallOutcome.Failed(resultText(code))
        } catch (e: WearException) {
            InstallOutcome.Failed(e.message ?: "Lỗi kết nối")
        }
    }

    companion object {
        const val STATUS_READY = 0
        const val STATUS_DUPLICATED = 2

        fun statusText(status: Int) = when (status) {
            1 -> "Vòng tay đang bận, thử lại sau"
            3 -> "Vòng tay hết bộ nhớ — xoá bớt app/mặt đồng hồ"
            4 -> "Pin vòng tay yếu"
            5 -> "Vòng tay đang có bản mới hơn"
            6 -> "Vòng tay không hỗ trợ cài app này"
            7 -> "Vòng tay đã đủ số app tối đa"
            else -> "Vòng tay từ chối cài (mã $status)"
        }

        fun resultText(code: Int?) = when (code) {
            1 -> "Cài thất bại trên vòng tay"
            2 -> "Vòng tay từ chối chữ ký của file .rpk"
            null -> "Vòng tay trả kết quả lạ"
            else -> "Cài thất bại (mã $code)"
        }
    }
}

/**
 * Logic nói chuyện với app bản đồ trên vòng tay qua một [WearSession] đã xác thực.
 * Không dùng API Android để chạy được trong unit test.
 */
class DirectBandClient(private val session: WearSession, private val packageName: String) {

    @Volatile
    var app: AppItem? = null
        private set

    /** Tin JSON từ app trên vòng tay (interconnect `send`). */
    var onMessage: ((String) -> Unit)? = null

    /** App trên vòng tay vừa mở kênh interconnect (20/6). */
    var onAppOpened: (() -> Unit)? = null

    init {
        session.onPacket = ::handle
    }

    suspend fun refreshApp(): AppItem? {
        val list = session.request(WearPackets.installedList(), WearPackets.TYPE_APP, setOf(WearPackets.APP_LIST))
        app = WearPackets.appItems(list).firstOrNull { it.packageName == packageName }
        return app
    }

    suspend fun install(rpk: ByteArray, onProgress: (Int) -> Unit = {}): InstallOutcome {
        val outcome = RpkInstaller(session).install(rpk, onProgress)
        if (outcome is InstallOutcome.Success) {
            try {
                refreshApp()
            } catch (_: WearException) {
            }
        }
        return outcome
    }

    suspend fun launch(): Boolean {
        val a = app ?: return false
        return try {
            session.sendPb(WearPackets.launch(a.basicInfo, a.packageName))
            true
        } catch (_: WearException) {
            false
        }
    }

    suspend fun send(text: String): Boolean {
        val a = app ?: return false
        return try {
            session.sendPb(WearPackets.message(a.basicInfo, text.toByteArray(Charsets.UTF_8)))
            true
        } catch (_: WearException) {
            false
        }
    }

    suspend fun sendStatus(connected: Boolean) {
        val a = app ?: return
        try {
            session.sendPb(
                WearPackets.appStatus(
                    a.basicInfo, if (connected) WearPackets.STATUS_CONNECTED else WearPackets.STATUS_DISCONNECTED,
                ),
            )
        } catch (_: WearException) {
        }
    }

    private fun handle(p: WearPacket) {
        if (p.type != WearPackets.TYPE_APP) return
        when (p.id) {
            WearPackets.APP_REQUEST_STATUS -> {
                val info = WearPackets.basicInfo(p) ?: return
                if (info.packageName != packageName) return
                if (app == null || !app!!.fingerprint.contentEquals(info.fingerprint)) {
                    app = AppItem(info.packageName, info.fingerprint, app?.versionCode ?: 0L)
                }
                session.launch {
                    try {
                        session.sendPb(WearPackets.appStatus(info, WearPackets.STATUS_CONNECTED))
                    } catch (_: WearException) {
                    }
                    onAppOpened?.invoke()
                }
            }
            WearPackets.APP_MSG_FROM_WATCH -> {
                val (info, content) = WearPackets.messageContent(p) ?: return
                if (info.packageName == packageName) onMessage?.invoke(content.toString(Charsets.UTF_8))
            }
        }
    }
}
