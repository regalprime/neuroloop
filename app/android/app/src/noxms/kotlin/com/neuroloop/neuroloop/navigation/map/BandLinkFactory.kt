package com.neuroloop.neuroloop.navigation.map

import android.content.Context
import com.neuroloop.neuroloop.navigation.mifit.MiFitnessBandLink
import com.neuroloop.neuroloop.navigation.mifit.XmsBinderApi

/**
 * Khi không có `android/app/libs/xms-wearable-lib_1.4_release.aar`: tự gọi dịch vụ XMS của Mi Fitness
 * bằng Binder (cùng kênh với SDK chính thức) — vẫn gửi bản đồ được, Mi Fitness vẫn chạy bình thường.
 */
object BandLinkFactory {
    fun create(context: Context): BandLink {
        val app = context.applicationContext
        return MiFitnessBandLink(openApi = { onLost -> XmsBinderApi.open(app, onLost) })
    }
}
