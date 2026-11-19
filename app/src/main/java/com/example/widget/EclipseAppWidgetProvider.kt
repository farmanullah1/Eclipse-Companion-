package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.quicksettings.EclipseTileService

class EclipseAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_SET_MODE) {
            val modeStr = intent.getStringExtra(EXTRA_MODE) ?: "ANC"
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_ACTIVE_MODE, modeStr).apply()

            refreshAllWidgets(context)
            requestTileSync(context)
        }
    }

    companion object {
        const val ACTION_SET_MODE = "com.example.ACTION_WIDGET_SET_ANC"
        const val EXTRA_MODE = "extra_listening_mode"
        const val PREFS_NAME = "eclipse_widget_prefs"
        const val KEY_ACTIVE_MODE = "active_mode"
        private const val KEY_CONNECTED = "device_connected"
        private const val KEY_DEVICE_NAME = "device_name"
        private const val KEY_LEFT_BATT = "left_battery"
        private const val KEY_RIGHT_BATT = "right_battery"
        private const val KEY_CASE_BATT = "case_battery"

        fun syncFromApp(
            context: Context,
            isConnected: Boolean,
            deviceName: String?,
            leftBattery: Int?,
            rightBattery: Int?,
            caseBattery: Int?,
            activeModeName: String?
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().apply {
                putBoolean(KEY_CONNECTED, isConnected)
                putString(KEY_DEVICE_NAME, deviceName ?: "RONiN ECLIPSE")
                putInt(KEY_LEFT_BATT, leftBattery ?: -1)
                putInt(KEY_RIGHT_BATT, rightBattery ?: -1)
                putInt(KEY_CASE_BATT, caseBattery ?: -1)
                if (activeModeName != null) {
                    putString(KEY_ACTIVE_MODE, activeModeName)
                }
            }.apply()

            refreshAllWidgets(context)
            requestTileSync(context)
        }

        fun refreshAllWidgets(context: Context) {
            try {
                val appWidgetManager = AppWidgetManager.getInstance(context) ?: return
                val thisWidget = ComponentName(context, EclipseAppWidgetProvider::class.java)
                val allIds = appWidgetManager.getAppWidgetIds(thisWidget)
                for (id in allIds) {
                    updateAppWidget(context, appWidgetManager, id)
                }
            } catch (_: Exception) {
            }
        }

        fun requestTileSync(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    TileService.requestListeningState(
                        context,
                        ComponentName(context, EclipseTileService::class.java)
                    )
                } catch (_: Exception) {
                }
            }
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.eclipse_app_widget)

            // Open app on main card click
            val launchIntent = Intent(context, MainActivity::class.java)
            val pendingLaunch = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingLaunch)

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val activeMode = prefs.getString(KEY_ACTIVE_MODE, "ANC") ?: "ANC"
            val isConnected = prefs.getBoolean(KEY_CONNECTED, false)
            val deviceName = prefs.getString(KEY_DEVICE_NAME, "RONiN ECLIPSE") ?: "RONiN ECLIPSE"
            val leftBatt = prefs.getInt(KEY_LEFT_BATT, -1)
            val rightBatt = prefs.getInt(KEY_RIGHT_BATT, -1)
            val caseBatt = prefs.getInt(KEY_CASE_BATT, -1)

            views.setTextViewText(R.id.widget_title, deviceName.uppercase())
            views.setTextViewText(R.id.widget_status, if (isConnected) "CONNECTED" else "DISCONNECTED")
            views.setTextColor(
                R.id.widget_status,
                if (isConnected) 0xFF82C9A5.toInt() else 0xFF9EA0A6.toInt()
            )
            views.setTextViewText(R.id.widget_battery_left, if (leftBatt in 0..100) "$leftBatt%" else "--")
            views.setTextViewText(R.id.widget_battery_right, if (rightBatt in 0..100) "$rightBatt%" else "--")
            views.setTextViewText(R.id.widget_battery_case, if (caseBatt in 0..100) "$caseBatt%" else "--")

            // Set button pending intents
            setupModeButton(context, views, R.id.widget_btn_anc, "ANC", 1)
            setupModeButton(context, views, R.id.widget_btn_off, "NORMAL", 2)
            setupModeButton(context, views, R.id.widget_btn_trans, "TRANSPARENCY", 3)

            // Highlight active button color
            views.setInt(
                R.id.widget_btn_anc,
                "setBackgroundColor",
                if (activeMode == "ANC") 0xFF5D5FEF.toInt() else 0xFF2E313A.toInt()
            )
            views.setInt(
                R.id.widget_btn_off,
                "setBackgroundColor",
                if (activeMode == "NORMAL") 0xFF5D5FEF.toInt() else 0xFF2E313A.toInt()
            )
            views.setInt(
                R.id.widget_btn_trans,
                "setBackgroundColor",
                if (activeMode == "TRANSPARENCY") 0xFF5D5FEF.toInt() else 0xFF2E313A.toInt()
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun setupModeButton(
            context: Context,
            views: RemoteViews,
            viewId: Int,
            mode: String,
            requestCode: Int
        ) {
            val intent = Intent(context, EclipseAppWidgetProvider::class.java).apply {
                action = ACTION_SET_MODE
                putExtra(EXTRA_MODE, mode)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(viewId, pendingIntent)
        }
    }
}
