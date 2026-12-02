# Eclipse Companion — Agent Architecture & Engineering Guide

## 1. Project Overview

- **App Name**: Eclipse Companion (`rootProject.name = "Eclipse Companion"`, `applicationId = "com.aistudio.eclipsecompanion.ecrlwt"`, `namespace = "com.example"`).
- **One-line Description**: 100% offline-first native Android companion app for **Ronin Eclipse (R-7065)** wireless earbuds featuring BLE GATT device control, a 10-band equalizer, touch gesture mapping, hearing assist, acoustic maintenance tools, and ear-health telemetry.
- **Long Description**: Eclipse Companion is a Jetpack Compose Android application engineered specifically for Ronin Eclipse (R-7065) earbuds and compatible JieLi RCSP / vendor-framed TWS audio hardware. It deliberately omits `android.permission.INTERNET` from `AndroidManifest.xml`, stores all user preferences, custom EQ curves, per-earbud profiles, automation rules, and daily listening dose ledgers locally via Jetpack DataStore, and avoids fabricated telemetry (representing missing battery/RSSI readings explicitly via `ReportedValue.Unavailable` or `null`). It includes a built-in **Virtual Ronin Eclipse (Emulator Test Mode)** sandbox so every UI flow can be exercised without physical earbuds.
- **Problem It Solves / Target Users**:
  - Gives Ronin Eclipse (R-7065) owners an ad-free, zero-login, privacy-preserving hardware companion when vendor apps require accounts, telemetry, or network access.
  - Supports everyday listeners (ANC switching, 10-band EQ presets, smart scenes, Home Screen widget, Quick Settings tile), audiophiles/tinkerers (custom JSON presets, A/B bypass, raw GATT packet tester, A2DP codec inspector), and accessibility/care users (real-time phone-mic Hearing Assist with peak limiter, WHO 85 dBA daily dose tracking, ear-tip fit test, dust/moisture maintenance tones).
- **Current Stage**: **Feature-complete MVP / late pre-production beta** — core BLE GATT ANC/EQ flows, Virtual Demo mode, offline DSP tools, DataStore persistence, widget/tile sync, and pure-JVM test suites are built; however, physical R-7065 hardware verification is still incomplete (`⚠️ UNCLEAR — verify` for hardware touch-map/gaming-mode/rename packet support; see Section 4 & Section 9), and several audio effects (Spatial Audio, Bass Boost, Virtualizer) are currently UI/state-only rather than bound to system audio sessions.
- **Repo Layout at a Glance**:

```text
/
├── app/                     # Primary Android application module (Kotlin, Compose, tests, resources)
│   ├── build.gradle.kts     # App-level Gradle config, dependencies, signingConfigs, Secrets setup
│   └── src/
│       ├── main/            # App source code, AndroidManifest.xml, and res/ (fonts, drawables, XML)
│       └── test/            # Local JVM unit tests and Robolectric test suite
├── assets/                  # Root-level SVG source illustrations (eclipse-earbuds-illustration.svg, favicon.svg)
├── docs/                    # Architecture, BLE protocol evidence, security, privacy, and test documentation
├── gradle/                  # Gradle wrapper and Version Catalog (gradle/libs.versions.toml)
├── Prompts/                 # Historical design/spec prompts and reference screenshots used during development
├── public/                  # Static web/asset mirror directory (public/assets)
├── scripts/                 # Shell verification scripts (offline checks, no-network manifest check, source audit)
├── build.gradle.kts         # Top-level Gradle plugin declarations (AGP, Kotlin Compose, KSP, Secrets, Google Services)
├── settings.gradle.kts      # Plugin management, repositories, and rootProject.name
├── gradle.properties        # JVM heap (-Xmx4g), parallel build, configuration cache, nonTransitiveRClass
├── metadata.json            # AI Studio platform metadata (app name and description)
├── .env.example             # Empty secrets template (offline app; no remote API keys used)
└── README.md                # High-level project overview and quick test/build commands
```

---

## 2. Tech Stack

| Category | Technology | Version / Details (from Manifests & Configs) |
| :--- | :--- | :--- |
| **Language** | Kotlin | `2.2.10` (`gradle/libs.versions.toml`), Java 11 bytecode target |
| **UI Framework** | Jetpack Compose + Material 3 | Compose BOM `2024.09.00`, `material3`, `material-icons-core`, `material-icons-extended` |
| **Android SDK** | Compile / Target / Min SDK | `compileSdk = 36` (minor 1), `targetSdk = 36`, `minSdk = 24` |
| **Build System** | Android Gradle Plugin + Gradle | AGP `9.1.1`, Gradle `9.3.1` (`gradle/wrapper/gradle-wrapper.properties`), KSP `2.3.5` |
| **Navigation** | Navigation Compose | `androidx.navigation:navigation-compose:2.8.9` (`MainActivity.kt` `NavHost` + `AppScreen` enum) |
| **State & Concurrency** | ViewModel + Coroutines / Flow | `lifecycle-viewmodel-compose:2.8.7`, `lifecycle-runtime-compose:2.8.7`, `kotlinx-coroutines-android:1.10.2` |
| **Local Persistence** | Jetpack DataStore + SharedPreferences | `androidx.datastore:datastore-preferences:1.1.7` + `SharedPreferences` (`eclipse_widget_prefs`) for widget/tile sync |
| **Styling & Typography** | Material 3 `ColorScheme` + Bundled `.ttf` Fonts | Custom palettes in `ui/theme/Theme.kt`, local fonts (`space_grotesk.ttf`, `plus_jakarta_sans.ttf`, `jetbrains_mono.ttf`) |
| **Hardware / System APIs** | Android BLE GATT, A2DP Proxy, AudioTrack/AudioRecord, ContentObserver | `BluetoothGatt`, `BluetoothLeScanner`, `AudioTrack`, `AudioRecord`, `AudioDeviceCallback`, `AppWidgetProvider`, `TileService` |
| **Testing** | JUnit 4 + Robolectric + Coroutines Test | `junit:4.13.2`, `robolectric:4.16.1`, `kotlinx-coroutines-test:1.10.2`, `androidx.compose.ui:ui-test-junit4` |
| **Declared-but-Unused Plugins/Deps** | Secrets Plugin, Google Services, Room/Firebase/Retrofit/Moshi (commented out) | `secrets` (`2.0.1`) and `google-services` (`4.5.0` with `MissingGoogleServicesStrategy.WARN`) plugins are declared for template compatibility with no active remote services; Room, Moshi, Firebase, Retrofit, Coil, CameraX, and Play Services Location are commented out in `app/build.gradle.kts` |
| **Backend / Cloud** | None (100% Offline) | No `INTERNET` permission; verified by `scripts/check_no_network.sh` |

---

## 3. Architecture

### High-Level Module & Data Flow

```text
+-------------------------------------------------------------------------+
|                           System Surfaces                               |
|  EclipseAppWidgetProvider (widget/)   EclipseTileService (quicksettings)|
+------------------------------------+------------------------------------+
                                     | SharedPreferences + SharedFlow
                                     v
                        CompanionSyncBridge (sync/)
                                     |
                                     v
+-------------------------------------------------------------------------+
|                        UI Layer (Jetpack Compose)                       |
|  MainActivity (NavHost + Predictive Back + Toast Banner + Adaptive Rail)|
|  20 Screen Composables (ui/screens/) + Shared Chrome (ui/components/)   |
+------------------------------------+------------------------------------+
                                     | StateFlow / Actions
                                     v
+-------------------------------------------------------------------------+
|                      Presentation / Coordinators                        |
|  MainViewModel (viewmodel/MainViewModel.kt)                             |
|   ├── DeviceProfileCoordinator      (per-MAC saved profile memory)      |
|   ├── AudioTelemetryCoordinator     (volume observer + WHO daily dose)  |
|   ├── AutomationLinkCoordinator     (RSSI quality + schedule/call rules)|
|   ├── EqStudioCoordinator           (10-band EQ + A/B + v1/v2 backup)   |
|   └── ErrorLogCoordinator           (breadcrumbs, non-fatal & crash log)|
+------+-----------------------------+----------------------------+-------+
       |                             |                            |
       v                             v                            v
+--------------+            +-----------------+          +----------------+
| Data Layer   |            | Audio Engines   |          | Bluetooth Layer|
| SettingsRepo |            | SoundToolsEngine|          | BluetoothRepo  |
| LocalSettings|            | HearingAssistEn.|          | AndroidBtRepo  |
| Repository   |            | HearingAssistSvc|          | GattOpQueue    |
| (DataStore)  |            | CallMicTestEng. |          | VerifiedEclipse|
| ErrorLogRepo |            | SystemVolObserv.|          | Protocol       |
| (Atomic JSON)|            | AudioRouteMon.  |          +----------------+
| Breadcrumbs  |            | AudioProcessor  |
+--------------+            +-----------------+
```

### Architectural Patterns & Layer Responsibilities

- **MVVM + Coordinator Decomposition**: `MainActivity` owns a single activity-scoped `MainViewModel` (`AndroidViewModel`), which coordinates 5 focused helper classes (`DeviceProfileCoordinator`, `AudioTelemetryCoordinator`, `AutomationLinkCoordinator`, `EqStudioCoordinator`, `ErrorLogCoordinator`) rather than injecting a DI framework like Hilt.
- **UI Layer (`app/src/main/java/com/example/ui/`)**: Pure Jetpack Compose screens and reusable components (`EclipseChrome.kt`, `StudioNavigationComponents.kt`, `BatteryIndicators.kt`, `ListeningModeSelector.kt`, `EqSparkline.kt`, `EclipseArtwork.kt`). Screens follow a `FooScreen(viewModel)` + `FooScreenContent(...)` split where helpful for testability.
- **Business Logic / Domain (`app/src/main/java/com/example/domain/`)**: Pure Kotlin calculators and models with zero Android UI dependencies—`DailyDoseAccumulator`, `VolumeHealthCalculator`, `BatteryHealthCalculator`, `BatteryRuntimeEstimator`, `SleepFadeCalculator`, `SignalQualityCalculator`, `LinkStabilityEvaluator`, `AutomationRuleEvaluator`, `FrequencySweepCalculator`, `FullBackupCodec`, `NavigationDeepLinkContract`, `EqProfile`, `TouchMapping`, and `ErrorLogModels` (`ErrorLogSanitizer`, `ErrorLogClassifier`, `ErrorLogCodec`).
- **Audio & DSP Layer (`app/src/main/java/com/example/audio/`)**: Native Android `AudioTrack` synthesis (`SoundToolsEngine`), real-time `AudioRecord` -> `AudioProcessor` -> `AudioTrack` loop (`HearingAssistEngine` + foreground `HearingAssistService`), live mic RMS/clipping meter (`CallMicTestEngine`), `AudioDeviceCallback` routing (`AudioRouteMonitor`), and `ContentObserver` volume monitoring (`SystemVolumeObserver`).
- **Bluetooth & Protocol Layer (`app/src/main/java/com/example/bluetooth/`)**: `AndroidBluetoothRepository` wraps `BluetoothLeScanner`, `BluetoothGatt`, `BluetoothA2dp` reflection codec inspection, `GattOperationQueue` (mutex-serialized `CompletableDeferred` operations with 4000 ms timeout), and `VerifiedEclipseProtocol` packet builders/parsers.
- **Data Layer (`app/src/main/java/com/example/data/`)**: `SettingsRepository` (`LocalSettingsRepository` backed by Preferences DataStore `eclipse_companion_prefs`), `LocalFileErrorLogRepository` (atomic internal-storage JSON ring buffer capped at 200 sanitized entries), and `BreadcrumbTracker` (in-memory 15-step reproduction trail).
- **Entry Points**:
  - Application root: `app/src/main/java/com/example/EclipseApplication.kt` (initializes `LocalFileErrorLogRepository` and process-wide `Thread.UncaughtExceptionHandler` for synchronous crash capture).
  - App UI root: `app/src/main/java/com/example/MainActivity.kt` (`ACTION_MAIN` + `QS_TILE_PREFERENCES` + widget deep links).
  - Foreground mic service: `app/src/main/java/com/example/audio/HearingAssistService.kt`.
  - Home widget receiver: `app/src/main/java/com/example/widget/EclipseAppWidgetProvider.kt`.
  - Quick Settings tile: `app/src/main/java/com/example/quicksettings/EclipseTileService.kt`.

---

## 4. Features (Current)

| # | Feature | One-Line Summary | Status |
| :--- | :--- | :--- | :--- |
| 1 | BLE Discovery, Pairing & Virtual Demo | Scan nearby BLE/bonded earbuds, connect via serialized GATT queue, or launch Virtual Emulator Mode | ✅ Working |
| 2 | Listening Mode Control & ANC Tuning | Switch ANC / Off / Transparency with pending state, plus 25–100% strength and Wind-Noise Reduction | ✅ Working |
| 3 | Independent 10-Band EQ Studio & Calibration | Adjust 10 bands (-12 to +12 dB), use Mood/Artist/Custom presets, A/B bypass, Hearing Wizard, JSON I/O | ✅ Working |
| 4 | Per-Earbud Saved Profile Memory | Remember and auto-restore EQ, ANC mode/strength, wind filter, and colorway finish per MAC address | ✅ Working |
| 5 | Smart Audio Scenes & Automation Rules | 1-tap scenes (`Focus`, `Commute`, `Workout`, `Gaming`, `Sleep`), pinned contexts, time/call automation rules | ✅ Working |
| 6 | Hearing Assist Engine & Foreground Service | Real-time phone mic -> DSP (`AudioProcessor` high-pass + clarity + soft-knee limiter) -> earbuds | ✅ Working |
| 7 | Soundscapes & Sleep Fade-Out | Offline synthesized Rain, Ocean, Zen Bell, and White Noise with 1–60m timer and 30s fade-out | ✅ Working |
| 8 | Acoustic Maintenance (Clean Dust / Drain Moisture) | 350–650 Hz sweep (dust) and 145 Hz pulses (moisture) with mutual audio exclusion and safety tips | ✅ Working |
| 9 | Ear-Tip Fit Test & Channel / Sweep / Latency | 5s acoustic seal test, L/R/Stereo/Phase chimes, L/R balance trim, 20 Hz–16 kHz sweep, tap latency | ✅ Working |
| 10 | Find My Earbuds Radar | Plays safety-capped chirp (`L`/`R`/`BOTH`) alongside live BLE RSSI proximity signal telemetry | ✅ Working |
| 11 | Call Voice Studio & Live Mic Test | Voice clarity EQ curves + live `AudioRecord` pickup dB meter, clipping indicator, optional -6 dB monitor | ✅ Working |
| 12 | Hearing Health, Volume Banner & Daily Dose | Live system volume `ContentObserver`, WHO 85 dBA 3 dB-exchange daily dose ledger, loud-volume cap banner | ✅ Working |
| 13 | Battery Health, Runtime & Smart Charge Guard | Per-bud/case telemetry (`ReportedValue`), runtime estimate, cycle wear insight, 80% unplug alert | ✅ Working |
| 14 | Touch Gesture Customization | Customize L/R 1x/2x/3x/Hold taps, load quick bundles, simulate tap responses | ⚠️ Partial |
| 15 | Spatial Soundstage, Bass Boost & Virtualizer | Room size/width/warmth controls, presets (`Studio Booth`, `Live Club`, `Concert Hall`), Bass/Virtualizer | ⚠️ Partial |
| 16 | Gaming Mode & Earbud Rename | Low-latency toggle and custom display alias editing | ⚠️ Partial |
| 17 | Hardware Diagnostics & GATT Tester | Live BLE/A2DP link telemetry, discovered GATT tree, raw hex packet sender, clipboard report export | ✅ Working |
| 18 | Home Screen Widget & Quick Settings Tile | Glanceable battery/mode/scene controls, ANC tile cycling, and direct deep links to Audio & Fit Test | ✅ Working |
| 19 | Theming, Backup (v2) & Offline Manual | 3 palettes, AMOLED black, Material You, dark schedule, high contrast, font scale, v2 JSON backup, help | ✅ Working |
| 20 | Offline Error Log & Crash Capture | Auto-captures crashes & non-fatal errors with cause classification, repro steps, PII redaction, and export/share | ✅ Working |

### Detailed Feature Breakdowns

#### 1. BLE Discovery, Pairing & Virtual Demo
- **Summary**: Discovers BLE and system-bonded Bluetooth devices, connects via GATT, or activates a full-featured Virtual Ronin Eclipse sandbox.
- **User Behavior**: Users grant `BLUETOOTH_SCAN`/`BLUETOOTH_CONNECT` (API 31+) or `ACCESS_FINE_LOCATION` (API <= 30), scan for nearby devices sorted by compatibility (`VERIFIED_ECLIPSE`, `POSSIBLE_MATCH`, `UNKNOWN`), connect, inspect A2DP codec/RSSI telemetry, or tap "Try Virtual Emulator Mode" on Home/Devices.
- **Files**: `app/src/main/java/com/example/bluetooth/AndroidBluetoothRepository.kt`, `GattOperationQueue.kt`, `ScanResult.kt`, `ui/screens/DevicesScanScreen.kt`, `viewmodel/MainViewModel.kt`.
- **Dependencies**: Android `BluetoothManager`, `BluetoothLeScanner`, `BluetoothGatt`, `BluetoothA2dp` (reflection for `getCodecStatus`).
- **Edge Cases & Limitations**: Duplicate taps while `CONNECTING`/`DISCOVERING_SERVICES` are disabled on Home. Virtual device (`VIRTUAL_RONIN_ECLIPSE`) simulates 85%/80%/90% battery and AAC 48kHz/24-bit. A2DP codec reflection may silently fall back to `"Standard A2DP"` on OEMs restricting hidden APIs.
- **Status**: ✅ Working

#### 2. Listening Mode Control & ANC Tuning
- **Summary**: Controls ANC, Off, and Transparency modes plus cancellation strength (25–100%) and Wind-Noise Reduction.
- **User Behavior**: Tapping a pill in `ListeningModeSelector` sends a framed BLE packet (`0xFE 0xDC 0xBA` JieLi RCSP or `0xAA 0x03 0x01` vendor frame), shows pending spinner feedback (`isModePending`), and updates state only on confirmation. Home also hosts ANC strength slider and Wind-Noise switch.
- **Files**: `bluetooth/protocol/VerifiedEclipseProtocol.kt`, `bluetooth/AndroidBluetoothRepository.kt`, `ui/components/ListeningModeSelector.kt`, `ui/screens/HomeScreen.kt`.
- **Dependencies**: `GattOperationQueue`, `VerifiedEclipseProtocol`, `LocalSettingsRepository`.
- **Edge Cases & Limitations**: If hardware has no writable control characteristic (`controlWriteChar == null`), returns `DeviceCommandResult.Unsupported` directing users to the stem touch sensor. `⚠️ UNCLEAR — verify` whether physical R-7065 firmware supports JieLi sub-opcode `0x02` (`setAncTuning`) on all hardware revisions.
- **Status**: ✅ Working

#### 3. Independent 10-Band EQ Studio & Hearing Calibration
- **Summary**: Full 10-band equalizer (`32 Hz` to `16 kHz`, `-12.0` to `+12.0 dB` in `0.5 dB` steps) with presets, A/B bypass, hearing test wizard, and JSON import/export.
- **User Behavior**: Drag vertical sliders (with 0 dB haptic detent) or tap +/- buttons; filter/search Mood, Artist, and Custom presets; duplicate, rename, delete, or save custom presets; toggle A/B comparison against flat; run the pure-tone Hearing Calibration wizard (`HearingCalibrationDialog`) to auto-generate a compensated curve.
- **Files**: `ui/screens/EqualizerScreen.kt`, `ui/screens/HearingCalibrationDialog.kt`, `ui/components/EqSparkline.kt`, `viewmodel/EqStudioCoordinator.kt`, `domain/EqProfile.kt`, `audio/SoundToolsEngine.kt`.
- **Dependencies**: `SoundToolsEngine` (`ToolMode.HEARING_CALIBRATION` continuous tone with live `updateHearingToneAmplitude`), `AndroidBluetoothRepository.applyEqProfile` (`0xAA 0x05 0x0A` + 10 signed bytes).
- **Edge Cases & Limitations**: Hardware write sends integer-truncated dB bytes (`gainDb.toInt().toByte()`); if device lacks an open control channel, EQ is saved locally only. Does **not** attach an Android `Equalizer` `AudioEffect` to phone media playback. Artist presets are original studio interpretations (`docs/KNOWN_LIMITATIONS.md`).
- **Status**: ✅ Working

#### 4. Per-Earbud Saved Profile Memory
- **Summary**: Persists and automatically restores acoustic configuration per normalized Bluetooth MAC address (or virtual ID).
- **User Behavior**: Whenever the user changes listening mode, ANC tuning, EQ profile, colorway finish, or scene while connected, `DeviceProfileCoordinator` snapshots settings under `DeviceAcousticProfile`. Reconnecting to that earbud auto-hydrates its saved profile with a 60s manual override grace period so schedule rules don't immediately overwrite it.
- **Files**: `viewmodel/DeviceProfileCoordinator.kt`, `domain/DeviceAndDoseModels.kt`, `data/LocalSettingsRepository.kt`, `viewmodel/MainViewModel.kt`.
- **Dependencies**: DataStore `pref_device_profiles_json`.
- **Edge Cases & Limitations**: Also displays remembered device badges/cards on Home; serialized in v2 backups.
- **Status**: ✅ Working

#### 5. Smart Audio Scenes & Automation Rules
- **Summary**: 1-tap acoustic bundles (`Focus`, `Commute`, `Workout`, `Gaming`, `Sleep`), pinned context chips (`Music`, `Podcasts`, `Calls`, `Gaming`), and automatic schedule/call triggers.
- **User Behavior**: Tapping a Scene updates ANC mode, EQ curve, Spatial settings, Gaming mode, and Touch bundle at once. In `SoundSettingsScreen`, users can toggle schedule windows (e.g., Morning Commute 7–10, Focus 10–17, Evening Wind-Down 21–6) and Voice Call Auto-Clarity.
- **Files**: `domain/SmartAudioScene.kt`, `domain/EcosystemEnhancements.kt` (`ProfileAutomationRule`, `AutomationRuleEvaluator`), `viewmodel/AutomationLinkCoordinator.kt`, `ui/screens/SoundSettingsScreen.kt`, `ui/screens/home/HomeToolsCards.kt`.
- **Dependencies**: `AudioTelemetryCoordinator` (`isInVoiceCall()`, `isActivelyPlayingMedia()`), `MainViewModel` 4.5s ticker loop.
- **Edge Cases & Limitations**: Manual mode/scene changes set a 30-minute `manualRuleOverrideUntilMs` cooldown. Automation evaluation only runs while the app process is alive and connected (`ConnectionPhase.READY`).
- **Status**: ✅ Working

#### 6. Hearing Assist Engine & Foreground Service
- **Summary**: Low-latency live microphone amplification from phone mic to earbuds with safety capping and soft-knee peak limiting.
- **User Behavior**: Grants `RECORD_AUDIO` (and `POST_NOTIFICATIONS` on API 33+), adjusts Input Sensitivity, Output Level (starts at safe `0.15f`, hard-capped at `0.65f`), Speech Clarity (`Off`/`Mild`/`Moderate`), 120 Hz Rumble Reduction, and Peak Limiter, with a prominent Emergency Stop button and persistent foreground notification ("Stop Assist" action).
- **Files**: `audio/HearingAssistEngine.kt`, `audio/HearingAssistService.kt`, `audio/AudioProcessor.kt`, `audio/AudioSessionState.kt`, `ui/screens/HearingAssistScreen.kt`.
- **Dependencies**: `AudioRecord`, `AudioTrack`, `AudioFocusRequest`, `AudioRouteMonitor`.
- **Edge Cases & Limitations**: Displays a warning banner when routed to Phone Speaker to prevent acoustic feedback howl. Audio focus loss stops the engine and syncs `HearingAssistService` stop state back to `MainViewModel`. Zero audio is recorded to disk.
- **Status**: ✅ Working

#### 7. Soundscapes & Sleep Fade-Out
- **Summary**: 100% offline procedural audio synthesis for focus/sleep with timer and 30-second fade-out.
- **User Behavior**: Selects `Gentle Rain`, `Ocean Waves`, `Zen Bell Meditation`, or `Soft White Noise` with 1–60 minute presets (`SleepFadeCalculator` fades out during final 30s). Continues playing when navigating back or backgrounding the app (`ToolMode.RELAXATION` is exempt from transient auto-stop).
- **Files**: `audio/SoundToolsEngine.kt`, `domain/EarbudCareAndRuntime.kt` (`SleepFadeCalculator`), `ui/screens/RelaxationScreen.kt`.
- **Dependencies**: `AudioTrack`, `AudioFocusRequest` (ducks to 25% on `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK`, stops on `AUDIOFOCUS_LOSS`).
- **Edge Cases & Limitations**: Stops automatically if user starts Hearing Assist or Call Mic Test (mutual exclusion).
- **Status**: ✅ Working

#### 8. Acoustic Maintenance (Clean Dust / Drain Moisture)
- **Summary**: Generates targeted speaker-cleaning vibrations to clear dust or water droplets from earbud nozzles.
- **User Behavior**: Switches between `Clean Dust` (350–650 Hz sweep) and `Drain Moisture` (145 Hz hydraulic pulses), reads safety warning (remove earbuds first), and triggers 15s cycles.
- **Files**: `audio/SoundToolsEngine.kt`, `ui/screens/SoundToolsScreen.kt`, `viewmodel/MainViewModel.kt`.
- **Dependencies**: `AudioTrack`, `AudioFocusRequest`.
- **Edge Cases & Limitations**: Loudness depends on phone system media volume. Auto-stops on back navigation or tab switch.
- **Status**: ✅ Working

#### 9. Ear-Tip Fit Test & Channel / Sweep / Latency
- **Summary**: Acoustic diagnostic utilities for passive seal check, driver balance, frequency sweep, and wireless latency measurement.
- **User Behavior**: Runs 5s Fit Test sweep (`EarTipFitTestScreen`, updates onboarding checklist & fit reminder timestamp), plays isolated Left/Right/Stereo/Out-of-Phase chimes, drags L/R channel balance trim (`-1.0f..1.0f`), sweeps 20 Hz–16 kHz across L/R/Both, and taps a reaction pad on pulse chimes to measure wireless+human tap latency (`last 6 samples`).
- **Files**: `ui/screens/EarTipFitTestScreen.kt`, `ui/screens/ChannelLatencyScreen.kt`, `audio/SoundToolsEngine.kt`, `domain/EarbudCareAndRuntime.kt`.
- **Dependencies**: `AudioTrack`, `SettingsRepository`.
- **Edge Cases & Limitations**: Because earbuds do not expose an internal in-ear feedback mic over standard GATT, Fit Test plays a real seal-check sweep and evaluates completion locally (`startFitTestSweep` reports `(true, true)` after full sweep) rather than measuring real ear-canal SPL attenuation. Latency tester measures combined audio pipeline + human reaction time (`10..1200 ms`).
- **Status**: ✅ Working (Fit Test seal detection is sweep-assisted subjective/completion-based; see Section 9)

#### 10. Find My Earbuds Radar
- **Summary**: Locates misplaced earbuds via a safety-capped locator chirp and live BLE RSSI proximity radar.
- **User Behavior**: Chooses Left, Right, or Both channels to play an alternating high-visibility chirp (amplitude `0.65f`, max 15s) while watching live proximity rings driven by `signalQualityState` (`EXCELLENT`/`GOOD`/`FAIR`/`WEAK`/`DEMO`/`UNAVAILABLE`).
- **Files**: `ui/screens/FindMyEarbudsScreen.kt`, `audio/SoundToolsEngine.kt`, `viewmodel/AutomationLinkCoordinator.kt`.
- **Dependencies**: `AndroidBluetoothRepository.signalRssiDbm` (polled periodically while connected), `AudioTrack`.
- **Edge Cases & Limitations**: Audio chirp only works if earbuds are currently paired and within Bluetooth A2DP range (and out of a closed case). Auto-stops on back navigation.
- **Status**: ✅ Working

#### 11. Call Voice Studio & Live Mic Test
- **Summary**: Outgoing call voice EQ presets and real-time microphone level/clipping monitor.
- **User Behavior**: Picks `Crisp Voice`, `Warm Studio`, `Wind Cut`, or `Natural` (writes EQ curve if connected), and runs `CallMicTestEngine` to inspect live dBFS voice pickup, clipping badge, and optional `-6 dB` headphone live monitor (muted by default; warns on phone speaker).
- **Files**: `ui/screens/CallVoiceStudioScreen.kt`, `audio/CallMicTestEngine.kt`, `domain/EarbudCareAndRuntime.kt` (`CallVoicePreset`).
- **Dependencies**: `RECORD_AUDIO` permission, `AudioRecord`, `AudioTrack`, `AudioFocusRequest`.
- **Edge Cases & Limitations**: Auto-stops when leaving `CallVoiceStudioScreen` or opening Hearing Assist / Sound Tools.
- **Status**: ✅ Working

#### 12. Hearing Health, Volume Safety Banner & Daily Dose
- **Summary**: Real-time WHO 85 dBA daily sound exposure tracker and loud-volume safety banner with 1-tap 70% cap.
- **User Behavior**: `SystemVolumeObserver` monitors `STREAM_MUSIC` changes; `AudioTelemetryCoordinator` ticks daily dose every 4.5s using the WHO/NIOSH 3 dB exchange rule when streaming to personal audio (`isMusicActive`), resetting on calendar-day rollover. When estimated output hits `>= 85 dBA` (`LOUD` zone), `LoudVolumeSafetyBanner` appears on Home with "Cap Volume (70%)" and "Dismiss" actions.
- **Files**: `audio/SystemVolumeObserver.kt`, `viewmodel/AudioTelemetryCoordinator.kt`, `domain/DeviceAndDoseModels.kt` (`DailyDoseLedger`, `DailyDoseAccumulator`), `domain/EarbudCareAndRuntime.kt` (`VolumeHealthCalculator`), `ui/screens/HearingHealthScreen.kt`, `ui/components/StudioNavigationComponents.kt`.
- **Dependencies**: `AudioManager`, `Settings.System` `ContentObserver`, DataStore `pref_daily_dose_json`.
- **Edge Cases & Limitations**: dBA values (`42..95 dBA` linear estimate) are approximations based on system volume fraction, not calibrated earbud driver SPL.
- **Status**: ✅ Working

#### 13. Battery Health, Runtime Estimator & Smart Charge Guard
- **Summary**: Displays independent L/R/Case battery levels, remaining playtime estimate, cycle wear retention, and 80% unplug alerts.
- **User Behavior**: Views L/R/Case pills on Home (unavailable shown as `--`), estimated remaining hours (`BatteryRuntimeEstimator`), cycle wear score (`BatteryHealthCalculator`), L/R wear imbalance warning (`>= 15%` delta), and receives a notification once per session when Smart Charge Guard (`>= 80%`) triggers.
- **Files**: `domain/BatteryState.kt`, `domain/EarbudCareAndRuntime.kt`, `ui/components/BatteryIndicators.kt`, `ui/screens/HearingHealthScreen.kt`, `ui/screens/HomeScreen.kt`.
- **Dependencies**: BLE SIG Battery Service `0x180F` / `0x2A19` or Virtual Demo values, DataStore `pref_charge_cycles`.
- **Edge Cases & Limitations**: Charge cycles are manually incremented (`Log +1 Cycle`) rather than automatically detected from hardware battery telemetry. Case battery reports only when an earbud sits inside the open charging case.
- **Status**: ✅ Working

#### 14. Touch Gesture Customization
- **Summary**: Configures Left/Right touch mappings across 4 gestures (`One Tap`, `Two Tap`, `Three Tap`, `Tap & Hold`) and 9 actions, plus preset bundles and an interactive tap simulator.
- **User Behavior**: Loads bundles (`Commute`, `Workout`, `Gaming`, `Podcast`), picks per-gesture actions, tests taps on a simulator card, and taps "Apply Controls to Earbuds".
- **Files**: `domain/TouchMapping.kt`, `ui/screens/TouchSettingsScreen.kt`, `viewmodel/MainViewModel.kt`, `bluetooth/AndroidBluetoothRepository.kt`.
- **Dependencies**: `LocalSettingsRepository`.
- **Edge Cases & Limitations**: **`AndroidBluetoothRepository.applyTouchSettings()` (`L1183–1186`) only logs and saves to DataStore—it does NOT transmit a BLE GATT command to physical earbuds yet.**
- **Status**: ⚠️ Partial (UI, bundles, simulator, and DataStore persistence work; hardware BLE GATT packet transmission is unimplemented)

#### 15. Spatial Soundstage, Bass Boost & Virtualizer
- **Summary**: Controls for 3D Spatial Soundstage (`Studio Booth`, `Live Club`, `Concert Hall`, Room Size/Width/Warmth sliders) plus Bass Boost and Spatial Virtualizer toggles/levels in Equalizer.
- **User Behavior**: Toggles spatial mode, selects room presets, and drags parameter sliders on `SpatialAudioScreen` or enhancement switches on `EqualizerScreen`.
- **Files**: `ui/screens/SpatialAudioScreen.kt`, `ui/screens/EqualizerScreen.kt`, `domain/SmartAudioScene.kt`, `viewmodel/MainViewModel.kt`.
- **Dependencies**: In-memory `MainViewModel` state (`_spatialAudioEnabled`, `_bassBoostEnabled`, `_virtualizerEnabled`).
- **Edge Cases & Limitations**: Parameters are **not persisted across app restarts** (except when triggered via scene/backup) and are **not wired to Android `BassBoost`/`Virtualizer` `AudioEffect` or BLE GATT spatial commands**.
- **Status**: ⚠️ Partial (UI & state management work; DSP/hardware effect binding & standalone persistence missing)

#### 16. Gaming Mode & Earbud Rename
- **Summary**: Low-latency gaming toggle and custom earbud display name editor.
- **User Behavior**: Enables Gaming Mode via Scenes or Sound Settings, or renames the earbuds from Home/Devices/Diagnostics.
- **Files**: `bluetooth/AndroidBluetoothRepository.kt` (`L1188–1206`), `viewmodel/MainViewModel.kt`, `ui/screens/HomeScreen.kt`.
- **Dependencies**: `AndroidBluetoothRepository`.
- **Edge Cases & Limitations**: **`setGamingMode` and `setDeviceName` update local state / log diagnostics without writing actual BLE GATT packets to hardware.**
- **Status**: ⚠️ Partial (local alias/state updates work; hardware BLE write is a stub)

#### 17. Hardware Diagnostics & GATT Tester
- **Summary**: Developer/power-user diagnostics screen for inspecting BLE services, A2DP codec, link stability guard, event logs, and raw hex GATT commands.
- **User Behavior**: Views live link metrics, expands discovered GATT services/characteristics, sends custom hex command payloads (e.g., JieLi RCSP / vendor frames), refreshes telemetry, filters logs (`All`/`GATT`/`Errors`), and copies a full diagnostic report to clipboard.
- **Files**: `ui/screens/DiagnosticsScreen.kt`, `bluetooth/AndroidBluetoothRepository.kt`, `viewmodel/AutomationLinkCoordinator.kt`.
- **Dependencies**: `BluetoothGatt`, `ClipboardManager`.
- **Edge Cases & Limitations**: Unverified raw hex commands can confuse earbud firmware if malformed; protected by `sendRawCommand` check requiring `READY` state and `controlWriteChar`.
- **Status**: ✅ Working

#### 18. Home Screen Widget & Quick Settings Tile
- **Summary**: Android home screen widget (`EclipseAppWidgetProvider`) and Quick Settings tile (`EclipseTileService`) synced via `CompanionSyncBridge`.
- **User Behavior**: Widget displays connection status, L/R/Case battery, EQ/codec, ANC/Off/Transparency buttons, Scene cycler, and deep links to Audio Presets and Fit Test. Quick Settings tile cycles ANC -> Transparency -> Off and opens Audio Presets on long-press (`QS_TILE_PREFERENCES`).
- **Files**: `widget/EclipseAppWidgetProvider.kt`, `quicksettings/EclipseTileService.kt`, `sync/CompanionSyncBridge.kt`, `res/layout/eclipse_app_widget.xml`, `res/xml/eclipse_widget_info.xml`.
- **Dependencies**: `SharedPreferences("eclipse_widget_prefs")`, `AppWidgetManager`, `TileService`.
- **Edge Cases & Limitations**: If the app process is dead when the user taps an ANC/Scene widget button, `CompanionSyncBridge` saves `KEY_PENDING_SURFACE_SYNC = true` and `MainViewModel.syncListeningModeFromSystem()` applies it on next `MainActivity.onResume()`.
- **Status**: ✅ Working

#### 19. Theme Customization, Full Backup (v2) & Offline Manual
- **Summary**: Deep visual customization, accessibility toggles, v2 JSON backup/restore, and searchable offline documentation.
- **User Behavior**: Chooses palette (`Obsidian Eclipse`, `Cyberpunk Neon`, `Studio Gold`), Appearance (`System`/`Light`/`Dark`), AMOLED `#000000`, Material You (Android 12+), Dark Schedule hours, High-Contrast borders, Font Scale (`Standard`/`Comfortable`), Hardware Finish (`Auto`/`Pearl White`/`Obsidian Black`), Fit Reminder interval, and exports/imports `.json` full backups or browses `Help`/`Tips`/`Products`.
- **Files**: `ui/screens/SettingsScreen.kt`, `ui/screens/HelpScreen.kt`, `ui/screens/TipsScreen.kt`, `ui/screens/ProductsScreen.kt`, `ui/theme/Theme.kt`, `domain/EcosystemEnhancements.kt` (`FullBackupCodec`).
- **Dependencies**: `LocalSettingsRepository`, `LocalClipboardManager`.
- **Edge Cases & Limitations**: Material You toggle displays an unsupported notice below Android 12 (`API 31`).
- **Status**: ✅ Working

#### 20. Offline Error Log & Crash Capture
- **Summary**: Privacy-preserving local diagnostic log storing up to 200 uncaught crashes and non-fatal runtime errors with cause classification, reproduction steps, status workflow, and offline sharing/export.
- **User Behavior**: Accessible from both `DiagnosticsScreen` and `SettingsScreen` (showing open/crash badge counts). Users can search logs, filter by status (`Open`/`Resolved`), severity (`Crash`/`Error`/`Warning`/`Info`), and likely cause (`App`/`Device`/`Network`/`Third-Party Service`/`Unknown`), inspect full metadata (`timestamp`, `appVersion`, `deviceModel`, `osVersion`, `contextSummary`, `reproductionSteps`, expandable monospace `stackTrace`), toggle `Open` ↔ `Resolved`, copy to clipboard, export redacted `.json` or `.txt` via SAF `CreateDocument`, share via `FileProvider` (`ACTION_SEND`), or clear resolved/all logs behind a confirmation dialog.
- **Files**: `EclipseApplication.kt`, `domain/ErrorLogModels.kt`, `data/ErrorLogRepository.kt`, `data/BreadcrumbTracker.kt`, `viewmodel/ErrorLogCoordinator.kt`, `ui/screens/ErrorLogScreen.kt`, `res/xml/error_log_file_paths.xml`.
- **Dependencies**: Internal storage JSON (`filesDir/eclipse_error_logs_v1.json`), cache-scoped `FileProvider` (`${applicationId}.fileprovider`), `ActivityResultContracts.CreateDocument`, `Thread.UncaughtExceptionHandler`.
- **Edge Cases & Limitations**: Automatically redacts MAC addresses, personal device aliases, emails, bearer/API tokens, secrets, and user file paths before saving and again on export/share. Uses an adaptive Master-Detail split view on screens `>= 600.dp` and a `ModalBottomSheet` inspector on phones.
- **Status**: ✅ Working

---

## 5. UI / UX

### Screen-by-Screen Inventory (All 20 `AppScreen` Routes)

| Route (`AppScreen`) | Composable & File | Purpose |
| :--- | :--- | :--- |
| `HOME` | `HomeScreen` (`ui/screens/HomeScreen.kt`, `home/HomeHeroCards.kt`, `home/HomeToolsCards.kt`) | Dashboard: hardware hero, L/R/Case battery, ANC selector + fine-tuning, Smart Scenes, loud-volume banner, onboarding checklist, searchable tool grid |
| `SCAN` | `DevicesScanScreen` (`ui/screens/DevicesScanScreen.kt`) | BLE device scanner, bonded device list, compatibility badges, Virtual Demo launcher |
| `SOUND_SETTINGS` | `SoundSettingsScreen` (`ui/screens/SoundSettingsScreen.kt`) | Audio scenes, EQ quick picker, Spatial/Call links, Pinned Activity Contexts, Automation Rules & schedule editor |
| `EQUALIZER` | `EqualizerScreen` (`ui/screens/EqualizerScreen.kt`) + `HearingCalibrationDialog` | 10-band studio mixer, real-time animated spectrum preview, A/B bypass, Bass Boost/Virtualizer, preset manager, hearing test dialog |
| `TOUCH_SETTINGS` | `TouchSettingsScreen` (`ui/screens/TouchSettingsScreen.kt`) | Left/Right 4-gesture mapping, quick bundles, interactive tap simulator |
| `HEARING_ASSIST` | `HearingAssistScreen` (`ui/screens/HearingAssistScreen.kt`) | Live mic-to-earbud amplifier, signal level meter, peak limiter badge, safety controls, emergency stop |
| `RELAXATION` | `RelaxationScreen` (`ui/screens/RelaxationScreen.kt`) | 4 offline soundscapes, 1–60m duration selector, 30s sleep fade toggle, session timer |
| `SOUND_TOOLS` | `SoundToolsScreen` (`ui/screens/SoundToolsScreen.kt`) | Clean Dust (350–650 Hz) & Drain Moisture (145 Hz) maintenance pulse tools with acoustic instructions |
| `FIND_MY_EARBUDS` | `FindMyEarbudsScreen` (`ui/screens/FindMyEarbudsScreen.kt`) | L/R/Both chirp trigger + live BLE RSSI proximity radar visualization |
| `FIT_TEST` | `EarTipFitTestScreen` (`ui/screens/EarTipFitTestScreen.kt`) | 5s acoustic seal sweep test with progress ring and L/R seal results |
| `HEARING_HEALTH` | `HearingHealthScreen` (`ui/screens/HearingHealthScreen.kt`) | WHO 85 dBA daily dose gauge, safe volume limiter toggle, battery health/cycle insights, 80% Charge Guard, Care checklist |
| `SPATIAL_AUDIO` | `SpatialAudioScreen` (`ui/screens/SpatialAudioScreen.kt`) | 3D soundstage toggle, room presets (`Studio Booth`, `Live Club`, `Concert Hall`), Room Size / Width / Warmth sliders |
| `CHANNEL_LATENCY` | `ChannelLatencyScreen` (`ui/screens/ChannelLatencyScreen.kt`) | L/R/Stereo/Out-of-Phase chime tests, L/R balance trim, 20 Hz–16 kHz sweep, tap-sync latency tester |
| `CALL_VOICE_STUDIO` | `CallVoiceStudioScreen` (`ui/screens/CallVoiceStudioScreen.kt`) | Outgoing voice clarity EQ presets + live `AudioRecord` pickup meter, clipping indicator, -6 dB headphone monitor |
| `DIAGNOSTICS` | `DiagnosticsScreen` (`ui/screens/DiagnosticsScreen.kt`) | Link stability guard, codec badge, discovered GATT tree inspector, raw hex packet sender, filtered event logs, Error Log summary card, copy report |
| `ERROR_LOG` | `ErrorLogScreen` (`ui/screens/ErrorLogScreen.kt`) | Searchable & filterable offline Error Log with Master-Detail inspector, cause classification, repro steps, stack trace, Open/Resolved toggle, export/share/clear |
| `TIPS` | `TipsScreen` (`ui/screens/TipsScreen.kt`) | Top-level tab with curated hardware care, fit, traffic safety, and battery longevity cards |
| `PRODUCTS` | `ProductsScreen` (`ui/screens/ProductsScreen.kt`) | Top-level tab detailing Ronin Eclipse (R-7065) acoustic, power, and driver specifications |
| `HELP` | `HelpScreen` (`ui/screens/HelpScreen.kt`) | Searchable offline manual covering hardware, ANC, pairing, case battery, Hearing Assist, and maintenance |
| `SETTINGS` | `SettingsScreen` (`ui/screens/SettingsScreen.kt`) | Searchable settings for Theme/Appearance/AMOLED/Schedule/Finish/Font Scale, low-battery threshold, v2 JSON backup, reset |

### Design System, Colors, Typography & Spacing

- **Component Library (`ui/components/`)**: Custom Material 3 wrappers built on `EclipseSpacing` (`ScreenHorizontal = 20.dp`, `SectionGap = 16.dp`, `ElementGap = 12.dp`, `ChipGap = 8.dp`, `CardPadding = 16.dp`, `CardRadius = 16.dp`, `ControlRadius = 12.dp`):
  - `EclipseTopBar`, `EclipseScreenScaffold`, `EclipseMinimalCard`, `EclipseStatusPill`, `EclipseFilterBar`, `EclipseFilterChip`, `EclipseSearchField`, `EclipseInlineErrorBanner`, `EclipseCodecBadge`, `EclipseSignalMeter`.
  - `EclipseStudioQuickSwitchBar` (horizontal studio tab bar linking `Audio`, `EQ Studio`, `Fit Test`, `L/R & Sweep`, `Diagnostics`).
  - `LoudVolumeSafetyBanner` (warning container with volume gauge and 70% cap CTA).
  - `ListeningModeSelector`, `EarbudBatteryRow`, `EqMiniSparkline`, `EclipseArtwork`.
- **Color Palettes (`ui/theme/Color.kt` & `ui/theme/Theme.kt`)**:
  - **Obsidian Eclipse (Default)**:
    - Light: Background `#F1F2EC`, Surface `#F9FAF6`, SurfaceVariant `#E4E6DE`, Primary `#4749DF`, Tertiary `#1F6D4D`, Error `#BA1A1A`, Outline `#C2C4BA`.
    - Dark: Background `#121314`, Surface `#1E2024`, Primary `#818CF8`, Secondary `#5D5FEF`, Tertiary `#82C9A5`, Error `#F2A09A`, Outline `#3A3E48`.
  - **Cyberpunk Neon**:
    - Light: Background `#EAF2F6`, Surface `#F6FAFD`, Primary `#006D7E`, Secondary `#C60047`, Tertiary `#006B46`.
    - Dark: Background `#090A0F`, Surface `#12141F`, Primary `#00F0FF`, Secondary `#FF0055`, Tertiary `#00FF9D`.
  - **Studio Gold**:
    - Light: Background `#F3EDE3`, Surface `#FCF9F3`, Primary `#8B5D12`, Secondary `#9A6818`, Tertiary `#386A31`.
    - Dark: Background `#141312`, Surface `#1E1B18`, Primary `#E5B869`, Secondary `#D4A350`, Tertiary `#9AC982`.
  - **Modes**: AMOLED Pure Black (`#000000` background, `#0A0B0D` surface), Material You Dynamic Color (Android 12+), and High-Contrast Accessibility (`1.5.dp` borders + 42–45% white/black text & outline lerp).
- **Typography (`ui/theme/Type.kt`)**:
  - Display & Headlines: `SpaceGroteskFontFamily` (`res/font/space_grotesk.ttf`) with tabular numerals (`tnum`).
  - Body & Labels: `PlusJakartaSansFontFamily` (`res/font/plus_jakarta_sans.ttf`).
  - Technical / dB / Telemetry Readouts: `JetBrainsMonoFontFamily` (`res/font/jetbrains_mono.ttf`).
  - Dynamic scaling via `FontScalePreference` (`STANDARD = 1.0f`, `COMFORTABLE = 1.1f`).

### Navigation, Responsiveness, Accessibility & Visual Style

- **Navigation Model (`MainActivity.kt`)**:
  - Single `NavHost` over `AppScreen` enum string routes.
  - 4 Top-Level Tabs: `HOME`, `TIPS`, `PRODUCTS`, `SETTINGS` (using `saveState = true`, `restoreState = true`, `popUpTo(startDestination)`).
  - Studio Quick-Switch Bar navigates across 5 studio screens (`popUpTo(HOME)` non-inclusive).
  - Predictive Back enabled in `AndroidManifest.xml` (`android:enableOnBackInvokedCallback="true"`).
  - Deep links handled in `MainActivity.captureDeepLinkIntent()` via `NavigationDeepLinkContract` (`SOUND_SETTINGS`, `FIT_TEST`, `EQUALIZER`, `DIAGNOSTICS`, `CHANNEL_LATENCY`).
  - Floating top notification banner (`top_notification_banner`) positioned `68.dp` below status bar so top-bar actions remain unobstructed, with auto-dismiss (3.2s), `Dismiss` button, and horizontal/upward drag-to-dismiss.
- **Responsiveness**:
  - Edge-to-edge enabled (`enableEdgeToEdge()`, `statusBarsPadding()`).
  - `BoxWithConstraints` at root switches from `NavigationBar` (`< 600.dp`) to `NavigationRail` (`>= 600.dp`) and caps content width at `960.dp`.
  - Several screens (`EqualizerScreen`, `HearingHealthScreen`, etc.) include landscape/wide two-pane adjustments.
- **Accessibility**:
  - `minimumInteractiveComponentSize()` (`>= 48.dp`) on buttons/controls, `Role` semantics (`Tab`, `Button`, `Switch`), `CustomAccessibilityAction` steppers on vertical EQ sliders, `contentDescription` on icons/artwork, and High-Contrast + Comfortable typography options.
- **Animations**:
  - 220 ms `animateColorAsState` across `ColorScheme` transitions; `NavHost` horizontal slide + fade transitions (150–220 ms); spring-animated chips/tabs; `AnimatedVisibility` on banners and expandable cards.
- **Look & Feel**: Hardware-studio utility aesthetic—clean surface contrast, crisp `1.dp` (`1.5.dp` in high-contrast) borders, monospace numeric telemetry badges, purposeful color-coded acoustic tiles, and restrained density with generous `16–20.dp` padding.

---

## 6. Data & State

### Core Data Models & Schemas

| Model | File | Key Fields & Types |
| :--- | :--- | :--- |
| `BatteryState` / `ReportedValue<T>` | `domain/BatteryState.kt` | `left: ReportedValue<Int>`, `right: ReportedValue<Int>`, `case: ReportedValue<Int>`, `isCharging: ReportedValue<Boolean>` (`Available(value, reportedAtEpochMillis)` vs `Unavailable(reason)`) |
| `ListeningMode` | `domain/ListeningMode.kt` | Enum: `ANC("Noise Reduction")`, `NORMAL("Off")`, `TRANSPARENCY("Transparency")` |
| `ConnectionState` / `ConnectionPhase` | `bluetooth/ScanResult.kt`, `domain/ListeningMode.kt` | `phase: ConnectionPhase` (`DISCONNECTED`..`READY`..`ERROR`), `deviceId`, `deviceName`, `isAudioConnected`, `message`, `lastConnectedTimeMillis` |
| `EqProfile` / `EqBand` | `domain/EqProfile.kt` | `id: String`, `name: String`, `category: EqPresetCategory`, `bands: List<EqBand>` (`centerHz: Int`, `gainDb: Float` clamped `-12f..12f`), `createdAtEpochMillis: Long`, `isUserEditable: Boolean` |
| `DeviceTouchSettings` / `EarbudTouchConfig` | `domain/TouchMapping.kt` | `leftConfig: EarbudTouchConfig`, `rightConfig: EarbudTouchConfig` (`oneTap`, `twoTap`, `threeTap`, `tapAndHold`: `TouchAction`), `isAppliedToEarbuds: Boolean`, `lastAppliedTimestamp: Long?` |
| `DeviceAcousticProfile` | `domain/DeviceAndDoseModels.kt` | `normalizedAddress: String`, `deviceName: String`, `listeningMode: ListeningMode`, `ancStrengthPercent: Int`, `windNoiseReduction: Boolean`, `eqProfileId: String`, `earbudFinish: EarbudFinish`, `updatedAtEpochMs: Long` |
| `DailyDoseLedger` | `domain/DeviceAndDoseModels.kt` | `epochDay: Long`, `accumulatedDosePercent: Float`, `listeningSeconds: Int`, `peakEstimatedDba: Int`, `lastUpdatedEpochMs: Long` |
| `VolumeHealthSnapshot` | `domain/EarbudCareAndRuntime.kt` | `volumePercent: Int`, `estimatedDba: Int`, `zone: VolumeExposureZone`, `dailyDosePercent: Int`, `safeLimitEnabled: Boolean`, `guidance: String` |
| `ProfileAutomationRule` | `domain/EcosystemEnhancements.kt` | `id`, `name`, `description`, `triggerType: AutomationTriggerType` (`SCHEDULE`, `VOICE_CALL`, `MEDIA_PLAYBACK`), `startHour`, `endHour`, `targetScene`, `targetMode`, `targetEqId`, `ancStrengthPercent`, `enabled` |
| `OnboardingChecklistState` | `domain/EcosystemEnhancements.kt` | `completedStepIds: Set<String>`, `isCollapsed`, `isDismissed`, `fitReminderIntervalDays: Int`, `lastFitTestEpochMs: Long?` |
| `FullBackupPayload` | `domain/EcosystemEnhancements.kt` | Schema `"eclipse_companion_backup"` v2 (backward compatible with v1 EQ JSON array): appearance, audio, custom EQ, touch, automation rules, onboarding, device profiles |
| `AudioCodecInfo` & `LinkStabilityState` | `domain/EcosystemEnhancements.kt` | Codec (`codecName`, `sampleRateHz`, `bitsPerSample`, `channelMode`, `isHardwareReported`, `isDemo`); Link (`guardEnabled`, `status`, `dropoutCount`, `recoveryCount`, `summary`) |
| `SignalQualityState` | `domain/EarbudCareAndRuntime.kt` | `band: SignalQualityBand` (`EXCELLENT` >= -58, `GOOD` >= -70, `FAIR` >= -82, `WEAK`, `DEMO`, `UNAVAILABLE`), `rssiDbm: Int?`, `summary: String` |
| `HearingAssistSettings` | `audio/AudioSessionState.kt` | `inputGain: Float`, `outputGain: Float` (`0.05f..0.65f`), `speechClarity: SpeechClarity`, `rumbleReduction: RumbleReduction`, `limiterEnabled: Boolean` |
| `AppError` (UI vs Core) | `domain/AppError.kt` & `core/AppError.kt` | UI `domain.AppError`: `id`, `title`, `message`, `severity`, `recoveryLabel`, `recoveryAction: RecoveryActionType`, `scope: ErrorScope`. (`core/AppError.kt` is an unused sealed class hierarchy) |
| `ErrorLogEntry` | `domain/ErrorLogModels.kt` | `id`, `timestampEpochMs`, `appVersion`, `deviceModel`, `osVersion`, `severity: ErrorLogSeverity`, `cause: ErrorLogCause`, `status: ErrorLogStatus`, `title`, `message`, `stackTrace`, `contextSummary`, `contextAttributes`, `reproductionSteps`, `isUncaughtCrash` |

### Storage & Preferences

- **Jetpack DataStore (`eclipse_companion_prefs` in `data/LocalSettingsRepository.kt`)**: Stores all 38 preference keys (theme, appearance, AMOLED, dynamic color, finish, dark schedule, high contrast, font scale, onboarding checklist, automation rules JSON, link guard, channel balance, care timestamps JSON, active scene, low battery threshold, last device, active EQ ID, custom EQ JSON, touch settings JSON, gaming mode, ANC strength, wind reduction, charge cycles, charge guard, sleep fade, call voice preset, per-device profiles JSON, daily dose ledger JSON).
- **Atomic Internal Error Log File (`filesDir/eclipse_error_logs_v1.json` in `data/ErrorLogRepository.kt`)**: Stores up to 200 redacted `ErrorLogEntry` records offline via pure-Kotlin JSON encoding (`ErrorLogCodec`) with synchronous crash persistence and temp-file atomic swap; `BreadcrumbTracker` keeps the last 15 navigation/action steps strictly in memory until an error/crash occurs.
- **SharedPreferences (`eclipse_widget_prefs` in `sync/CompanionSyncBridge.kt`)**: Mirrors snapshot state (`isConnected`, battery percentages, active mode, active scene, EQ name, codec, signal label, `pending_surface_sync`) for `EclipseAppWidgetProvider` and `EclipseTileService`.
- **Backup**: `allowBackup="false"` in `AndroidManifest.xml`; user portability is handled via explicit v2 JSON export/import and SAF error report export.

### BLE GATT Protocol & Hardware Calls (`VerifiedEclipseProtocol.kt` & `AndroidBluetoothRepository.kt`)

- **Standard SIG**: Battery Service `0x180F` / `0x2A19` (`UInt8` 0–100), Device Info `0x180A` (`0x2A24` Model, `0x2A26` Firmware, `0x2A29` Manufacturer).
- **JieLi (JL) RCSP**: Service `0xAE00` (Write `0xAE01`, Notify `0xAE02`) & Alt Service `0xAE30` (`0xAE98`/`0xAE99`).
  - Listening Mode frame: `[0xFE, 0xDC, 0xBA, 0x00, 0x07, lenHi, lenLo, 0x01, modeByte, xorChecksum]` (`0x00`=Off, `0x01`=ANC, `0x02`=Transparency).
  - ANC Tuning frame: sub-opcode `0x02` with `strengthPercent` (`25..100`) and `windFlag` (`0x00`/`0x01`).
- **Vendor TWS Frames**: Services `0xFEE0` (`0xFEE1`/`0xFEE2`), `0xFFF0` (`0xFFF1`/`0xFFF2`/`0xFFF4`).
  - Listening Mode: `[0xAA, 0x03, 0x01, modeByte, xorChecksum]`.
  - ANC Tuning: `[0xAA, 0x04, 0x02, strength, wind, xorChecksum]`.
  - 10-Band EQ: `[0xAA, 0x05, 0x0A, gain0..gain9]` (sent via `applyEqProfile`).

### State Management & Permissions

- **State Management**: Reactive `StateFlow` / `MutableStateFlow` in `MainViewModel` and coordinators, collected in Compose via `collectAsState()`. Audio concurrency is guarded by `MainViewModel.stopConflictingAudioTools(...)` (mutual exclusion across `HearingAssistEngine`, `CallMicTestEngine`, and `SoundToolsEngine`) and `SoundToolsEngine.playbackGeneration` (`AtomicLong`) to prevent cancelled coroutines from closing newly started `AudioTrack`s.
- **Permissions (`AndroidManifest.xml`)**:
  - `BLUETOOTH_SCAN` (`usesPermissionFlags="neverForLocation"`), `BLUETOOTH_CONNECT` (API 31+).
  - `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION` (all `maxSdkVersion="30"`).
  - `RECORD_AUDIO`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`, `POST_NOTIFICATIONS` (API 33+), `VIBRATE`.
  - No `INTERNET` permission.

---

## 7. How to Run / Build / Test / Deploy

### Prerequisites
- **JDK**: 17 or higher (project compiles Java 11 bytecode via AGP 9.1.1 / Gradle 9.3.1).
- **Android SDK**: Platform SDK `36` (`compileSdk = 36`, `minSdk = 24`). Set `ANDROID_SDK_ROOT` (do **not** rely on `local.properties` in containerized builds).
- **Gradle**: `gradle` CLI on `PATH` (note: `./gradlew` wrapper script is not included at repo root; use `gradle`).

### Install & Build Commands
```bash
# Resolve dependencies and build debug APK (runs KSP + Kotlin + Compose)
gradle :app:assembleDebug

# Build release APK (requires KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD env vars)
gradle :app:assembleRelease
```
- Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.
- Release APK output: `app/build/outputs/apk/release/app-release.apk`.

### Dev Server / Emulator Preview
- This is a native Android application (no Node/Vite dev server). Run on an Android Studio emulator or physical Android device (API 24+) via Android Studio Run or `adb install -r app/build/outputs/apk/debug/app-debug.apk`. For testing without physical earbuds, launch **Try Virtual Emulator Mode** from the Home or Devices screen.

### Test & Offline Audit Commands
```bash
# Run the complete unit test suite offline (pure JVM, zero network/Robolectric JAR downloads required)
gradle :app:testDebugUnitTest

# Verify zero INTERNET permission in merged manifest and offline policy
bash scripts/check_no_network.sh
bash scripts/verify_offline_dependencies.sh
```

### Deployment Process
- Release builds use `signingConfigs.getByName("release")` reading `KEYSTORE_PATH` (defaults to `${rootDir}/my-upload-key.jks`), `STORE_PASSWORD`, `KEY_PASSWORD`, and `keyAlias = "upload"` in `app/build.gradle.kts`. Debug builds use `${rootDir}/debug.keystore`.
- Generated APKs/AABs can be distributed directly or uploaded to Google Play (`android:allowBackup="false"`, `neverForLocation` BLE scan flag, Android 14 `foregroundServiceType="microphone"`).

---

## 8. Conventions & Code Style

- **Kotlin Style**: Official Kotlin style (`kotlin.code.style=official` in `gradle.properties`), `nonTransitiveRClass=true`, ViewModel `StateFlow` exposed as read-only (`asStateFlow()`) with private `MutableStateFlow` backing fields.
- **Naming Conventions**:
  - Screens: `<Feature>Screen.kt` in `ui/screens/` with `FooScreen(viewModel)` and optional stateless `FooScreenContent(...)`.
  - Reusable UI: `Eclipse<Component>.kt` prefix in `ui/components/`.
  - Domain models/calculators: Pure Kotlin in `domain/` (`*Calculator`, `*Evaluator`, `*State`).
  - Test tags: Mandatory `snake_case` `Modifier.testTag("...")` on primary interactive Compose elements (e.g., `connect_button`, `save_preset_button`, `top_notification_banner`).
  - Resources: Descriptive `snake_case` IDs in `res/values/strings.xml`; `ic_` prefix for vector drawables; `widget_*` prefix for widget drawables.
- **UI Rules**:
  - Never hardcode hex colors inside Composables—always read `MaterialTheme.colorScheme` or `LocalEclipseColors.current`.
  - Minimum `48.dp` touch targets (`minimumInteractiveComponentSize()` / `heightIn(min = 48.dp)`) and explicit `contentDescription` on non-decorative icons/images.
  - Keep files modular (note: `MainViewModel.kt`, `EqualizerScreen.kt`, `HomeScreen.kt`, `AndroidBluetoothRepository.kt`, and `LocalSettingsRepository.kt` have grown beyond 500 lines and are candidates for further splitting).
- **Import Ordering**: Standard Android Studio alphabetical grouping (`android.*`, `androidx.*`, `com.example.*`, `kotlinx.*`, `java.*`).
- **Commit / Branch Conventions**: `⚠️ UNCLEAR — verify` (no `.git` hook templates or commitlint configs present in repo root).

---

## 9. Known Issues, TODOs & Tech Debt

### TODO / FIXME / HACK Comments Found
- `app/src/main/res/xml/data_extraction_rules.xml:8`: `<!-- TODO: Use <include> and <exclude> to control what is backed up.` (default Android template XML; note `android:allowBackup="false"` is set in `AndroidManifest.xml`).

### Known Bugs & Gaps
1. **Unimplemented Hardware BLE Writes (`bluetooth/AndroidBluetoothRepository.kt`)**:
   - `applyTouchSettings()` (`L1183–1186`) only logs and returns `Confirmed`—it never transmits touch mappings over BLE GATT.
   - `setGamingMode()` (`L1188–1197`) validates connection state and logs without writing a GATT packet.
   - `setDeviceName()` (`L1199–1206`) updates `_connectionState.deviceName` in memory without sending a rename command to the earbuds or persisting the rename across disconnects unless triggered via `DeviceProfileCoordinator`.
2. **Spatial Audio / Bass Boost / Virtualizer Are State-Only (`MainViewModel.kt`, `EqualizerScreen.kt`, `SpatialAudioScreen.kt`)**:
   - `_bassBoostEnabled`, `_bassBoostLevel`, `_virtualizerEnabled`, `_virtualizerLevel`, and `_spatialAudioEnabled` / room parameters are not hooked up to Android `android.media.audiofx.BassBoost` / `Virtualizer` / `Equalizer` or hardware GATT opcodes, nor are standalone Bass Boost / Virtualizer / Spatial settings persisted in DataStore across app restarts.
3. **Platform Metadata & Unused Template Plugins**:
   - `metadata.json` retains `"MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"` from the AI Studio platform template (required by platform metadata rules), and `build.gradle.kts` applies `secrets` and `google-services` plugins even though the app is strictly offline.
4. **Subjective Fit Test & Manual Charge Cycles**:
   - `SoundToolsEngine.startFitTestSweep` runs a 5s sweep and always completes with `onFinished(true, true)` (`SoundToolsEngine.kt`), acting as a guided seal-check audio sweep rather than objective in-ear microphone acoustic measurement.
   - Charge cycles in `HearingHealthScreen` are incremented manually via `+1 Cycle` rather than inferred from battery telemetry deltas.
5. **Large File Tech Debt**:
   - `MainViewModel.kt`, `EqualizerScreen.kt`, `HomeScreen.kt`, `AndroidBluetoothRepository.kt`, and `LocalSettingsRepository.kt` are monolithic and benefit from modularization.
   - In `AndroidBluetoothRepository.kt`, `connectVirtualDevice()` populates `ProtocolCapabilities` with `meditationControl = true` and `factoryReset = true`, whereas `ProtocolCapabilities.OFFICIAL_ECLIPSE_DETECTED` sets both `false`, and no factory-reset action exists in UI.

---

## 10. Open Areas for Improvement

### 🚀 New Feature Ideas
1. **Real Android `AudioEffect` Session Binding for EQ, Bass Boost & Virtualizer**: Attach Android `android.media.audiofx.Equalizer`, `BassBoost`, and `LoudnessEnhancer` (using `AudioManager` / `AudioPlaybackConfiguration` or global session where OEM permits) so EQ sliders and Bass Boost actively shape phone media audio even on earbuds without hardware DSP GATT support.
2. **Real BLE GATT Framing for Touch Mapping, Gaming Mode & Rename**: Capture/verify JieLi RCSP opcodes for key-mapping (`0x07` sub-opcodes) and device alias write, and implement real `queue.execute` writes in `AndroidBluetoothRepository.applyTouchSettings`, `setGamingMode`, and `setDeviceName` with fallback notices on unsupported firmware.
3. **Automatic Charge-Cycle Estimation**: Track cumulative positive battery charge deltas (`%` gained while connected in case) in `LocalSettingsRepository` to increment estimated Li-ion charge cycles automatically instead of relying solely on the manual `+1 Cycle` button.
4. **A2DP / Audio Playback Auto-Calibration Check on Connect**: When an earbud connects and plays media, display an inline codec & latency quick badge on Home with 1-tap `Channel & Latency` verification.
5. **Custom Automation Rule Creator & Editor**: Allow users to add, edit, and delete custom `ProfileAutomationRule` schedules (days of week, start/end hours, target scene) inside `SoundSettingsScreen` instead of only toggling the 4 built-in rules.

### ✨ Existing-Feature Enhancements
6. **Persist Spatial Audio, Bass Boost & Virtualizer Preferences**: Add DataStore keys in `LocalSettingsRepository` and fields in `DeviceAcousticProfile` / `FullBackupPayload` so Bass Boost, Virtualizer, and Spatial Audio sliders survive app restarts.
7. **Interactive Fit Test Subjective Prompts**: Upgrade `EarTipFitTestScreen` from unconditional `(true, true)` completion to asking the user whether bass resonance sounded sealed or leaky (or comparing ANC On vs Off tone leakage) before recording pass/fail per ear.
8. **Soundscapes Mixing & Custom Sound Combinations**: Allow layering `Gentle Rain` + `Zen Bell` or adjusting independent noise warmth in `SoundToolsEngine` + `RelaxationScreen`.
9. **Hearing Assist Multi-Band EQ / Balance Integration**: Pass the user's saved `HearingCalibrationDialog` threshold curve or `channelBalance` trim directly into `AudioProcessor.processBuffer` for personalized hearing assistance.

### 🎨 UI Polish Opportunities
10. **Decompose Large Screen Files**: Extract `EqualizerScreen.kt` (1,663 lines) and `HomeScreen.kt` (1,442 lines) into focused sub-composables (e.g., `EqMixerSection`, `EqPresetBrowser`, `EqEnhancementsCard`) to improve preview speed and readability.
11. **Live Waveform / Spectrum Reactivity in Equalizer & Relaxation**: Feed real output amplitude envelopes from `SoundToolsEngine` (or `AudioProcessor.lastNormalizedLevel` in Hearing Assist) into the Equalizer/Soundscape visualizers instead of synthetic idle animation.

### 🧭 UX Flow Improvements
12. **Auto-Reconnect Last Known Earbud on Launch**: Offer an optional toggle in `SettingsScreen` to automatically attempt GATT reconnect to `lastConnectedDeviceAddress` on app open if Bluetooth is enabled and the device is bonded nearby.
13. **Onboarding Checklist Contextual Deep Links & Skip-to-Ready**: Allow users to dismiss individual checklist steps without hiding the entire card, and show completion badges on Home tool tiles.

### 🐛 Likely Bug Fixes
14. **Migrate `FullBackupCodec` / `LocalSettingsRepository` `org.json` Calls to `OfflineJsonParser`**: Extend `OfflineJsonParser` to replace remaining `org.json` usage in `FullBackupCodec` and `EqStudioCoordinator` so backup validation is also 100% pure-Kotlin testable without Android framework stubs.
15. **Add Direct Intent Support for `AndroidBluetoothRepository` A2DP Profile Disconnect**: Complement `AudioRouteMonitor` route-change auto-pause with an explicit `BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED` receiver if background headset drops occur faster than `AudioDeviceCallback` on older OEMs.

### ⚡ Performance & Code-Quality Wins
17. **Split `MainViewModel.kt` & `LocalSettingsRepository.kt`**: Move remaining inline feature logic (Spatial, Fit Test, Latency, Care Tasks, Touch Draft) into dedicated coordinators (`TouchAndCareCoordinator`, `DiagnosticsToolsCoordinator`) and split `LocalSettingsRepository` DataStore mappers from `FullBackupCodec` calls.
18. **Replace Java `Math.pow` / `SimpleDateFormat` in Hot Paths & Composables**: Use Kotlin `pow`, `remember { SimpleDateFormat(...) }` in `HearingHealthScreen.kt`, and `kotlinx.coroutines.Dispatchers.Default` for heavy JSON backup exports.

---

## 11. Quick-Reference Cheat Sheet

| If you want to change... | Look at... |
| :--- | :--- |
| App name, package ID, dependencies, or signing | `app/build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/res/values/strings.xml`, `metadata.json` |
| Permissions, services, widget/tile receivers | `app/src/main/AndroidManifest.xml` |
| Theme palettes, AMOLED black, High Contrast, fonts | `app/src/main/java/com/example/ui/theme/Color.kt`, `Theme.kt`, `Type.kt`, `app/src/main/res/font/` |
| Navigation routes, adaptive rail, toast banner, deep links | `app/src/main/java/com/example/MainActivity.kt`, `viewmodel/MainViewModel.kt` (`AppScreen`, `NavCommand`), `domain/DeviceAndDoseModels.kt` (`NavigationDeepLinkContract`) |
| Shared UI cards, spacing tokens, quick-switch bar, safety banner | `app/src/main/java/com/example/ui/components/EclipseChrome.kt`, `StudioNavigationComponents.kt` |
| Home screen & tool cards | `app/src/main/java/com/example/ui/screens/HomeScreen.kt`, `ui/screens/home/HomeHeroCards.kt`, `ui/screens/home/HomeToolsCards.kt` |
| 10-band EQ, presets, A/B bypass, hearing test | `app/src/main/java/com/example/ui/screens/EqualizerScreen.kt`, `HearingCalibrationDialog.kt`, `viewmodel/EqStudioCoordinator.kt`, `domain/EqProfile.kt` |
| BLE scanning, GATT queue, RCSP/vendor packets, Virtual Demo | `app/src/main/java/com/example/bluetooth/AndroidBluetoothRepository.kt`, `GattOperationQueue.kt`, `protocol/VerifiedEclipseProtocol.kt` |
| Per-earbud saved profile memory | `app/src/main/java/com/example/viewmodel/DeviceProfileCoordinator.kt`, `domain/DeviceAndDoseModels.kt` (`DeviceAcousticProfile`) |
| Hearing Assist DSP, foreground service & mic test | `app/src/main/java/com/example/audio/HearingAssistEngine.kt`, `HearingAssistService.kt`, `AudioProcessor.kt`, `CallMicTestEngine.kt` |
| Soundscapes, Dust/Moisture, Fit Test, Sweep, Locator audio | `app/src/main/java/com/example/audio/SoundToolsEngine.kt`, `audio/AudioRouteMonitor.kt` |
| Live system volume, WHO daily dose & loud banner | `app/src/main/java/com/example/audio/SystemVolumeObserver.kt`, `viewmodel/AudioTelemetryCoordinator.kt`, `domain/DeviceAndDoseModels.kt` |
| DataStore persistence & v2 JSON backup/restore | `app/src/main/java/com/example/data/SettingsRepository.kt`, `LocalSettingsRepository.kt`, `domain/EcosystemEnhancements.kt` (`FullBackupCodec`) |
| Offline Error Log, crash capture, sanitizer & export | `app/src/main/java/com/example/EclipseApplication.kt`, `domain/ErrorLogModels.kt`, `data/ErrorLogRepository.kt`, `data/BreadcrumbTracker.kt`, `viewmodel/ErrorLogCoordinator.kt`, `ui/screens/ErrorLogScreen.kt` |
| Home widget & Quick Settings ANC tile | `app/src/main/java/com/example/widget/EclipseAppWidgetProvider.kt`, `quicksettings/EclipseTileService.kt`, `sync/CompanionSyncBridge.kt` |
| Unit tests & offline verification scripts | `app/src/test/java/com/example/`, `scripts/check_no_network.sh`, `scripts/verify_offline_dependencies.sh` |

---

## How to Use This Document

Read sections 1–6 for context, then jump to section 10 to pick an improvement area.
