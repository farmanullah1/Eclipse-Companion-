package com.example.audio

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class HearingAssistService : Service() {

    @Volatile
    private var isForegroundActive = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val hasMicPerm = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (action == ACTION_STOP) {
            _stopRequests.tryEmit(Unit)
            if (awaitingStartForeground && !isForegroundActive && hasMicPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                promoteToForeground(buildNotification())
            }
            awaitingStartForeground = false
            stopRequestedBeforeStart = false
            isForegroundActive = false
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
            return START_NOT_STICKY
        }

        if (!hasMicPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            awaitingStartForeground = false
            stopRequestedBeforeStart = false
            stopSelf()
            return START_NOT_STICKY
        }

        val started = promoteToForeground(buildNotification())
        awaitingStartForeground = false
        if (!started) {
            stopRequestedBeforeStart = false
            stopSelf()
            return START_NOT_STICKY
        }
        isForegroundActive = true

        if (stopRequestedBeforeStart) {
            stopRequestedBeforeStart = false
            isForegroundActive = false
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        createNotificationChannel()

        val mainIntent = Intent(this, MainActivity::class.java).apply {
            setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            mainIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, HearingAssistService::class.java).apply {
            this.action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Hearing Assist Active")
            .setContentText("Microphone audio is actively routed to Ronin Eclipse")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_delete, "Stop Assist", stopPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun promoteToForeground(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun onDestroy() {
        awaitingStartForeground = false
        stopRequestedBeforeStart = false
        isForegroundActive = false
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hearing Assist Active",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows status while microphone audio is routed to earbuds"
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "hearing_assist_channel"
        const val NOTIFICATION_ID = 2001
        const val ACTION_STOP = "com.example.eclipsecompanion.ACTION_STOP_ASSIST"

        @Volatile
        private var awaitingStartForeground = false
        @Volatile
        private var stopRequestedBeforeStart = false

        private val _stopRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
        val stopRequests: SharedFlow<Unit> = _stopRequests.asSharedFlow()

        fun startService(context: Context) {
            val hasMicPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMicPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                return
            }
            val intent = Intent(context, HearingAssistService::class.java)
            try {
                stopRequestedBeforeStart = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    awaitingStartForeground = true
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
                awaitingStartForeground = false
                // Ignore if background execution limits block foreground service start
            }
        }

        fun stopService(context: Context) {
            stopRequestedBeforeStart = true
            if (awaitingStartForeground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Let onStartCommand satisfy the startForeground() contract before self-stopping
                return
            }
            try {
                context.stopService(Intent(context, HearingAssistService::class.java))
            } catch (_: Exception) {
                // Ignore if service was not running or context cannot stop it
            }
        }
    }
}
