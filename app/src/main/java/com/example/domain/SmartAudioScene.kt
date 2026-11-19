package com.example.domain

enum class AudioScene(
    val displayName: String,
    val subtitle: String,
    val listeningMode: ListeningMode,
    val eqProfileId: String,
    val spatialEnabled: Boolean,
    val spatialRoomSize: Int,
    val spatialWidth: Int,
    val spatialWarmth: Int,
    val gamingMode: Boolean,
    val touchBundle: TouchControlBundle
) {
    FOCUS(
        displayName = "Focus",
        subtitle = "ANC • Vocal clarity EQ",
        listeningMode = ListeningMode.ANC,
        eqProfileId = "mood_focus",
        spatialEnabled = false,
        spatialRoomSize = 35,
        spatialWidth = 45,
        spatialWarmth = 30,
        gamingMode = false,
        touchBundle = TouchControlBundle.PODCAST
    ),
    COMMUTE(
        displayName = "Commute",
        subtitle = "Max ANC • Balanced bass",
        listeningMode = ListeningMode.ANC,
        eqProfileId = "mood_chill",
        spatialEnabled = true,
        spatialRoomSize = 48,
        spatialWidth = 60,
        spatialWarmth = 40,
        gamingMode = false,
        touchBundle = TouchControlBundle.COMMUTE
    ),
    WORKOUT(
        displayName = "Workout",
        subtitle = "Transparency • Energetic punch",
        listeningMode = ListeningMode.TRANSPARENCY,
        eqProfileId = "mood_energetic",
        spatialEnabled = true,
        spatialRoomSize = 62,
        spatialWidth = 72,
        spatialWarmth = 45,
        gamingMode = false,
        touchBundle = TouchControlBundle.WORKOUT
    ),
    GAMING(
        displayName = "Gaming",
        subtitle = "Low latency • Wide stage",
        listeningMode = ListeningMode.NORMAL,
        eqProfileId = "mood_energetic",
        spatialEnabled = true,
        spatialRoomSize = 55,
        spatialWidth = 85,
        spatialWarmth = 25,
        gamingMode = true,
        touchBundle = TouchControlBundle.GAMING
    ),
    SLEEP(
        displayName = "Sleep",
        subtitle = "ANC • Calm warm treble roll-off",
        listeningMode = ListeningMode.ANC,
        eqProfileId = "mood_calm",
        spatialEnabled = false,
        spatialRoomSize = 30,
        spatialWidth = 40,
        spatialWarmth = 60,
        gamingMode = false,
        touchBundle = TouchControlBundle.PODCAST
    )
}

enum class SpatialRoomPreset(
    val displayName: String,
    val subtitle: String,
    val roomSize: Int,
    val stageWidth: Int,
    val warmth: Int
) {
    STUDIO_BOOTH("Studio Booth", "Tight, intimate studio close-field", 25, 45, 30),
    LIVE_CLUB("Live Club", "Warm mid-room acoustic energy", 58, 70, 52),
    CONCERT_HALL("Concert Hall", "Expansive stage & deep reverb", 90, 92, 65)
}
