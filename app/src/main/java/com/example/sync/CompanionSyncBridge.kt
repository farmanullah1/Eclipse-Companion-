package com.example.sync

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.TileService
import com.example.domain.AudioScene
import com.example.domain.ListeningMode
import com.example.quicksettings.EclipseTileService
import com.example.widget.EclipseAppWidgetProvider
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface SurfaceSyncCommand {
    data class SetListeningMode(val mode: ListeningMode) : SurfaceSyncCommand
    data class ApplyScene(val scene: AudioScene) : SurfaceSyncCommand
    data object RequestRefresh : SurfaceSyncCommand
}

data class SurfaceSnapshot(
    val isConnected: Boolean,
    val isVirtualDemo: Boolean,
    val deviceName: String,
    val leftBattery: Int?,
    val rightBattery: Int?,
    val caseBattery: Int?,
    val activeMode: ListeningMode,
    val activeScene: AudioScene?,
    val eqName: String,
    val codecLabel: String,
    val signalLabel: String
)

object CompanionSyncBridge {
    const val PREFS_NAME = "eclipse_widget_prefs"
    const val KEY_ACTIVE_MODE = "active_mode"
    const val KEY_ACTIVE_SCENE = "active_scene"
    const val KEY_CONNECTED = "device_connected"
    const val KEY_VIRTUAL_DEMO = "device_virtual_demo"
    const val KEY_DEVICE_NAME = "device_name"
    const val KEY_LEFT_BATT = "left_battery"
    const val KEY_RIGHT_BATT = "right_battery"
    const val KEY_CASE_BATT = "case_battery"
    const val KEY_EQ_NAME = "active_eq_name"
    const val KEY_CODEC_LABEL = "active_codec_label"
    const val KEY_SIGNAL_LABEL = "active_signal_label"
    const val KEY_PENDING_SURFACE_SYNC = "pending_surface_sync"

    private val _commands = MutableSharedFlow<SurfaceSyncCommand>(extraBufferCapacity = 16)
    val commands: SharedFlow<SurfaceSyncCommand> = _commands.asSharedFlow()

    fun publishAppSnapshot(
        context: Context,
        isConnected: Boolean,
        isVirtualDemo: Boolean,
        deviceName: String?,
        leftBattery: Int?,
        rightBattery: Int?,
        caseBattery: Int?,
        activeModeName: String?,
        activeSceneName: String?,
        eqName: String?,
        codecLabel: String?,
        signalLabel: String?
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putBoolean(KEY_CONNECTED, isConnected)
            putBoolean(KEY_VIRTUAL_DEMO, isVirtualDemo)
            putString(KEY_DEVICE_NAME, deviceName ?: "RONiN ECLIPSE")
            putInt(KEY_LEFT_BATT, leftBattery ?: -1)
            putInt(KEY_RIGHT_BATT, rightBattery ?: -1)
            putInt(KEY_CASE_BATT, caseBattery ?: -1)
            if (activeModeName != null) {
                putString(KEY_ACTIVE_MODE, activeModeName)
            }
            if (activeSceneName != null) {
                putString(KEY_ACTIVE_SCENE, activeSceneName)
            } else {
                remove(KEY_ACTIVE_SCENE)
            }
            if (!eqName.isNullOrBlank()) {
                putString(KEY_EQ_NAME, eqName)
            }
            if (!codecLabel.isNullOrBlank()) {
                putString(KEY_CODEC_LABEL, codecLabel)
            }
            if (!signalLabel.isNullOrBlank()) {
                putString(KEY_SIGNAL_LABEL, signalLabel)
            }
            putBoolean(KEY_PENDING_SURFACE_SYNC, false)
        }.apply()

        refreshAllSurfaces(context)
    }

    fun readSnapshot(context: Context): SurfaceSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val modeName = prefs.getString(KEY_ACTIVE_MODE, ListeningMode.ANC.name) ?: ListeningMode.ANC.name
        val mode = try { ListeningMode.valueOf(modeName) } catch (_: Exception) { ListeningMode.ANC }
        val sceneName = prefs.getString(KEY_ACTIVE_SCENE, null)
        val scene = sceneName?.let { try { AudioScene.valueOf(it) } catch (_: Exception) { null } }
        return SurfaceSnapshot(
            isConnected = prefs.getBoolean(KEY_CONNECTED, false),
            isVirtualDemo = prefs.getBoolean(KEY_VIRTUAL_DEMO, false),
            deviceName = prefs.getString(KEY_DEVICE_NAME, "RONiN ECLIPSE") ?: "RONiN ECLIPSE",
            leftBattery = prefs.getInt(KEY_LEFT_BATT, -1).takeIf { it in 0..100 },
            rightBattery = prefs.getInt(KEY_RIGHT_BATT, -1).takeIf { it in 0..100 },
            caseBattery = prefs.getInt(KEY_CASE_BATT, -1).takeIf { it in 0..100 },
            activeMode = mode,
            activeScene = scene,
            eqName = prefs.getString(KEY_EQ_NAME, "Signature") ?: "Signature",
            codecLabel = prefs.getString(KEY_CODEC_LABEL, "Standby") ?: "Standby",
            signalLabel = prefs.getString(KEY_SIGNAL_LABEL, "Standby") ?: "Standby"
        )
    }

    fun dispatchModeFromSurface(context: Context, mode: ListeningMode) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_ACTIVE_MODE, mode.name)
            .putBoolean(KEY_PENDING_SURFACE_SYNC, true)
            .apply()
        refreshAllSurfaces(context)
        _commands.tryEmit(SurfaceSyncCommand.SetListeningMode(mode))
    }

    fun cycleSceneFromSurface(context: Context): AudioScene {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentName = prefs.getString(KEY_ACTIVE_SCENE, null)
        val scenes = AudioScene.entries
        val currentIdx = scenes.indexOfFirst { it.name == currentName }
        val nextScene = scenes[(currentIdx + 1) % scenes.size]

        prefs.edit()
            .putString(KEY_ACTIVE_SCENE, nextScene.name)
            .putString(KEY_ACTIVE_MODE, nextScene.listeningMode.name)
            .putBoolean(KEY_PENDING_SURFACE_SYNC, true)
            .apply()
        refreshAllSurfaces(context)
        _commands.tryEmit(SurfaceSyncCommand.ApplyScene(nextScene))
        return nextScene
    }

    fun requestTelemetryRefreshFromSurface(context: Context) {
        _commands.tryEmit(SurfaceSyncCommand.RequestRefresh)
        refreshAllSurfaces(context)
    }

    fun hasPendingSurfaceSync(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PENDING_SURFACE_SYNC, false)
    }

    fun clearPendingSurfaceSync(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PENDING_SURFACE_SYNC, false).apply()
    }

    fun refreshAllSurfaces(context: Context) {
        try {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            if (appWidgetManager != null) {
                val thisWidget = ComponentName(context, EclipseAppWidgetProvider::class.java)
                val allIds = appWidgetManager.getAppWidgetIds(thisWidget)
                for (id in allIds) {
                    EclipseAppWidgetProvider.updateAppWidget(context, appWidgetManager, id)
                }
            }
        } catch (_: Exception) {
        }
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
}
