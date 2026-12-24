package com.neuroloop.neuroloop.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Chia sẻ tiến độ chuyến đi" (khi Maps đang dẫn đường) không có điểm đến — không được coi là địa điểm. */
class MapsShareParserTest {

    @Test
    fun recognisesTripProgressShares() {
        val texts = listOf(
            "Tôi đang trên đường tới. Bạn có thể xem tiến độ đi đường và thời gian đến của tôi trên Maps: https://maps.app.goo.gl/x",
            "Tôi đang trên đường tới Chợ Bến Thành. Bạn có thể xem tiến độ đi đường của tôi trên Maps: https://maps.app.goo.gl/x",
            "I'm on my way. You can see my trip progress and arrival time on Maps: https://maps.app.goo.gl/x",
            "I'm on my way to Home. Follow my trip on Google Maps: https://maps.app.goo.gl/x",
        )
        for (t in texts) assertTrue(t, MapsShareParser.isTripProgress(t))
    }

    @Test
    fun placeAndRouteSharesAreNotTripProgress() {
        val texts = listOf(
            "Chợ Bến Thành\nLê Lợi, Phường Bến Thành, Quận 1\nhttps://maps.app.goo.gl/abc",
            "Chỉ đường đến Hồ Gươm https://maps.app.goo.gl/abc",
            "Đường tới trường https://maps.app.goo.gl/abc",
            null,
        )
        for (t in texts) assertFalse(t.toString(), MapsShareParser.isTripProgress(t))
    }
}
