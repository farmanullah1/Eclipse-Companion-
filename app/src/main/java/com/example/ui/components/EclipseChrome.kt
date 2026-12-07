package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.AppError
import com.example.domain.AudioCodecInfo
import com.example.domain.ErrorSeverity
import com.example.domain.LinkStabilityStatus
import com.example.domain.SignalQualityBand
import com.example.domain.SignalQualityState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors

object EclipseSpacing {
    val ScreenHorizontal: Dp = 20.dp
    val TopBarTopPadding: Dp = 8.dp
    val TopBarBottomPadding: Dp = 12.dp
    val SectionGap: Dp = 16.dp
    val ElementGap: Dp = 12.dp
    val ChipGap: Dp = 8.dp
    val CardPadding: Dp = 16.dp
    val CardRadius: Dp = 16.dp
    val ControlRadius: Dp = 12.dp
    val BottomClearance: Dp = 28.dp
}

@Composable
fun EclipseTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backTestTag: String = "back_button",
    trailingIcon: ImageVector? = null,
    trailingContentDescription: String? = null,
    trailingTestTag: String = "top_bar_trailing_button",
    onTrailingClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = if (onBack != null) 8.dp else EclipseSpacing.ScreenHorizontal,
                end = if (trailingIcon != null || trailingContent != null) 8.dp else EclipseSpacing.ScreenHorizontal,
                top = EclipseSpacing.TopBarTopPadding,
                bottom = EclipseSpacing.TopBarBottomPadding
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBack()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(backTestTag)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (trailingContent != null) {
            trailingContent()
        } else if (trailingIcon != null && onTrailingClick != null) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTrailingClick()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(trailingTestTag)
            ) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = trailingContentDescription ?: title,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
fun EclipseInlineErrorBanner(
    error: AppError?,
    onRecoveryClick: (AppError) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalEclipseColors.current
    AnimatedVisibility(
        visible = error != null,
        enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
        exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(),
        modifier = modifier
    ) {
        if (error != null) {
            val containerColor = when (error.severity) {
                ErrorSeverity.ERROR -> MaterialTheme.colorScheme.errorContainer
                ErrorSeverity.WARNING -> ext.warningContainer
                ErrorSeverity.INFO -> MaterialTheme.colorScheme.secondaryContainer
            }
            val contentColor = when (error.severity) {
                ErrorSeverity.ERROR -> MaterialTheme.colorScheme.onErrorContainer
                ErrorSeverity.WARNING -> ext.onWarningContainer
                ErrorSeverity.INFO -> MaterialTheme.colorScheme.onSecondaryContainer
            }
            val borderColor = when (error.severity) {
                ErrorSeverity.ERROR -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                ErrorSeverity.WARNING -> ext.warningBorder
                ErrorSeverity.INFO -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
            }
            val icon = when (error.severity) {
                ErrorSeverity.ERROR -> Icons.Default.ErrorOutline
                ErrorSeverity.WARNING -> Icons.Default.WarningAmber
                ErrorSeverity.INFO -> Icons.Default.Info
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = EclipseSpacing.ElementGap)
                    .testTag("inline_error_banner"),
                shape = RoundedCornerShape(EclipseSpacing.CardRadius),
                color = containerColor,
                border = BorderStroke(ext.cardBorderWidth, borderColor)
            ) {
                Column(modifier = Modifier.padding(EclipseSpacing.CardPadding)) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = error.title,
                            tint = contentColor,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = error.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = contentColor
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = error.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.92f)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("inline_error_dismiss")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss alert",
                                tint = contentColor
                            )
                        }
                    }

                    if (!error.recoveryLabel.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { onRecoveryClick(error) },
                                colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("inline_error_recovery_btn")
                            ) {
                                Text(
                                    text = error.recoveryLabel,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EclipseSectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(bottom = 2.dp)
    )
}

@Composable
fun EclipseMinimalCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    contentColor: Color = Color.Unspecified,
    contentPadding: PaddingValues = PaddingValues(EclipseSpacing.CardPadding),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalEclipseColors.current
    val resolvedContentColor = contentColor.takeOrElse {
        when (containerColor) {
            ext.warningContainer -> ext.onWarningContainer
            ext.touchTileContainer -> MaterialTheme.colorScheme.onSurface
            ext.soundTileContainer -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.contentColorFor(containerColor).takeOrElse {
                MaterialTheme.colorScheme.onSurface
            }
        }
    }
    val shape = RoundedCornerShape(EclipseSpacing.CardRadius)
    val baseModifier = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(containerColor)
        .border(ext.cardBorderWidth, borderColor, shape)
        .let { m ->
            if (onClick != null) m.clickable(role = Role.Button, onClick = onClick) else m
        }
        .padding(contentPadding)

    CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
        Column(modifier = baseModifier, content = content)
    }
}

@Composable
fun EclipseFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    showCheckWhenSelected: Boolean = false,
    testTag: String? = null
) {
    val haptic = LocalHapticFeedback.current
    val ext = LocalEclipseColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "filter_chip_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "filter_chip_fg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "filter_chip_border"
    )

    val shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(bgColor)
            .border(ext.cardBorderWidth, borderColor, shape)
            .clickable(role = Role.Tab) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .semantics { this.selected = selected }
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (selected && showCheckWhenSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EclipseFilterBar(
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    content: @Composable () -> Unit
) {
    if (scrollable) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
        }
    } else {
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
            verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
        ) {
            content()
        }
    }
}

@Composable
fun EclipseSegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "segment"
) {
    val haptic = LocalHapticFeedback.current
    val ext = LocalEclipseColors.current
    val containerShape = RoundedCornerShape(14.dp)
    val itemShape = RoundedCornerShape(10.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(ext.cardBorderWidth, MaterialTheme.colorScheme.outline, containerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            val itemBg by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "seg_bg"
            )
            val itemFg by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "seg_fg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(itemShape)
                    .background(itemBg)
                    .clickable(role = Role.Tab) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(index)
                    }
                    .semantics { selected = isSelected }
                    .testTag("${testTagPrefix}_${index}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = itemFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

@Composable
fun EclipseScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backTestTag: String = "back_button",
    trailingIcon: ImageVector? = null,
    trailingContentDescription: String? = null,
    trailingTestTag: String = "top_bar_trailing_button",
    onTrailingClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    inlineError: AppError? = null,
    onErrorRecovery: (AppError) -> Unit = {},
    onErrorDismiss: () -> Unit = {},
    subHeaderContent: (@Composable () -> Unit)? = null,
    scrollable: Boolean = true,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        EclipseTopBar(
            title = title,
            subtitle = subtitle,
            onBack = onBack,
            backTestTag = backTestTag,
            trailingIcon = trailingIcon,
            trailingContentDescription = trailingContentDescription,
            trailingTestTag = trailingTestTag,
            onTrailingClick = onTrailingClick,
            trailingContent = trailingContent
        )

        if (subHeaderContent != null) {
            subHeaderContent()
            Spacer(modifier = Modifier.height(6.dp))
        }

        val bodyModifier = if (scrollable) {
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = EclipseSpacing.ScreenHorizontal)
        } else {
            Modifier
                .fillMaxSize()
                .padding(horizontal = EclipseSpacing.ScreenHorizontal)
        }

        Column(
            modifier = bodyModifier,
            verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
        ) {
            EclipseInlineErrorBanner(
                error = inlineError,
                onRecoveryClick = onErrorRecovery,
                onDismiss = onErrorDismiss
            )

            content()

            if (scrollable) {
                Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
            }
        }
    }
}

@Composable
fun eclipseOutlinedTextFieldColors(): TextFieldColors {
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTrailingIconColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = MaterialTheme.colorScheme.primary,
        errorTextColor = MaterialTheme.colorScheme.onSurface,
        errorBorderColor = MaterialTheme.colorScheme.error,
        errorLabelColor = MaterialTheme.colorScheme.error,
        errorSupportingTextColor = MaterialTheme.colorScheme.error
    )
}

@Composable
fun EclipseSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "search_field",
    clearTestTag: String = "clear_search_button"
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(clearTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = eclipseOutlinedTextFieldColors(),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
fun EclipseSignalMeter(
    signalQuality: SignalQualityState,
    modifier: Modifier = Modifier,
    showSummary: Boolean = false
) {
    val ext = LocalEclipseColors.current
    val accentColor = when (signalQuality.band) {
        SignalQualityBand.EXCELLENT -> MaterialTheme.colorScheme.tertiary
        SignalQualityBand.GOOD -> MaterialTheme.colorScheme.primary
        SignalQualityBand.FAIR -> ext.warningAccent
        SignalQualityBand.WEAK -> MaterialTheme.colorScheme.error
        SignalQualityBand.DEMO -> MaterialTheme.colorScheme.primary
        SignalQualityBand.UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val heights = listOf(6.dp, 9.dp, 12.dp, 15.dp)
            heights.forEachIndexed { index, barHeight ->
                val active = (index + 1) <= signalQuality.band.bars
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (active) accentColor
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        )
                )
            }
        }
        Column {
            val badgeLabel = if (signalQuality.rssiDbm != null) {
                "${signalQuality.band.label} (${signalQuality.rssiDbm} dBm)"
            } else {
                signalQuality.band.label
            }
            Text(
                text = badgeLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showSummary && signalQuality.summary.isNotBlank()) {
                Text(
                    text = signalQuality.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun EclipseStatusPill(
    text: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    icon: ImageVector? = null,
    mono: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalEclipseColors.current
    val pillBody: @Composable (Modifier) -> Unit = { bodyModifier ->
        Row(
            modifier = bodyModifier
                .clip(RoundedCornerShape(10.dp))
                .background(containerColor)
                .border(ext.cardBorderWidth, borderColor, RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = if (mono) {
                    MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                } else {
                    MaterialTheme.typography.labelSmall
                },
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (onClick != null) {
        Box(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            pillBody(Modifier)
        }
    } else {
        pillBody(modifier)
    }
}

@Composable
fun EclipseCodecBadge(
    codecInfo: AudioCodecInfo,
    stabilityStatus: LinkStabilityStatus? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val ext = LocalEclipseColors.current
    val accentColor = when (stabilityStatus) {
        LinkStabilityStatus.UNSTABLE -> MaterialTheme.colorScheme.error
        LinkStabilityStatus.FAIR -> ext.warningAccent
        LinkStabilityStatus.RECOVERING -> MaterialTheme.colorScheme.primary
        LinkStabilityStatus.STABLE -> MaterialTheme.colorScheme.tertiary
        LinkStabilityStatus.STANDBY, null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val label = buildString {
        append(codecInfo.formatSummary())
        if (stabilityStatus != null && stabilityStatus != LinkStabilityStatus.STANDBY) {
            append(" • ")
            append(stabilityStatus.label)
        }
    }
    EclipseStatusPill(
        text = label,
        accentColor = accentColor,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        mono = true,
        onClick = onClick,
        modifier = modifier
    )
}


