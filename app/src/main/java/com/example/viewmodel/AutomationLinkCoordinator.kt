package com.example.viewmodel

import com.example.bluetooth.BluetoothRepository
import com.example.data.SettingsRepository
import com.example.domain.AutomationRuleEvaluator
import com.example.domain.ConnectionPhase
import com.example.domain.EqProfile
import com.example.domain.LinkStabilityEvaluator
import com.example.domain.LinkStabilityState
import com.example.domain.ProfileAutomationRule
import com.example.domain.SignalQualityCalculator
import com.example.domain.SignalQualityState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

private data class LinkMetrics(
    val rssi: Int?,
    val dropoutCount: Int,
    val recoveryCount: Int,
    val isRecovering: Boolean
)

/**
 * Coordinates Link Stability Guard state, RSSI signal quality derivation,
 * unexpected dropout auto-recovery, and scheduled/context automation rules.
 */
class AutomationLinkCoordinator(
    private val scope: CoroutineScope,
    private val settingsRepository: SettingsRepository,
    private val bluetoothRepository: BluetoothRepository,
    isVirtualDemoActive: StateFlow<Boolean>
) {
    private val _automationRules = MutableStateFlow(ProfileAutomationRule.DEFAULTS)
    val automationRules: StateFlow<List<ProfileAutomationRule>> = _automationRules.asStateFlow()

    private val _activeAutomationRule = MutableStateFlow<ProfileAutomationRule?>(null)
    val activeAutomationRule: StateFlow<ProfileAutomationRule?> = _activeAutomationRule.asStateFlow()

    private val _linkStabilityGuardEnabled = MutableStateFlow(true)
    val linkStabilityGuardEnabled: StateFlow<Boolean> = _linkStabilityGuardEnabled.asStateFlow()

    private val _isLinkRecovering = MutableStateFlow(false)
    private val _linkRecoveryCount = MutableStateFlow(0)
    private var recoveryJob: Job? = null

    var manualRuleOverrideUntilMs: Long = 0L
    var lastAppliedAutomationRuleId: String? = null

    val signalQualityState: StateFlow<SignalQualityState> = combine(
        bluetoothRepository.signalRssiDbm,
        bluetoothRepository.connectionState,
        isVirtualDemoActive
    ) { rssi, conn, isVirtual ->
        SignalQualityCalculator.evaluate(
            rssiDbm = rssi,
            isConnected = conn.phase == ConnectionPhase.READY,
            isVirtualDemo = isVirtual
        )
    }.stateIn(
        scope,
        SharingStarted.WhileSubscribed(5000),
        SignalQualityCalculator.evaluate(null, isConnected = false, isVirtualDemo = false)
    )

    val linkStabilityState: StateFlow<LinkStabilityState> = combine(
        combine(
            _linkStabilityGuardEnabled,
            bluetoothRepository.connectionState,
            isVirtualDemoActive
        ) { guard, conn, virtual -> Triple(guard, conn.phase == ConnectionPhase.READY, virtual) },
        combine(
            bluetoothRepository.signalRssiDbm,
            bluetoothRepository.linkDropoutsCount,
            _linkRecoveryCount,
            _isLinkRecovering
        ) { rssi, drops, recoveries, recovering ->
            LinkMetrics(
                rssi = rssi,
                dropoutCount = drops,
                recoveryCount = recoveries,
                isRecovering = recovering
            )
        }
    ) { (guard, connected, virtual), metrics ->
        LinkStabilityEvaluator.evaluate(
            guardEnabled = guard,
            isConnected = connected,
            isVirtualDemo = virtual,
            rssiDbm = metrics.rssi,
            dropoutCount = metrics.dropoutCount,
            recoveryCount = metrics.recoveryCount,
            isRecovering = metrics.isRecovering
        )
    }.stateIn(
        scope,
        SharingStarted.WhileSubscribed(5000),
        LinkStabilityEvaluator.evaluate(
            guardEnabled = true,
            isConnected = false,
            isVirtualDemo = false,
            rssiDbm = null,
            dropoutCount = 0,
            recoveryCount = 0,
            isRecovering = false
        )
    )

    fun updateStoredRules(rules: List<ProfileAutomationRule>) {
        _automationRules.value = rules
    }

    fun updateLinkGuardEnabled(enabled: Boolean) {
        _linkStabilityGuardEnabled.value = enabled
    }

    fun clearActiveRule() {
        _activeAutomationRule.value = null
        lastAppliedAutomationRuleId = null
    }

    suspend fun evaluateAndApplyRule(
        inCall: Boolean,
        mediaActive: Boolean,
        availableEqProfiles: List<EqProfile>,
        forceApply: Boolean = false,
        onApplyRule: suspend (ProfileAutomationRule, EqProfile?) -> Unit
    ) {
        if (bluetoothRepository.connectionState.value.phase != ConnectionPhase.READY) {
            _activeAutomationRule.value = null
            return
        }
        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val matched = AutomationRuleEvaluator.evaluateActiveRule(
            rules = _automationRules.value,
            currentHour = currentHour,
            isVoiceCallActive = inCall,
            isMediaPlaybackActive = mediaActive
        )
        _activeAutomationRule.value = matched
        if (matched == null) {
            lastAppliedAutomationRuleId = null
            return
        }
        val now = System.currentTimeMillis()
        if (!forceApply && now < manualRuleOverrideUntilMs) return
        if (!forceApply && matched.id == lastAppliedAutomationRuleId) return

        lastAppliedAutomationRuleId = matched.id
        val matchedEq = availableEqProfiles.firstOrNull { it.id == matched.targetEqId }
            ?: EqProfile.OFFICIAL_MOOD_PRESETS.firstOrNull { it.id == matched.targetEqId }
        onApplyRule(matched, matchedEq)
    }

    suspend fun triggerLinkRefresh(onDone: (Boolean) -> Unit) {
        _isLinkRecovering.value = true
        bluetoothRepository.refreshLinkTelemetry()
        val isReady = bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY
        if (isReady) {
            bluetoothRepository.refreshBattery()
            _linkRecoveryCount.value = _linkRecoveryCount.value + 1
        }
        onDone(isReady)
        delay(650L)
        _isLinkRecovering.value = false
    }

    fun triggerUnexpectedDropoutRecovery(
        targetDeviceId: String,
        onBeforeReconnect: () -> Unit
    ) {
        if (recoveryJob?.isActive == true) return
        recoveryJob = scope.launch {
            _isLinkRecovering.value = true
            try {
                _linkRecoveryCount.value = _linkRecoveryCount.value + 1
                onBeforeReconnect()
                delay(800L)
                bluetoothRepository.connect(targetDeviceId)
            } finally {
                _isLinkRecovering.value = false
            }
        }
    }
}
