package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.SleepSessionWithDetails
import com.example.data.db.SleepStageEntity
import com.example.data.db.SleepStageType
import com.example.domain.SleepEngine
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoMist
import com.example.ui.theme.IndigoPeriwinkle
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.StageAwake
import com.example.ui.theme.StageDeep
import com.example.ui.theme.StageLight
import com.example.ui.theme.StageRem
import com.example.ui.theme.StatusGood
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceOutline
import com.example.ui.theme.SurfaceOutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun OledCard(
    modifier: Modifier = Modifier,
    containerColor: Color = SurfaceCard,
    borderColor: Color = SurfaceOutline,
    cornerRadius: Dp = 24.dp,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun SleepScoreRing(
    score: Int,
    modifier: Modifier = Modifier,
    ringSize: Dp = 172.dp,
    strokeWidth: Dp = 14.dp,
    caption: String = "Sleep Score",
) {
    val targetSweep = ((score.coerceIn(0, 100)) / 100f) * 360f
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "scoreSweep",
    )
    val scoreQuality = when {
        score >= 85 -> "Restorative"
        score >= 70 -> "Good"
        score >= 55 -> "Fair"
        score > 0 -> "Light"
        else -> "Ready"
    }

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + 6.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Subtle ambient outer glow halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(IndigoDeep.copy(alpha = 0.35f), Color.Transparent),
                    center = center,
                    radius = size.minDimension / 2f,
                ),
                radius = size.minDimension / 2f,
            )

            // Track ring
            drawArc(
                color = SurfaceOutlineSubtle,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Score sweep arc
            if (animatedSweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            IndigoDeep,
                            IndigoPrimary,
                            IndigoPeriwinkle,
                            IndigoMist,
                            IndigoPrimary,
                        ),
                        center = center,
                    ),
                    startAngle = -90f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (score > 0) score.toString() else "--",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = 52.sp,
                ),
                color = TextPrimary,
            )
            Text(
                text = caption.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = scoreQuality,
                style = MaterialTheme.typography.labelMedium,
                color = if (score >= 80) StatusGood else IndigoPeriwinkle,
            )
        }
    }
}

@Composable
fun StageLegendRow(
    awakeMin: Int,
    lightMin: Int,
    deepMin: Int,
    remMin: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        StageMetricItem(label = "Deep", value = SleepEngine.formatDuration(deepMin), color = StageDeep)
        StageMetricItem(label = "REM", value = SleepEngine.formatDuration(remMin), color = StageRem)
        StageMetricItem(label = "Light", value = SleepEngine.formatDuration(lightMin), color = StageLight)
        StageMetricItem(label = "Awake", value = SleepEngine.formatDuration(awakeMin), color = StageAwake)
    }
}

@Composable
private fun StageMetricItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = TextPrimary,
        )
    }
}

@Composable
fun StageProportionBar(
    awakeMin: Int,
    lightMin: Int,
    deepMin: Int,
    remMin: Int,
    modifier: Modifier = Modifier,
    barHeight: Dp = 12.dp,
) {
    val total = (awakeMin + lightMin + deepMin + remMin).coerceAtLeast(1).toFloat()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .clip(RoundedCornerShape(50))
            .background(SurfaceOutlineSubtle),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val segments = listOf(
            deepMin to StageDeep,
            remMin to StageRem,
            lightMin to StageLight,
            awakeMin to StageAwake,
        )
        segments.forEach { (mins, color) ->
            val weight = (mins / total).coerceAtLeast(0f)
            if (weight > 0.01f) {
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .height(barHeight)
                        .background(color),
                )
            }
        }
    }
}

@Composable
fun HypnogramChart(
    stages: List<SleepStageEntity>,
    totalDurationMinutes: Int,
    bedtimeMillis: Long,
    wakeTimeMillis: Long,
    modifier: Modifier = Modifier,
) {
    val ordered = stages.sortedBy { it.startOffsetMinutes }
    val safeTotal = totalDurationMinutes.coerceAtLeast(1).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            val rowHeight = size.height / 4f
            // Subtle horizontal guide lines
            for (r in 0..3) {
                val y = r * rowHeight + rowHeight / 2f
                drawLine(
                    color = SurfaceOutlineSubtle,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            if (ordered.isEmpty()) return@Canvas

            // Stage color blocks with gentle vertical connectors
            ordered.forEachIndexed { idx, seg ->
                val stage = runCatching { SleepStageType.valueOf(seg.stageType) }
                    .getOrDefault(SleepStageType.LIGHT)
                val (rowIdx, color) = when (stage) {
                    SleepStageType.AWAKE -> 0 to StageAwake
                    SleepStageType.REM -> 1 to StageRem
                    SleepStageType.LIGHT -> 2 to StageLight
                    SleepStageType.DEEP -> 3 to StageDeep
                }
                val startX = (seg.startOffsetMinutes / safeTotal) * size.width
                val segWidth = ((seg.durationMinutes / safeTotal) * size.width).coerceAtLeast(3.dp.toPx())
                val topY = rowIdx * rowHeight + 6.dp.toPx()
                val blockHeight = rowHeight - 12.dp.toPx()

                drawRoundRect(
                    color = color,
                    topLeft = Offset(startX, topY),
                    size = Size(segWidth, blockHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )

                if (idx > 0) {
                    val prev = ordered[idx - 1]
                    val prevStage = runCatching { SleepStageType.valueOf(prev.stageType) }
                        .getOrDefault(SleepStageType.LIGHT)
                    val prevRow = when (prevStage) {
                        SleepStageType.AWAKE -> 0
                        SleepStageType.REM -> 1
                        SleepStageType.LIGHT -> 2
                        SleepStageType.DEEP -> 3
                    }
                    if (prevRow != rowIdx) {
                        val y1 = prevRow * rowHeight + rowHeight / 2f
                        val y2 = rowIdx * rowHeight + rowHeight / 2f
                        drawLine(
                            color = IndigoPeriwinkle.copy(alpha = 0.45f),
                            start = Offset(startX, y1),
                            end = Offset(startX, y2),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = SleepEngine.formatTime(bedtimeMillis),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = TextTertiary,
            )
            Text(
                text = "Sleep Architecture",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
            Text(
                text = SleepEngine.formatTime(wakeTimeMillis),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = TextTertiary,
            )
        }
    }
}

@Composable
fun AudioWaveformVisualizer(
    samples: List<Float>,
    modifier: Modifier = Modifier,
    activeColor: Color = IndigoPeriwinkle,
) {
    Canvas(modifier = modifier.height(54.dp).fillMaxWidth()) {
        val count = samples.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
        val centerY = size.height / 2f

        samples.forEachIndexed { idx, amp ->
            val clamped = amp.coerceIn(0.06f, 1f)
            val barHeight = (size.height * clamped).coerceAtLeast(5.dp.toPx())
            val x = idx * (barWidth + gap)
            val alpha = 0.35f + (idx.toFloat() / count) * 0.65f
            drawRoundRect(
                color = activeColor.copy(alpha = alpha),
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun ScoreBarChart(
    sessions: List<SleepSessionWithDetails>,
    modifier: Modifier = Modifier,
) {
    if (sessions.isEmpty()) {
        Text(
            text = "No sessions in this window yet.",
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary,
        )
        return
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            // 80-point reference line
            val refY = size.height * (1f - 0.80f)
            drawLine(
                color = SurfaceOutline,
                start = Offset(0f, refY),
                end = Offset(size.width, refY),
                strokeWidth = 1.dp.toPx(),
            )
            val count = sessions.size
            val gap = if (count <= 7) 12.dp.toPx() else 4.dp.toPx()
            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4.dp.toPx())
            sessions.forEachIndexed { idx, item ->
                val frac = (item.session.sleepScore / 100f).coerceIn(0.05f, 1f)
                val barH = size.height * frac
                val x = idx * (barW + gap)
                val y = size.height - barH
                val topColor = when {
                    item.session.sleepScore >= 85 -> IndigoMist
                    item.session.sleepScore >= 70 -> IndigoPeriwinkle
                    else -> StageLight.copy(alpha = 0.72f)
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(topColor, IndigoDeep),
                        startY = y,
                        endY = size.height,
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val step = if (sessions.size <= 7) 1 else (sessions.size / 4).coerceAtLeast(1)
            sessions.forEachIndexed { idx, item ->
                if (sessions.size <= 7 || idx % step == 0 || idx == sessions.lastIndex) {
                    Text(
                        text = if (sessions.size <= 7) {
                            SleepEngine.formatDayShort(item.session.bedtimeMillis)
                        } else {
                            SleepEngine.formatShortDate(item.session.bedtimeMillis)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}

@Composable
fun DurationTrendChart(
    sessions: List<SleepSessionWithDetails>,
    modifier: Modifier = Modifier,
) {
    if (sessions.size < 2) {
        Text(
            text = "Log at least 2 sessions to view duration trends.",
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary,
        )
        return
    }
    val maxMinutes = maxOf(540f, (sessions.maxOfOrNull { it.session.durationMinutes } ?: 480) + 30f)
    val minMinutes = 240f
    val span = (maxMinutes - minMinutes).coerceAtLeast(60f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp),
    ) {
        // 8h ideal sleep line
        val idealY = size.height * (1f - ((480f - minMinutes) / span).coerceIn(0f, 1f))
        drawLine(
            color = StatusGood.copy(alpha = 0.25f),
            start = Offset(0f, idealY),
            end = Offset(size.width, idealY),
            strokeWidth = 1.dp.toPx(),
        )

        val linePath = Path()
        val fillPath = Path()
        val stepX = size.width / (sessions.size - 1).coerceAtLeast(1)

        val pts = sessions.mapIndexed { idx, item ->
            val x = idx * stepX
            val norm = ((item.session.durationMinutes - minMinutes) / span).coerceIn(0.05f, 0.98f)
            val y = size.height * (1f - norm)
            Offset(x, y)
        }

        pts.forEachIndexed { idx, pt ->
            if (idx == 0) {
                linePath.moveTo(pt.x, pt.y)
                fillPath.moveTo(pt.x, size.height)
                fillPath.lineTo(pt.x, pt.y)
            } else {
                val prev = pts[idx - 1]
                val cx = (prev.x + pt.x) / 2f
                linePath.cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
                fillPath.cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
            }
        }
        fillPath.lineTo(pts.last().x, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(IndigoPrimary.copy(alpha = 0.35f), Color.Transparent),
            ),
        )
        drawPath(
            path = linePath,
            color = IndigoPeriwinkle,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )
        pts.forEach { pt ->
            drawCircle(color = IndigoMist, radius = 3.5.dp.toPx(), center = pt)
        }
    }
}
