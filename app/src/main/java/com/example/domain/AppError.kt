package com.example.domain

enum class ErrorSeverity {
    INFO,
    WARNING,
    ERROR
}

enum class RecoveryActionType {
    NONE,
    RETRY_SCAN,
    RETRY_CONNECT,
    RETRY_LAST_COMMAND,
    RETRY_AUDIO,
    REQUEST_BLE_PERMISSION,
    REQUEST_MIC_PERMISSION,
    OPEN_SCAN,
    USE_VIRTUAL_DEMO
}

data class AppError(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val severity: ErrorSeverity = ErrorSeverity.ERROR,
    val recoveryLabel: String? = null,
    val recoveryAction: RecoveryActionType = RecoveryActionType.NONE,
    val scope: ErrorScope = ErrorScope.GLOBAL
)

enum class ErrorScope {
    GLOBAL,
    SCAN,
    HOME,
    AUDIO_TOOLS,
    HEARING_ASSIST,
    CALL_VOICE,
    EQUALIZER,
    SETTINGS
}
