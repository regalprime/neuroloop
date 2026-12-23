package com.neuroloop.neuroloop.navigation.map

import android.util.Base64
import org.json.JSONObject

/**
 * Giao thức JSON giữa điện thoại và quick app trên vòng tay (xem band-app/src/pages/index/index.ux).
 *
 * Điện thoại → vòng tay:
 *   {"t":"f","id":7,"n":4,"i":0,"b":"<base64>"}   khúc thứ i/n của ảnh PNG khung số id
 *   {"t":"buzz","m":"short"|"long"}               rung
 *   {"t":"msg","s":"Đang tìm tuyến…"}             chữ trạng thái khi chưa có ảnh
 *   {"t":"end"}                                   kết thúc dẫn đường
 *   {"t":"cfg","keep":true}                       cài đặt màn hình vòng tay (giữ sáng)
 * Vòng tay → điện thoại:
 *   {"t":"hi"}                  app trên vòng tay vừa mở → gửi lại khung đầy đủ
 *   {"t":"ack","id":7,"ok":true} đã hiển thị khung
 *   {"t":"bye"}                 người dùng thoát app trên vòng tay → ngừng gửi khung, không tự mở lại
 *   {"t":"stop"}                người dùng bấm "Dừng dẫn đường" trên vòng tay → dừng phiên
 */
object BandProtocol {

    /** Mỗi tin ≤ ~2.5 KB, dưới giới hạn ~4 KB của Mi Fitness. */
    private const val CHUNK_CHARS = 2400

    fun frameChunks(id: Int, png: ByteArray): List<String> {
        val b64 = Base64.encodeToString(png, Base64.NO_WRAP)
        val parts = b64.chunked(CHUNK_CHARS)
        return parts.mapIndexed { i, part ->
            JSONObject()
                .put("t", "f")
                .put("id", id)
                .put("n", parts.size)
                .put("i", i)
                .put("b", part)
                .toString()
        }
    }

    fun buzz(long: Boolean): String = JSONObject().put("t", "buzz").put("m", if (long) "long" else "short").toString()

    fun message(text: String): String = JSONObject().put("t", "msg").put("s", text).toString()

    fun end(): String = JSONObject().put("t", "end").toString()

    fun config(keepScreenOn: Boolean): String = JSONObject().put("t", "cfg").put("keep", keepScreenOn).toString()

    /** Chữ hiện trên vòng tay khi app vòng tay đã mở nhưng điện thoại chưa dẫn đường. */
    const val IDLE_TEXT = "Chưa dẫn đường.\nGoogle Maps → Chia sẻ → \"Dẫn đường Mi Band\""

    /**
     * Trả lời của điện thoại khi KHÔNG có phiên dẫn đường (chỉ mở tab Navi):
     * vòng tay chào "hi" → báo cho người dùng biết cần làm gì, thay vì để vòng tay chờ mãi.
     */
    fun idleReply(text: String): String? =
        if (parse(text) == Incoming.Hello) message(IDLE_TEXT) else null

    sealed class Incoming {
        object Hello : Incoming()
        object Bye : Incoming()
        object Stop : Incoming()
        data class Ack(val id: Int, val ok: Boolean) : Incoming()
        object Unknown : Incoming()
    }

    fun parse(text: String): Incoming = try {
        val o = JSONObject(text)
        when (o.optString("t")) {
            "hi" -> Incoming.Hello
            "bye" -> Incoming.Bye
            "stop" -> Incoming.Stop
            "ack" -> Incoming.Ack(o.optInt("id", -1), o.optBoolean("ok", true))
            else -> Incoming.Unknown
        }
    } catch (_: Exception) {
        Incoming.Unknown
    }
}
