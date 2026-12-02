package com.example

import android.app.Application
import com.example.data.LocalFileErrorLogRepository

class EclipseApplication : Application() {

    lateinit var errorLogRepository: LocalFileErrorLogRepository
        private set

    @Volatile
    var runtimeContextSnapshotProvider: () -> Pair<Map<String, String>, Boolean?> = {
        emptyMap<String, String>() to null
    }

    override fun onCreate() {
        super.onCreate()
        errorLogRepository = LocalFileErrorLogRepository(this)
        installUncaughtCrashHandler()
    }

    private fun installUncaughtCrashHandler() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        // Avoid double-wrapping if already installed
        if (previousHandler is EclipseCrashExceptionHandler) return
        Thread.setDefaultUncaughtExceptionHandler(
            EclipseCrashExceptionHandler(previousHandler)
        )
    }

    private inner class EclipseCrashExceptionHandler(
        private val delegate: Thread.UncaughtExceptionHandler?
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            try {
                val (contextAttrs, btEnabled) = runCatching {
                    runtimeContextSnapshotProvider()
                }.getOrElse { emptyMap<String, String>() to null }

                errorLogRepository.captureUncaughtCrash(
                    threadName = thread.name,
                    throwable = throwable,
                    contextAttributes = contextAttrs,
                    isBluetoothEnabled = btEnabled
                )
            } catch (_: Throwable) {
                // Never mask the underlying crash if logging itself fails
            } finally {
                delegate?.uncaughtException(thread, throwable)
            }
        }
    }
}
