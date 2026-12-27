package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MapPerformanceStat
import com.example.data.RankBucketStat
import com.example.data.ScrimLobby
import com.example.data.ScrimMatch
import com.example.ui.theme.PerfHigh
import com.example.ui.theme.PodiumBronze
import com.example.ui.theme.PodiumEmeraldBonus
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.PodiumSilver
import java.util.Locale

@Composable
fun InteractiveTrendLineChart(
    matchPoints: List<Pair<ScrimLobby, ScrimMatch>>,
    modifier: Modifier = Modifier
) {
    if (matchPoints.isEmpty()) return
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    var showTotal by remember { mutableStateOf(true) }
    var showKills by remember { mutableStateOf(true) }
    var selectedIndex by remember(matchPoints.size) { mutableStateOf(matchPoints.lastIndex) }

    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
        label = "trend_anim"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Performance Trend", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tap or drag across chart to inspect",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // Clickable legend toggles
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = showTotal,
                    onClick = { showTotal = !showTotal },
                    label = { Text("Total Pts") },
                    leadingIcon = {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(primary))
                    }
                )
                FilterChip(
                    selected = showKills,
                    onClick = { showKills = !showKills },
                    label = { Text("Kills") },
                    leadingIcon = {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(secondary))
                    }
                )
            }

            // Floating live tooltip strip
            val activePair = matchPoints.getOrNull(selectedIndex.coerceIn(0, matchPoints.lastIndex))
            if (activePair != null) {
                val (lobby, m) = activePair
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "M${m.matchNumber} • ${m.mapName} • #${m.rank}${if (m.rank == 1) " Booyah!" else ""}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                            )
                            Text(
                                "${lobby.lobbyName} • ${lobby.teamName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "${m.totalPoints} pts",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = primary
                            )
                            Text(
                                "${m.kills}K • ${m.placementPoints}P",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = secondary
                            )
                        }
                    }
                }
            }

            val maxVal = (matchPoints.maxOfOrNull { maxOf(it.second.totalPoints, it.second.kills) } ?: 10)
                .coerceAtLeast(10).toFloat()

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .pointerInput(matchPoints) {
                        detectTapGestures { pos ->
                            val step = size.width.toFloat() / matchPoints.size.coerceAtLeast(1)
                            selectedIndex = (pos.x / step).toInt().coerceIn(0, matchPoints.lastIndex)
                        }
                    }
                    .pointerInput(matchPoints) {
                        detectHorizontalDragGestures { change, _ ->
                            val step = size.width.toFloat() / matchPoints.size.coerceAtLeast(1)
                            selectedIndex = (change.position.x / step).toInt().coerceIn(0, matchPoints.lastIndex)
                        }
                    }
            ) {
                val padTop = 14.dp.toPx()
                val padBottom = 14.dp.toPx()
                val chartH = size.height - padTop - padBottom
                val count = matchPoints.size
                val stepX = if (count <= 1) 0f else (size.width - 16.dp.toPx()) / (count - 1)
                val startX = if (count <= 1) size.width / 2f else 8.dp.toPx()

                // Horizontal grid lines
                for (i in 0..3) {
                    val y = padTop + chartH * (i / 3f)
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }

                // Vertical crosshair on selected point
                val selX = startX + selectedIndex.coerceIn(0, count - 1) * stepX
                drawLine(
                    color = primary.copy(alpha = 0.4f),
                    start = Offset(selX, padTop),
                    end = Offset(selX, padTop + chartH),
                    strokeWidth = 1.5.dp.toPx()
                )

                if (showTotal) {
                    val linePath = Path()
                    val areaPath = Path()
                    matchPoints.forEachIndexed { idx, (_, m) ->
                        val x = startX + idx * stepX
                        val norm = (m.totalPoints / maxVal) * progress
                        val y = padTop + chartH * (1f - norm)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            areaPath.moveTo(x, padTop + chartH)
                            areaPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            areaPath.lineTo(x, y)
                        }
                    }
                    val lastX = startX + (count - 1) * stepX
                    areaPath.lineTo(lastX, padTop + chartH)
                    areaPath.close()

                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(primary.copy(alpha = 0.25f), Color.Transparent),
                            startY = padTop,
                            endY = padTop + chartH
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = primary,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    matchPoints.forEachIndexed { idx, (_, m) ->
                        val x = startX + idx * stepX
                        val y = padTop + chartH * (1f - (m.totalPoints / maxVal) * progress)
                        drawCircle(
                            color = if (idx == selectedIndex) primary else primary.copy(alpha = 0.85f),
                            radius = if (idx == selectedIndex) 6.dp.toPx() else 3.2.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }

                if (showKills) {
                    val killPath = Path()
                    matchPoints.forEachIndexed { idx, (_, m) ->
                        val x = startX + idx * stepX
                        val y = padTop + chartH * (1f - (m.kills / maxVal) * progress)
                        if (idx == 0) killPath.moveTo(x, y) else killPath.lineTo(x, y)
                    }
                    drawPath(
                        path = killPath,
                        color = secondary,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

@Composable
fun StackedPointsBarChart(
    matchPoints: List<Pair<ScrimLobby, ScrimMatch>>,
    modifier: Modifier = Modifier
) {
    val recent = matchPoints.takeLast(12)
    if (recent.isEmpty()) return
    val placeColor = MaterialTheme.colorScheme.secondary
    val killColor = MaterialTheme.colorScheme.primary
    var selectedIdx by remember(recent.size) { mutableStateOf(recent.lastIndex) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Placement vs Kill Points", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot("Place", placeColor)
                    LegendDot("Kills", killColor)
                }
            }
            recent.getOrNull(selectedIdx)?.let { (_, m) ->
                Text(
                    "M${m.matchNumber} (${m.mapName}): ${m.placementPoints} placement + ${m.killPoints} kill = ${m.totalPoints} pts",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val maxPts = (recent.maxOfOrNull { it.second.totalPoints } ?: 10).coerceAtLeast(10).toFloat()
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .pointerInput(recent) {
                        detectTapGestures { pos ->
                            val slotW = size.width.toFloat() / recent.size
                            selectedIdx = (pos.x / slotW).toInt().coerceIn(0, recent.lastIndex)
                        }
                    }
            ) {
                val slotW = size.width / recent.size
                val barW = (slotW * 0.56f).coerceAtMost(28.dp.toPx())
                val maxH = size.height - 16.dp.toPx()
                recent.forEachIndexed { idx, (_, m) ->
                    val cx = idx * slotW + (slotW - barW) / 2f
                    val pH = (m.placementPoints / maxPts) * maxH
                    val kH = (m.killPoints / maxPts) * maxH
                    val alpha = if (idx == selectedIdx) 1f else 0.72f
                    drawRoundRect(
                        color = placeColor.copy(alpha = alpha),
                        topLeft = Offset(cx, size.height - pH),
                        size = Size(barW, pH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    if (kH > 0f) {
                        drawRoundRect(
                            color = killColor.copy(alpha = alpha),
                            topLeft = Offset(cx, size.height - pH - kH - 2.dp.toPx()),
                            size = Size(barW, kH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                recent.forEach { (_, m) ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            "M${m.matchNumber}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RankDistributionChart(
    buckets: List<RankBucketStat>,
    selectedLabel: String?,
    onSelectBucket: (RankBucketStat) -> Unit
) {
    val maxCount = (buckets.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Rank Distribution", style = MaterialTheme.typography.titleMedium)
            Text(
                "Tap any rank bucket to inspect matching games",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            buckets.forEach { bucket ->
                val color = when (bucket.label) {
                    "#1" -> PodiumGold
                    "#2" -> PodiumSilver
                    "#3" -> PodiumBronze
                    "#4" -> PodiumEmeraldBonus
                    "#5–#10" -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.outline
                }
                val fraction by animateFloatAsState(
                    targetValue = bucket.count.toFloat() / maxCount.toFloat(),
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
                    label = "rank_bar"
                )
                val isSelected = selectedLabel == bucket.label
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) color.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { onSelectBucket(bucket) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        bucket.label,
                        modifier = Modifier.width(56.dp),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isSelected) color else MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                .height(14.dp)
                                .clip(RoundedCornerShape(50))
                                .background(color)
                        )
                    }
                    Text(
                        "${bucket.count}",
                        modifier = Modifier.width(28.dp),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun MapBreakdownCard(
    mapStats: List<MapPerformanceStat>,
    selectedMap: String?,
    onSelectMap: (String) -> Unit
) {
    if (mapStats.isEmpty()) return
    val maxPts = (mapStats.maxOfOrNull { it.totalPoints } ?: 1).coerceAtLeast(1)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Map-Wise Breakdown", style = MaterialTheme.typography.titleMedium)
            Text(
                "Tap a Free Fire map to filter analytics",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            mapStats.forEach { stat ->
                val isSelected = selectedMap == stat.mapName
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMap(stat.mapName) }
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stat.mapName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${stat.totalPoints} pts • ${stat.booyahs} Booyah",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((stat.totalPoints.toFloat() / maxPts).coerceIn(0f, 1f))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isSelected) MaterialTheme.colorScheme.primary else PerfHigh)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${stat.matches} matches • ${stat.totalKills} kills",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Avg ${"%.1f".format(Locale.ENGLISH, stat.avgPoints)} pts • #${"%.1f".format(Locale.ENGLISH, stat.avgRank)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
