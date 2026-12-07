package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.EarbudFinish
import com.example.ui.theme.LocalEclipseColors

@Composable
fun EclipseArtwork(
    modifier: Modifier = Modifier,
    height: Dp = 190.dp,
    finish: EarbudFinish = EarbudFinish.AUTO
) {
    val eclipseColors = LocalEclipseColors.current
    val isDark = eclipseColors.isDark

    val useObsidianAsset = when (finish) {
        EarbudFinish.AUTO -> isDark
        EarbudFinish.PEARL_WHITE -> false
        EarbudFinish.OBSIDIAN_BLACK -> true
    }

    val haloInner = if (isDark) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.20f)
    } else {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
    }
    val haloOuter = if (isDark) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(haloInner, haloOuter)
                )
            )
            .border(
                width = eclipseColors.cardBorderWidth,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                shape = RoundedCornerShape(22.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Crossfade(
            targetState = useObsidianAsset,
            animationSpec = tween(durationMillis = 260),
            label = "earbud_finish_crossfade"
        ) { showObsidian ->
            val drawableRes = if (showObsidian) R.drawable.img_eclipse_obsidian else R.drawable.eclipse_white_product
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = stringResource(id = R.string.cd_earbuds_illustration),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.10f)
                                )
                            )
                        )
                )
            }
        }
    }
}
