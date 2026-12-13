package dev.zlt.companion.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.zlt.companion.data.BatterySample
import dev.zlt.companion.data.RouterSettings
import dev.zlt.companion.ui.theme.DarkSurface
import dev.zlt.companion.ui.theme.DarkSurfaceBorder
import dev.zlt.companion.ui.theme.DarkSurfaceElevated
import dev.zlt.companion.ui.theme.NeonCyan
import dev.zlt.companion.ui.theme.NeonGreen
import dev.zlt.companion.ui.theme.NeonRed
import dev.zlt.companion.ui.theme.NeonYellow
import dev.zlt.companion.ui.theme.TextMuted
import dev.zlt.companion.ui.theme.TextPrimary
import dev.zlt.companion.ui.theme.TextSecondary
import java.text.DateFormat
import java.util.Date

@Composable
fun BatteryScreen(
    batteryBars: Int?,
    batteryPercent: Int?,
    isCharging: Boolean,
    batterySamples: List<BatterySample>,
    lastUpdatedEpochMs: Long?,
    isRefreshing: Boolean,
    lowBatteryAlertEnabled: Boolean,
    lowBatteryThreshold: Int,
    onRefresh: () -> Unit,
    onUpdateAlertSettings: (enabled: Boolean, threshold: Int) -> Unit,
    onTestNotification: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolvedBars = batteryBars ?: batteryPercent?.div(25)?.coerceIn(0, 4)
    val accentColor = batteryAccentColor(
        percent = batteryPercent,
        isCharging = isCharging,
        threshold = lowBatteryThreshold,
    )

    Surface(
        modifier = modifier.fillMaxSize(),
        color = Color.Black,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Battery & Power",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Text(
                        text = "ZTE U30S+ • Live power telemetry",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = NeonCyan,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh battery status",
                            tint = NeonCyan,
                        )
                    }
                }
            }

            // Hero Battery Gauge Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkSurfaceBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    BatteryBarsGauge(
                        bars = resolvedBars,
                        percent = batteryPercent,
                        isCharging = isCharging,
                        accentColor = accentColor,
                    )

                    val statusLabel = when {
                        resolvedBars == null && batteryPercent == null -> "Unavailable"
                        isCharging && (resolvedBars == 4 || (batteryPercent ?: 0) >= 99) -> "Fully Charged (USB)"
                        isCharging -> "Charging via USB"
                        (resolvedBars != null && resolvedBars == 0) || (batteryPercent ?: 100) <= 15 -> "Critical Battery"
                        (batteryPercent ?: 100) <= lowBatteryThreshold -> "Low Battery"
                        else -> "On Battery"
                    }

                    Surface(
                        color = accentColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (isCharging) Icons.Default.Bolt else Icons.Default.BatteryFull,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BatteryDetailRow(
                            label = "Power Source",
                            value = if (isCharging) "External USB / AC" else "Internal Battery",
                        )
                        BatteryDetailRow(
                            label = "Low Battery Alert",
                            value = if (lowBatteryAlertEnabled) {
                                "Armed at ≤ ${formatThresholdLabel(lowBatteryThreshold)}"
                            } else {
                                "Disabled"
                            },
                        )
                        if (lastUpdatedEpochMs != null) {
                            val formatted = DateFormat.getTimeInstance(DateFormat.MEDIUM)
                                .format(Date(lastUpdatedEpochMs))
                            BatteryDetailRow(
                                label = "Last Updated",
                                value = formatted,
                            )
                        }
                    }
                }
            }

            // Session History Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkSurfaceBorder),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timeline,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Session History",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                    }

                    if (batterySamples.size < 2) {
                        Text(
                            text = "Collecting battery samples during this session. Keep polling active to see the charge/drain curve.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        BatteryHistoryChart(
                            samples = batterySamples,
                            threshold = lowBatteryThreshold,
                            accentColor = accentColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp),
                        )
                        val minPct = batterySamples.minOf { it.percent }
                        val maxPct = batterySamples.maxOf { it.percent }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Min: $minPct%",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                fontFamily = FontFamily.Monospace,
                            )
                            Text(
                                text = "Samples: ${batterySamples.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextMuted,
                                fontFamily = FontFamily.Monospace,
                            )
                            Text(
                                text = "Max: $maxPct%",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }

            // Low Battery Monitoring Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkSurfaceBorder),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = if (lowBatteryAlertEnabled) NeonCyan else TextMuted,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = "Low Battery Notification",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "Alert when discharging at or below threshold",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                        Switch(
                            checked = lowBatteryAlertEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateAlertSettings(enabled, lowBatteryThreshold)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = NeonCyan,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = DarkSurfaceElevated,
                            ),
                        )
                    }

                    Text(
                        text = "Alert Threshold",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RouterSettings.LOW_BATTERY_THRESHOLD_CHOICES.forEach { choice ->
                            val selected = choice == lowBatteryThreshold
                            FilterChip(
                                selected = selected,
                                enabled = lowBatteryAlertEnabled,
                                onClick = { onUpdateAlertSettings(lowBatteryAlertEnabled, choice) },
                                label = {
                                    Text(
                                        text = formatThresholdLabel(choice),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = NeonCyan,
                                    containerColor = DarkSurfaceElevated,
                                    labelColor = TextSecondary,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = lowBatteryAlertEnabled,
                                    selected = selected,
                                    borderColor = DarkSurfaceBorder,
                                    selectedBorderColor = NeonCyan.copy(alpha = 0.6f),
                                ),
                            )
                        }
                    }

                    Text(
                        text = "Monitors continuously while the app is open and checks every 15 minutes in the background when enabled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )

                    OutlinedButton(
                        onClick = onTestNotification,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, DarkSurfaceBorder),
                    ) {
                        Text(
                            text = "Send Test Notification",
                            color = NeonCyan,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryBarsGauge(
    bars: Int?,
    percent: Int?,
    isCharging: Boolean,
    accentColor: Color,
) {
    val activeBars = (bars ?: 0).coerceIn(0, 4)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Horizontal 4-bar battery shell
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(204.dp)
                    .height(74.dp)
                    .border(
                        width = 2.5.dp,
                        color = if (bars != null) accentColor.copy(alpha = 0.7f) else DarkSurfaceBorder,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (index in 1..4) {
                        val filled = bars != null && index <= activeBars
                        val barColor = if (filled) accentColor else DarkSurfaceElevated
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(barColor, RoundedCornerShape(6.dp)),
                        )
                    }
                }
            }
            // Battery positive terminal nub
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .height(26.dp)
                    .background(
                        color = if (bars != null) accentColor.copy(alpha = 0.7f) else DarkSurfaceBorder,
                        shape = RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp),
                    ),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (bars != null) "$activeBars / 4 Bars" else "— / 4 Bars",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = TextPrimary,
            )
            if (percent != null) {
                Text(
                    text = if (isCharging) "~$percent% • CHARGING" else "~$percent% CAPACITY",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    letterSpacing = 1.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

private fun formatThresholdLabel(threshold: Int): String = when (threshold) {
    25 -> "1 Bar (≤25%)"
    50 -> "2 Bars (≤50%)"
    else -> "$threshold%"
}

@Composable
private fun BatteryHistoryChart(
    samples: List<BatterySample>,
    threshold: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padTop = 8.dp.toPx()
        val padBottom = 8.dp.toPx()
        val usableH = (h - padTop - padBottom).coerceAtLeast(1f)

        // Threshold dashed line
        val thresholdY = padTop + usableH * (1f - (threshold.coerceIn(0, 100) / 100f))
        drawLine(
            color = NeonRed.copy(alpha = 0.55f),
            start = Offset(0f, thresholdY),
            end = Offset(w, thresholdY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
        )

        if (samples.size < 2) return@Canvas

        val linePath = Path()
        val fillPath = Path()
        val stepX = w / (samples.size - 1).toFloat()

        samples.forEachIndexed { idx, sample ->
            val x = idx * stepX
            val y = padTop + usableH * (1f - (sample.percent.coerceIn(0, 100) / 100f))
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (idx == samples.lastIndex) {
                fillPath.lineTo(x, h)
                fillPath.close()
            }
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.28f), Color.Transparent),
                startY = 0f,
                endY = h,
            ),
        )
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun BatteryDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            color = TextPrimary,
        )
    }
}

internal fun batteryAccentColor(
    percent: Int?,
    isCharging: Boolean,
    threshold: Int,
): Color = when {
    percent == null -> TextMuted
    isCharging -> NeonCyan
    percent <= 15 -> NeonRed
    percent <= threshold -> NeonYellow
    else -> NeonGreen
}
