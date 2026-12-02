package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.FontScalePreference

fun isWithinDarkSchedule(currentHour: Int, startHour: Int, endHour: Int): Boolean {
    val h = currentHour.coerceIn(0, 23)
    val start = startHour.coerceIn(0, 23)
    val end = endHour.coerceIn(0, 23)
    return if (start == end) {
        false
    } else if (start < end) {
        h in start until end
    } else {
        h >= start || h < end
    }
}

enum class AppearanceMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class EarbudFinish(val label: String, val subtitle: String) {
    AUTO("Match Theme", "Pearl White in Light • Obsidian in Dark"),
    PEARL_WHITE("Pearl White", "Snow white shell with gold trim"),
    OBSIDIAN_BLACK("Obsidian Black", "Matte charcoal shell with brass trim")
}

enum class AppThemeOption(
    val displayName: String,
    val description: String,
    val primaryPreviewColor: Color,
    val secondaryPreviewColor: Color,
    val lightPreviewColor: Color,
    val darkPreviewColor: Color
) {
    OBSIDIAN(
        displayName = "Obsidian Eclipse",
        description = "Crisp alabaster or deep obsidian with royal indigo accents",
        primaryPreviewColor = Color(0xFF5D5FEF),
        secondaryPreviewColor = Color(0xFF818CF8),
        lightPreviewColor = Color(0xFFF7F7F4),
        darkPreviewColor = Color(0xFF121314)
    ),
    CYBERPUNK(
        displayName = "Cyberpunk Neon",
        description = "Arctic cyan or deep void with electric magenta accents",
        primaryPreviewColor = Color(0xFF00F0FF),
        secondaryPreviewColor = Color(0xFFFF0055),
        lightPreviewColor = Color(0xFFF2F7FA),
        darkPreviewColor = Color(0xFF090A0F)
    ),
    STUDIO_GOLD(
        displayName = "Studio Gold",
        description = "Warm parchment or analog charcoal with acoustic brass accents",
        primaryPreviewColor = Color(0xFFE5B869),
        secondaryPreviewColor = Color(0xFFD4A350),
        lightPreviewColor = Color(0xFFFBF8F3),
        darkPreviewColor = Color(0xFF141312)
    )
}

@Immutable
data class EclipseExtendedColors(
    val isDark: Boolean,
    val isAmoled: Boolean = false,
    val isHighContrast: Boolean = false,
    val cardBorderWidth: Dp = 1.dp,
    val warningContainer: Color,
    val warningBorder: Color,
    val onWarningContainer: Color,
    val warningAccent: Color,
    val touchTileContainer: Color,
    val touchTileBorder: Color,
    val touchTileAccent: Color,
    val soundTileContainer: Color,
    val soundTileBorder: Color,
    val soundTileAccent: Color,
    val codeSurface: Color,
    val onCodeSurface: Color
)

val LocalEclipseColors = staticCompositionLocalOf {
    EclipseExtendedColors(
        isDark = true,
        isAmoled = false,
        warningContainer = DarkWarningContainer,
        warningBorder = DarkWarningBorder,
        onWarningContainer = DarkOnWarningContainer,
        warningAccent = DarkWarningBorder,
        touchTileContainer = Color(0xFF3A2830),
        touchTileBorder = Color(0xFF52333E),
        touchTileAccent = Color(0xFFF28CA5),
        soundTileContainer = Color(0xFF2B2B4D),
        soundTileBorder = Color(0xFF3B3B66),
        soundTileAccent = Color(0xFF818CF8),
        codeSurface = Color(0xFF0D0E10),
        onCodeSurface = Color(0xFFB0B3BA)
    )
}

private val ObsidianDarkColorScheme = darkColorScheme(
    primary = DarkAccentLight,
    onPrimary = Color(0xFF0E1025),
    primaryContainer = Color(0xFF2B2D66),
    onPrimaryContainer = Color(0xFFECEDFF),
    secondary = DarkAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF262947),
    onSecondaryContainer = Color(0xFFEAECFF),
    tertiary = DarkSuccess,
    onTertiary = Color(0xFF06291A),
    tertiaryContainer = Color(0xFF153D2C),
    onTertiaryContainer = Color(0xFFCFF9E4),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurfaceCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = Color(0xFF24262B),
    onSurfaceVariant = Color(0xFFBDC0C7),
    surfaceContainerLowest = Color(0xFF0D0E10),
    surfaceContainerLow = Color(0xFF17181B),
    surfaceContainer = Color(0xFF1E2024),
    surfaceContainerHigh = Color(0xFF26282E),
    surfaceContainerHighest = Color(0xFF2F3239),
    outline = Color(0xFF3A3E48),
    outlineVariant = Color(0xFF2B2E36),
    error = DarkError,
    onError = Color(0xFF3E0A0A),
    errorContainer = Color(0xFF471E22),
    onErrorContainer = Color(0xFFFFE2DF)
)

private val ObsidianLightColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = Color.White,
    primaryContainer = LightAccentContainer,
    onPrimaryContainer = Color(0xFF161868),
    secondary = Color(0xFF5254E8),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9E9FF),
    onSecondaryContainer = Color(0xFF1D1F6E),
    tertiary = LightSuccess,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5F3E3),
    onTertiaryContainer = Color(0xFF093622),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceSecondary,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F6F1),
    surfaceContainer = Color(0xFFEEEFE9),
    surfaceContainerHigh = Color(0xFFE7E9E1),
    surfaceContainerHighest = Color(0xFFDFE1D8),
    outline = LightOutline,
    outlineVariant = Color(0xFFD6D8CF),
    error = LightError,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val CyberpunkDarkColorScheme = darkColorScheme(
    primary = Color(0xFF00F0FF),
    onPrimary = Color(0xFF041C21),
    primaryContainer = Color(0xFF004F59),
    onPrimaryContainer = Color(0xFFC9FAFF),
    secondary = Color(0xFFFF0055),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF560D2A),
    onSecondaryContainer = Color(0xFFFFE1E8),
    tertiary = Color(0xFF00FF9D),
    onTertiary = Color(0xFF002916),
    tertiaryContainer = Color(0xFF0B422B),
    onTertiaryContainer = Color(0xFFC2FFE6),
    background = Color(0xFF090A0F),
    onBackground = Color(0xFFF3F8FF),
    surface = Color(0xFF12141F),
    onSurface = Color(0xFFF3F8FF),
    surfaceVariant = Color(0xFF1D2132),
    onSurfaceVariant = Color(0xFFBCC7FF),
    surfaceContainerLowest = Color(0xFF07080C),
    surfaceContainerLow = Color(0xFF10121B),
    surfaceContainer = Color(0xFF161926),
    surfaceContainerHigh = Color(0xFF1F2334),
    surfaceContainerHighest = Color(0xFF282D42),
    outline = Color(0xFF394060),
    outlineVariant = Color(0xFF272C42),
    error = Color(0xFFFF5C85),
    onError = Color(0xFF33000E),
    errorContainer = Color(0xFF4F1228),
    onErrorContainer = Color(0xFFFFE2E8)
)

private val CyberpunkLightColorScheme = lightColorScheme(
    primary = Color(0xFF006D7E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCBF6FF),
    onPrimaryContainer = Color(0xFF002026),
    secondary = Color(0xFFC60047),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E1),
    onSecondaryContainer = Color(0xFF3F0013),
    tertiary = Color(0xFF006B46),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC1FCE0),
    onTertiaryContainer = Color(0xFF002114),
    background = Color(0xFFEAF2F6),
    onBackground = Color(0xFF0E1720),
    surface = Color(0xFFF6FAFD),
    onSurface = Color(0xFF0E1720),
    surfaceVariant = Color(0xFFDCE9F2),
    onSurfaceVariant = Color(0xFF3A4C5B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F6FA),
    surfaceContainer = Color(0xFFE6EFF5),
    surfaceContainerHigh = Color(0xFFDCE7EE),
    surfaceContainerHighest = Color(0xFFD2DFE8),
    outline = Color(0xFFB0C6D4),
    outlineVariant = Color(0xFFC7D8E2),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val StudioGoldDarkColorScheme = darkColorScheme(
    primary = Color(0xFFE5B869),
    onPrimary = Color(0xFF261900),
    primaryContainer = Color(0xFF573E12),
    onPrimaryContainer = Color(0xFFFFE9C4),
    secondary = Color(0xFFD4A350),
    onSecondary = Color(0xFF1C1408),
    secondaryContainer = Color(0xFF3C2D17),
    onSecondaryContainer = Color(0xFFFFE5BA),
    tertiary = Color(0xFF9AC982),
    onTertiary = Color(0xFF12280B),
    tertiaryContainer = Color(0xFF26401D),
    onTertiaryContainer = Color(0xFFD8F9C8),
    background = Color(0xFF141312),
    onBackground = Color(0xFFF7F2EA),
    surface = Color(0xFF1E1B18),
    onSurface = Color(0xFFF7F2EA),
    surfaceVariant = Color(0xFF2A2622),
    onSurfaceVariant = Color(0xFFD3CAC0),
    surfaceContainerLowest = Color(0xFF0E0D0C),
    surfaceContainerLow = Color(0xFF191715),
    surfaceContainer = Color(0xFF221E1B),
    surfaceContainerHigh = Color(0xFF2B2722),
    surfaceContainerHighest = Color(0xFF35302B),
    outline = Color(0xFF4B443D),
    outlineVariant = Color(0xFF38322D),
    error = Color(0xFFF2A09A),
    onError = Color(0xFF3C0A0A),
    errorContainer = Color(0xFF4C2220),
    onErrorContainer = Color(0xFFFFE2DF)
)

private val StudioGoldLightColorScheme = lightColorScheme(
    primary = Color(0xFF8B5D12),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4BA),
    onPrimaryContainer = Color(0xFF2B1900),
    secondary = Color(0xFF9A6818),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF8E8CF),
    onSecondaryContainer = Color(0xFF2F1D00),
    tertiary = Color(0xFF386A31),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCEF2C2),
    onTertiaryContainer = Color(0xFF0A2106),
    background = Color(0xFFF3EDE3),
    onBackground = Color(0xFF1D1812),
    surface = Color(0xFFFCF9F3),
    onSurface = Color(0xFF1D1812),
    surfaceVariant = Color(0xFFEAE0D1),
    onSurfaceVariant = Color(0xFF564D42),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F4EC),
    surfaceContainer = Color(0xFFF0E9DD),
    surfaceContainerHigh = Color(0xFFE8DFD0),
    surfaceContainerHighest = Color(0xFFE0D6C4),
    outline = Color(0xFFCBBBA4),
    outlineVariant = Color(0xFFDDD1BE),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val animSpec = tween<Color>(durationMillis = 220)
    val primary by animateColorAsState(target.primary, animSpec, label = "cs_primary")
    val onPrimary by animateColorAsState(target.onPrimary, animSpec, label = "cs_onPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, animSpec, label = "cs_primaryContainer")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, animSpec, label = "cs_onPrimaryContainer")
    val secondary by animateColorAsState(target.secondary, animSpec, label = "cs_secondary")
    val onSecondary by animateColorAsState(target.onSecondary, animSpec, label = "cs_onSecondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, animSpec, label = "cs_secondaryContainer")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, animSpec, label = "cs_onSecondaryContainer")
    val tertiary by animateColorAsState(target.tertiary, animSpec, label = "cs_tertiary")
    val onTertiary by animateColorAsState(target.onTertiary, animSpec, label = "cs_onTertiary")
    val tertiaryContainer by animateColorAsState(target.tertiaryContainer, animSpec, label = "cs_tertiaryContainer")
    val onTertiaryContainer by animateColorAsState(target.onTertiaryContainer, animSpec, label = "cs_onTertiaryContainer")
    val background by animateColorAsState(target.background, animSpec, label = "cs_background")
    val onBackground by animateColorAsState(target.onBackground, animSpec, label = "cs_onBackground")
    val surface by animateColorAsState(target.surface, animSpec, label = "cs_surface")
    val onSurface by animateColorAsState(target.onSurface, animSpec, label = "cs_onSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, animSpec, label = "cs_surfaceVariant")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, animSpec, label = "cs_onSurfaceVariant")
    val surfaceContainerLowest by animateColorAsState(target.surfaceContainerLowest, animSpec, label = "cs_sc_lowest")
    val surfaceContainerLow by animateColorAsState(target.surfaceContainerLow, animSpec, label = "cs_sc_low")
    val surfaceContainer by animateColorAsState(target.surfaceContainer, animSpec, label = "cs_sc")
    val surfaceContainerHigh by animateColorAsState(target.surfaceContainerHigh, animSpec, label = "cs_sc_high")
    val surfaceContainerHighest by animateColorAsState(target.surfaceContainerHighest, animSpec, label = "cs_sc_highest")
    val outline by animateColorAsState(target.outline, animSpec, label = "cs_outline")
    val outlineVariant by animateColorAsState(target.outlineVariant, animSpec, label = "cs_outline_var")
    val error by animateColorAsState(target.error, animSpec, label = "cs_error")
    val onError by animateColorAsState(target.onError, animSpec, label = "cs_onError")
    val errorContainer by animateColorAsState(target.errorContainer, animSpec, label = "cs_errorContainer")
    val onErrorContainer by animateColorAsState(target.onErrorContainer, animSpec, label = "cs_onErrorContainer")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outline = outline,
        outlineVariant = outlineVariant,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer
    )
}

@Composable
fun MyApplicationTheme(
    appTheme: AppThemeOption = AppThemeOption.OBSIDIAN,
    darkTheme: Boolean = true,
    amoledDark: Boolean = false,
    dynamicColor: Boolean = false,
    highContrast: Boolean = false,
    fontScale: FontScalePreference = FontScalePreference.STANDARD,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        when (appTheme) {
            AppThemeOption.OBSIDIAN -> if (darkTheme) ObsidianDarkColorScheme else ObsidianLightColorScheme
            AppThemeOption.CYBERPUNK -> if (darkTheme) CyberpunkDarkColorScheme else CyberpunkLightColorScheme
            AppThemeOption.STUDIO_GOLD -> if (darkTheme) StudioGoldDarkColorScheme else StudioGoldLightColorScheme
        }
    }

    val isPureAmoled = darkTheme && amoledDark
    val surfaceAdjustedScheme = if (isPureAmoled) {
        baseScheme.copy(
            background = Color.Black,
            surface = Color(0xFF0A0B0D),
            surfaceVariant = Color(0xFF16181D),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF08090B),
            surfaceContainer = Color(0xFF0E1014),
            surfaceContainerHigh = Color(0xFF15171C),
            surfaceContainerHighest = Color(0xFF1C1F26),
            outline = Color(0xFF2D313B),
            outlineVariant = Color(0xFF20232B)
        )
    } else {
        baseScheme
    }

    val targetScheme = if (highContrast) {
        surfaceAdjustedScheme.copy(
            onBackground = if (darkTheme) Color.White else Color.Black,
            onSurface = if (darkTheme) Color.White else Color.Black,
            onSurfaceVariant = lerp(surfaceAdjustedScheme.onSurfaceVariant, if (darkTheme) Color.White else Color.Black, 0.45f),
            outline = lerp(surfaceAdjustedScheme.outline, if (darkTheme) Color.White else Color.Black, 0.42f)
        )
    } else {
        surfaceAdjustedScheme
    }

    val animatedScheme = animateColorScheme(targetScheme)
    val borderWidth = if (highContrast) 1.5.dp else 1.dp

    val extendedColors = if (darkTheme) {
        EclipseExtendedColors(
            isDark = true,
            isAmoled = isPureAmoled,
            isHighContrast = highContrast,
            cardBorderWidth = borderWidth,
            warningContainer = if (isPureAmoled) Color(0xFF1F180B) else DarkWarningContainer,
            warningBorder = DarkWarningBorder,
            onWarningContainer = DarkOnWarningContainer,
            warningAccent = DarkWarningBorder,
            touchTileContainer = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                animatedScheme.tertiaryContainer.copy(alpha = if (isPureAmoled) 0.55f else 0.72f)
            } else {
                when (appTheme) {
                    AppThemeOption.CYBERPUNK -> if (isPureAmoled) Color(0xFF210918) else Color(0xFF331126)
                    AppThemeOption.STUDIO_GOLD -> if (isPureAmoled) Color(0xFF1D1612) else Color(0xFF2B221D)
                    AppThemeOption.OBSIDIAN -> if (isPureAmoled) Color(0xFF24171D) else Color(0xFF3A2830)
                }
            },
            touchTileBorder = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                animatedScheme.tertiary.copy(alpha = 0.45f)
            } else {
                when (appTheme) {
                    AppThemeOption.CYBERPUNK -> Color(0xFF701E4D)
                    AppThemeOption.STUDIO_GOLD -> Color(0xFF4F3E34)
                    AppThemeOption.OBSIDIAN -> Color(0xFF52333E)
                }
            },
            touchTileAccent = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                animatedScheme.tertiary
            } else {
                when (appTheme) {
                    AppThemeOption.CYBERPUNK -> Color(0xFFFF4D8D)
                    AppThemeOption.STUDIO_GOLD -> Color(0xFFE5A482)
                    AppThemeOption.OBSIDIAN -> Color(0xFFF28CA5)
                }
            },
            soundTileContainer = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                animatedScheme.secondaryContainer.copy(alpha = if (isPureAmoled) 0.55f else 0.72f)
            } else {
                when (appTheme) {
                    AppThemeOption.CYBERPUNK -> if (isPureAmoled) Color(0xFF071B24) else Color(0xFF0E2936)
                    AppThemeOption.STUDIO_GOLD -> if (isPureAmoled) Color(0xFF1B170F) else Color(0xFF282319)
                    AppThemeOption.OBSIDIAN -> if (isPureAmoled) Color(0xFF18182E) else Color(0xFF2B2B4D)
                }
            },
            soundTileBorder = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                animatedScheme.primary.copy(alpha = 0.45f)
            } else {
                when (appTheme) {
                    AppThemeOption.CYBERPUNK -> Color(0xFF19536B)
                    AppThemeOption.STUDIO_GOLD -> Color(0xFF4D4029)
                    AppThemeOption.OBSIDIAN -> Color(0xFF3B3B66)
                }
            },
            soundTileAccent = animatedScheme.primary,
            codeSurface = if (isPureAmoled) Color(0xFF050506) else Color(0xFF0D0E10),
            onCodeSurface = Color(0xFFB8BCC4)
        )
    } else {
        EclipseExtendedColors(
            isDark = false,
            isAmoled = false,
            isHighContrast = highContrast,
            cardBorderWidth = borderWidth,
            warningContainer = LightWarningContainer,
            warningBorder = LightWarningBorder,
            onWarningContainer = LightOnWarningContainer,
            warningAccent = LightWarning,
            touchTileContainer = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                animatedScheme.tertiaryContainer
            } else {
                when (appTheme) {
                    AppThemeOption.CYBERPUNK -> Color(0xFFFFEAF1)
                    AppThemeOption.STUDIO_GOLD -> Color(0xFFF9ECE2)
                    AppThemeOption.OBSIDIAN -> Color(0xFFFCEDF1)
                }
            },
            touchTileBorder = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                animatedScheme.tertiary.copy(alpha = 0.35f)
            } else {
                when (appTheme) {
                    AppThemeOption.CYBERPUNK -> Color(0xFFF2B6CA)
                    AppThemeOption.STUDIO_GOLD -> Color(0xFFE7CEBC)
                    AppThemeOption.OBSIDIAN -> Color(0xFFE8C4CF)
                }
            },
            touchTileAccent = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                animatedScheme.tertiary
            } else {
                when (appTheme) {
                    AppThemeOption.CYBERPUNK -> Color(0xFFC60047)
                    AppThemeOption.STUDIO_GOLD -> Color(0xFF9C512D)
                    AppThemeOption.OBSIDIAN -> Color(0xFFB03457)
                }
            },
            soundTileContainer = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                animatedScheme.secondaryContainer
            } else {
                when (appTheme) {
                    AppThemeOption.CYBERPUNK -> Color(0xFFE5F6FA)
                    AppThemeOption.STUDIO_GOLD -> Color(0xFFF8F0DF)
                    AppThemeOption.OBSIDIAN -> Color(0xFFECECFE)
                }
            },
            soundTileBorder = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                animatedScheme.primary.copy(alpha = 0.35f)
            } else {
                when (appTheme) {
                    AppThemeOption.CYBERPUNK -> Color(0xFFB2DFEA)
                    AppThemeOption.STUDIO_GOLD -> Color(0xFFE4D1AD)
                    AppThemeOption.OBSIDIAN -> Color(0xFFC7C8F9)
                }
            },
            soundTileAccent = animatedScheme.primary,
            codeSurface = Color(0xFFF0F1EC),
            onCodeSurface = Color(0xFF1E222A)
        )
    }

    CompositionLocalProvider(LocalEclipseColors provides extendedColors) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = buildTypography(fontScale),
            content = content
        )
    }
}
