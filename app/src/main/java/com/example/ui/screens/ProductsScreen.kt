package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseStudioBanner
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.MainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val eclipseColors = LocalEclipseColors.current
    val specChips = listOf(
        "BT 5.3",
        "ANC -30 dB",
        "10 mm Drivers",
        "4-Mic ENC",
        "60 / 700 mAh",
        "USB-C"
    )

    val cards = listOf(
        stringResource(R.string.products_summary_title) to stringResource(R.string.products_summary_body),
        stringResource(R.string.products_power_title) to stringResource(R.string.products_power_body),
        stringResource(R.string.products_modes_title) to stringResource(R.string.products_modes_body),
        "Care & Warranty Notes" to "Keep earbuds and gold charging contacts clean using a dry cloth. Check the printed leaflet inside your retail box for local warranty coverage."
    )

    EclipseScreenScaffold(
        title = stringResource(R.string.title_products),
        onBack = null,
        modifier = modifier.testTag("products_screen")
    ) {
        EclipseStudioBanner(
            drawableRes = R.drawable.img_products_showcase_1797419455199,
            contentDescription = stringResource(R.string.cd_products_showcase),
            height = 168.dp,
            badgeText = "MODEL R-7065",
            captionText = "10 mm Titanium Drivers • Hybrid -30 dB ANC",
            modifier = Modifier.testTag("products_showcase_banner")
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
            verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
        ) {
            specChips.forEach { badge ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(EclipseSpacing.ControlRadius))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(EclipseSpacing.ControlRadius))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 600.dp

            if (isWide) {
                val left = cards.filterIndexed { idx, _ -> idx % 2 == 0 }
                val right = cards.filterIndexed { idx, _ -> idx % 2 == 1 }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)
                    ) {
                        left.forEach { (title, body) -> ProductCard(title = title, body = body) }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)
                    ) {
                        right.forEach { (title, body) -> ProductCard(title = title, body = body) }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)) {
                    cards.forEach { (title, body) ->
                        ProductCard(title = title, body = body)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductCard(
    title: String,
    body: String
) {
    EclipseMinimalCard {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
