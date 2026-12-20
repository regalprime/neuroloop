package com.neuroloop.neuroloop.navigation

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

object GoogleMapsLauncher {

    const val MAPS_PACKAGE = "com.google.android.apps.maps"

    enum class Result { NAVIGATING, ROUTE_PREVIEW, FAILED }

    /**
     * - Có điểm đến → `google.navigation:` (Maps vào thẳng chế độ dẫn đường).
     * - Chỉ có link lộ trình → mở link trong Maps, người dùng bấm "Bắt đầu".
     */
    fun startNavigation(context: Context, route: SharedRoute, mode: TravelMode): Result {
        val query = route.navigationQuery
        if (!query.isNullOrBlank()) {
            val uri = Uri.parse("google.navigation:q=${Uri.encode(query)}&mode=${mode.code}")
            if (launch(context, Intent(Intent.ACTION_VIEW, uri).setPackage(MAPS_PACKAGE))) {
                return Result.NAVIGATING
            }
        }
        val url = route.url
        if (!url.isNullOrBlank()) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            if (launch(context, Intent(intent).setPackage(MAPS_PACKAGE)) || launch(context, intent)) {
                return Result.ROUTE_PREVIEW
            }
        }
        return Result.FAILED
    }

    fun openMaps(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(MAPS_PACKAGE) ?: return false
        return launch(context, intent)
    }

    private fun launch(context: Context, intent: Intent): Boolean {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
