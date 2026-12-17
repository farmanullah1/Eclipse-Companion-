package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseStudioBanner
import com.example.viewmodel.MainViewModel

private enum class TipCategory(val label: String) {
    ALL("All"),
    AUDIO("Fit & Sound"),
    SAFETY("Safety"),
    POWER("Battery & Care")
}

private data class TipEntry(
    val badge: String,
    val title: String,
    val content: String,
    val category: TipCategory
)

@Composable
fun TipsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    var selectedCategory by rememberSaveable { mutableStateOf(TipCategory.ALL) }

    val fitTitle = stringResource(R.string.tips_fit_title)
    val fitBody = stringResource(R.string.tips_fit_body)
    val safeTitle = stringResource(R.string.tips_safe_title)
    val safeBody = stringResource(R.string.tips_safe_body)
    val streetTitle = stringResource(R.string.tips_street_title)
    val streetBody = stringResource(R.string.tips_street_body)
    val careTitle = stringResource(R.string.tips_care_title)
    val careBody = stringResource(R.string.tips_care_body)
    val batteryTitle = stringResource(R.string.tips_battery_title)
    val batteryBody = stringResource(R.string.tips_battery_body)
    val pairingTitle = stringResource(R.string.tips_pairing_title)
    val pairingBody = stringResource(R.string.tips_pairing_body)

    val tips = remember(
        fitTitle, fitBody, safeTitle, safeBody, streetTitle, streetBody,
        careTitle, careBody, batteryTitle, batteryBody, pairingTitle, pairingBody
    ) {
        listOf(
            TipEntry("FIT & BASS", fitTitle, fitBody, TipCategory.AUDIO),
            TipEntry("SAFETY", safeTitle, safeBody, TipCategory.SAFETY),
            TipEntry("OUTDOORS", streetTitle, streetBody, TipCategory.SAFETY),
            TipEntry("CARE", careTitle, careBody, TipCategory.POWER),
            TipEntry("BATTERY", batteryTitle, batteryBody, TipCategory.POWER),
            TipEntry("CONNECT", pairingTitle, pairingBody, TipCategory.AUDIO)
        )
    }

    val filteredTips = remember(tips, selectedCategory) {
        if (selectedCategory == TipCategory.ALL) tips
        else tips.filter { it.category == selectedCategory }
    }

    EclipseScreenScaffold(
        title = stringResource(R.string.title_tips),
        onBack = null,
        modifier = modifier.testTag("tips_screen")
    ) {
        EclipseFilterBar(scrollable = true) {
            TipCategory.entries.forEach { cat ->
                EclipseFilterChip(
                    label = cat.label,
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    showCheckWhenSelected = true,
                    testTag = "tips_filter_${cat.name.lowercase()}"
                )
            }
        }

        EclipseStudioBanner(
            drawableRes = R.drawable.img_tips_banner_1797419457252,
            contentDescription = stringResource(R.string.cd_tips_banner),
            height = 136.dp,
            badgeText = "CARE & ACOUSTICS",
            captionText = "Fit, Battery Longevity & Safe Listening",
            modifier = Modifier.testTag("tips_editorial_banner")
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 600.dp

            if (isWide) {
                val left = filteredTips.filterIndexed { idx, _ -> idx % 2 == 0 }
                val right = filteredTips.filterIndexed { idx, _ -> idx % 2 == 1 }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)
                    ) {
                        left.forEach { TipCard(it) }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)
                    ) {
                        right.forEach { TipCard(it) }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)) {
                    filteredTips.forEach { TipCard(it) }
                }
            }
        }
    }
}

@Composable
private fun TipCard(tip: TipEntry) {
    EclipseMinimalCard {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = tip.badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = tip.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = tip.content,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
