package com.neuroloop.neuroloop.navigation.map

import android.content.Context

/**
 * Dùng khi chưa có `android/app/libs/xms-wearable-lib_1.4_release.aar`.
 * App vẫn chạy: tab Navi hiện ảnh xem trước và báo thiếu SDK.
 */
object BandLinkFactory {
    fun create(context: Context): BandLink = object : BandLink {
        override val sdkAvailable = false
        override fun connect(onState: (BandLinkState, String?) -> Unit) = onState(BandLinkState.SDK_MISSING, null)
        override fun setOnMessage(handler: (String) -> Unit) = Unit
        override suspend fun send(text: String) = false
        override fun launchWearApp() = Unit
        override fun close() = Unit
    }
}
