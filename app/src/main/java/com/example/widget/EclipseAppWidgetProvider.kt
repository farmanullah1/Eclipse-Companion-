package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.ListeningMode
import com.example.domain.NavigationDeepLinkContract
import com.example.sync.CompanionSyncBridge
import java.util.Locale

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
        when (intent.action) {
            ACTION_SET_MODE -> {
                val modeStr = intent.getStringExtra(EXTRA_MODE) ?: ListeningMode.ANC.name
                val mode = try {
                    ListeningMode.valueOf(modeStr)
                } catch (_: Exception) {
                    ListeningMode.ANC
                }
                CompanionSyncBridge.dispatchModeFromSurface(context, mode)
            }
            ACTION_CYCLE_SCENE -> {
                CompanionSyncBridge.cycleSceneFromSurface(context)
            }
        }
    }

    companion object {
        const val ACTION_SET_MODE = "com.example.ACTION_WIDGET_SET_ANC"
        const val ACTION_CYCLE_SCENE = "com.example.ACTION_WIDGET_CYCLE_SCENE"
        const val EXTRA_MODE = "extra_listening_mode"
        const val PREFS_NAME = CompanionSyncBridge.PREFS_NAME
        const val KEY_ACTIVE_MODE = CompanionSyncBridge.KEY_ACTIVE_MODE

        fun syncFromApp(
            context: Context,
            isConnected: Boolean,
            deviceName: String?,
            leftBattery: Int?,
            rightBattery: Int?,
            caseBattery: Int?,
            activeModeName: String?,
            isVirtualDemo: Boolean = false,
            activeSceneName: String? = null,
            eqName: String? = null,
            codecLabel: String? = null,
            signalLabel: String? = null
        ) {
            CompanionSyncBridge.publishAppSnapshot(
                context = context,
                isConnected = isConnected,
                isVirtualDemo = isVirtualDemo,
                deviceName = deviceName,
                leftBattery = leftBattery,
                rightBattery = rightBattery,
                caseBattery = caseBattery,
                activeModeName = activeModeName,
                activeSceneName = activeSceneName,
                eqName = eqName,
                codecLabel = codecLabel,
                signalLabel = signalLabel
            )
        }

        fun refreshAllWidgets(context: Context) {
            CompanionSyncBridge.refreshAllSurfaces(context)
        }

        fun requestTileSync(context: Context) {
            CompanionSyncBridge.refreshAllSurfaces(context)
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.eclipse_app_widget)

            val launchIntent = Intent(context, MainActivity::class.java)
            val pendingLaunch = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingLaunch)

            val snapshot = CompanionSyncBridge.readSnapshot(context)
            val statusText = when {
                snapshot.isConnected && snapshot.isVirtualDemo -> "DEMO"
                snapshot.isConnected -> "CONNECTED"
                else -> "STANDBY"
            }
            val statusColor = if (snapshot.isConnected) {
                ContextCompat.getColor(context, R.color.widget_connected)
            } else {
                ContextCompat.getColor(context, R.color.widget_text_secondary)
            }

            views.setTextViewText(R.id.widget_title, snapshot.deviceName.uppercase(Locale.US))
            views.setTextViewText(R.id.widget_status, statusText)
            views.setTextColor(R.id.widget_status, statusColor)
            views.setTextViewText(
                R.id.widget_battery_left,
                snapshot.leftBattery?.let { "$it%" } ?: "--"
            )
            views.setTextViewText(
                R.id.widget_battery_right,
                snapshot.rightBattery?.let { "$it%" } ?: "--"
            )
            views.setTextViewText(
                R.id.widget_battery_case,
                snapshot.caseBattery?.let { "$it%" } ?: "--"
            )

            val infoLine = buildString {
                append("EQ: ${snapshot.eqName}")
                if (snapshot.codecLabel.isNotBlank() && snapshot.codecLabel != "Standby") {
                    append(" • ${snapshot.codecLabel}")
                }
            }
            views.setTextViewText(R.id.widget_eq_codec, infoLine)
            views.setOnClickPendingIntent(
                R.id.widget_eq_codec,
                createDeepLinkPendingIntent(
                    context = context,
                    destination = NavigationDeepLinkContract.DEST_SOUND_SETTINGS,
                    requestCode = 10
                )
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_fit,
                createDeepLinkPendingIntent(
                    context = context,
                    destination = NavigationDeepLinkContract.DEST_FIT_TEST,
                    requestCode = 11
                )
            )

            val sceneLabel = snapshot.activeScene?.displayName?.uppercase(Locale.US)?.let { "SCENE: $it ↻" } ?: "SCENE ↻"
            views.setTextViewText(R.id.widget_btn_scene, sceneLabel)
            val sceneIntent = Intent(context, EclipseAppWidgetProvider::class.java).apply {
                action = ACTION_CYCLE_SCENE
            }
            val scenePending = PendingIntent.getBroadcast(
                context,
                4,
                sceneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_scene, scenePending)

            setupModeButton(context, views, R.id.widget_btn_anc, ListeningMode.ANC.name, 1)
            setupModeButton(context, views, R.id.widget_btn_off, ListeningMode.NORMAL.name, 2)
            setupModeButton(context, views, R.id.widget_btn_trans, ListeningMode.TRANSPARENCY.name, 3)

            val activeText = ContextCompat.getColor(context, R.color.widget_on_active)
            val inactiveText = ContextCompat.getColor(context, R.color.widget_text_primary)

            applyModeStyle(
                views = views,
                viewId = R.id.widget_btn_anc,
                isActive = snapshot.activeMode == ListeningMode.ANC,
                activeTextColor = activeText,
                inactiveTextColor = inactiveText
            )
            applyModeStyle(
                views = views,
                viewId = R.id.widget_btn_off,
                isActive = snapshot.activeMode == ListeningMode.NORMAL,
                activeTextColor = activeText,
                inactiveTextColor = inactiveText
            )
            applyModeStyle(
                views = views,
                viewId = R.id.widget_btn_trans,
                isActive = snapshot.activeMode == ListeningMode.TRANSPARENCY,
                activeTextColor = activeText,
                inactiveTextColor = inactiveText
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun applyModeStyle(
            views: RemoteViews,
            viewId: Int,
            isActive: Boolean,
            activeTextColor: Int,
            inactiveTextColor: Int
        ) {
            views.setInt(
                viewId,
                "setBackgroundResource",
                if (isActive) R.drawable.widget_btn_active_bg else R.drawable.widget_btn_inactive_bg
            )
            views.setTextColor(viewId, if (isActive) activeTextColor else inactiveTextColor)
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

        private fun createDeepLinkPendingIntent(
            context: Context,
            destination: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = "com.example.action.WIDGET_DEEP_LINK_$destination"
                putExtra(NavigationDeepLinkContract.EXTRA_LAUNCH_DESTINATION, destination)
                putExtra(NavigationDeepLinkContract.EXTRA_LAUNCH_SOURCE, "widget")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
