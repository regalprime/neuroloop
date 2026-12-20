package com.neuroloop.neuroloop

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import com.neuroloop.neuroloop.alarm.AlarmManagerHelper
import com.neuroloop.neuroloop.navigation.NavigationPlatformViewFactory
import com.neuroloop.neuroloop.navigation.NavigationRepository
import com.neuroloop.neuroloop.pdf.brige.PdfMethodChannel
import io.flutter.embedding.android.FlutterFragmentActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterFragmentActivity() {

    private val channelName =
        "com.neuroloop.neuroloop/alarm"

    private var pdfMethodChannel: PdfMethodChannel? = null

    override fun configureFlutterEngine(
        flutterEngine: FlutterEngine
    ) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            channelName
        ).setMethodCallHandler { call, result ->

            when (call.method) {

                "scheduleAlarm" -> {
                    val id =
                        call.argument<Int>("alarmId")

                    val timestamp =
                        call.argument<Long>("timestamp")

                    val title =
                        call.argument<String>("title")

                    val body =
                        call.argument<String>("body")

                    if (
                        id == null ||
                        timestamp == null ||
                        title == null ||
                        body == null
                    ) {
                        result.error(
                            "INVALID_ARGUMENT",
                            "Invalid alarm arguments",
                            null
                        )
                        return@setMethodCallHandler
                    }

                    val scheduled =
                        AlarmManagerHelper.schedule(
                            context = this,
                            id = id,
                            timestamp = timestamp,
                            title = title,
                            body = body
                        )

                    if (scheduled) {
                        result.success("scheduled")
                    } else {
                        result.success(
                            "permission_required"
                        )
                    }
                }

                "cancelAlarm" -> {
                    val id =
                        call.argument<Int>("alarmId")

                    if (id == null) {
                        result.error(
                            "INVALID_ARGUMENT",
                            "Alarm id is required",
                            null
                        )
                        return@setMethodCallHandler
                    }

                    AlarmManagerHelper.cancel(
                        context = this,
                        id = id
                    )

                    result.success(null)
                }

                "openExactAlarmSettings" -> {
                    if (
                        Build.VERSION.SDK_INT >=
                        Build.VERSION_CODES.S
                    ) {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
                        )

                        startActivity(intent)
                    }

                    result.success(null)
                }

                "requestNotificationPermission" -> {
                    if (
                        Build.VERSION.SDK_INT >=
                        Build.VERSION_CODES.TIRAMISU
                    ) {
                        if (
                            ActivityCompat.checkSelfPermission(
                                this,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            requestPermissions(
                                arrayOf(
                                    Manifest.permission.POST_NOTIFICATIONS
                                ),
                                1001
                            )
                        }
                    }

                    result.success(null)
                }

                else -> {
                    result.notImplemented()
                }
            }
        }

        // -------------------------
        // PDF MethodChannel
        // -------------------------
        pdfMethodChannel = PdfMethodChannel(
            context = applicationContext,
            messenger = flutterEngine.dartExecutor.binaryMessenger,
        )

        // -------------------------
        // Navigation tab (Compose, Mi Band)
        // -------------------------
        NavigationRepository.init(applicationContext)
        flutterEngine
            .platformViewsController
            .registry
            .registerViewFactory(
                NavigationPlatformViewFactory.VIEW_TYPE,
                NavigationPlatformViewFactory(this),
            )
    }

    override fun cleanUpFlutterEngine(
        flutterEngine: FlutterEngine
    ) {
        pdfMethodChannel?.dispose()
        pdfMethodChannel = null

        super.cleanUpFlutterEngine(flutterEngine)
    }
}