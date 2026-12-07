package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.BatteryState
import com.example.domain.ReportedValue
import com.example.ui.theme.LocalEclipseColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EarbudBatteryRow(
    batteryState: BatteryState,
    lowBatteryThreshold: Int = 20,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BatteryPill(
            label = "L",
            fullLabel = "Left earbud",
            reading = batteryState.left,
            lowBatteryThreshold = lowBatteryThreshold
        )
        BatteryPill(
            label = "R",
            fullLabel = "Right earbud",
            reading = batteryState.right,
            lowBatteryThreshold = lowBatteryThreshold
        )
        if (batteryState.case.isAvailable) {
            BatteryPill(
                label = "Case",
                fullLabel = "Charging case",
                reading = batteryState.case,
                lowBatteryThreshold = lowBatteryThreshold
            )
        }
    }
}

@Composable
private fun BatteryPill(
    label: String,
    fullLabel: String,
    reading: ReportedValue<Int>,
    lowBatteryThreshold: Int
) {
    val (text, color) = when (reading) {
        is ReportedValue.Available -> {
            val pct = reading.value
            val c = if (pct <= lowBatteryThreshold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
            "$pct%" to c
        }
        is ReportedValue.Unavailable -> {
            "--" to MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    val eclipseColors = LocalEclipseColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$fullLabel battery $text"
            }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.BatteryFull,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
