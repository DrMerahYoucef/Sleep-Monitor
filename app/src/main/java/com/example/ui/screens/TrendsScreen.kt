package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.SleepEngine
import com.example.ui.components.DurationTrendChart
import com.example.ui.components.OledCard
import com.example.ui.components.ScoreBarChart
import com.example.ui.components.StageLegendRow
import com.example.ui.components.StageProportionBar
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoMist
import com.example.ui.theme.IndigoPeriwinkle
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.OledBlack
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.StatusGood
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.TrendsPeriod
import com.example.viewmodel.TrendsViewModel

@Composable
fun TrendsScreen(
    viewModel: TrendsViewModel,
    onGoToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "Trends & Reports",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Duration, consistency & sleep quality over time",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(14.dp))
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TrendsPeriod.entries.forEachIndexed { idx, period ->
                        SegmentedButton(
                            selected = state.period == period,
                            onClick = { viewModel.selectPeriod(period) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = TrendsPeriod.entries.size,
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = IndigoPrimary.copy(alpha = 0.4f),
                                activeContentColor = IndigoMist,
                                activeBorderColor = IndigoPeriwinkle,
                                inactiveContainerColor = SurfaceCard,
                                inactiveContentColor = TextSecondary,
                                inactiveBorderColor = SurfaceOutline,
                            ),
                            modifier = Modifier.testTag("trends_period_${period.name.lowercase()}"),
                        ) {
                            Text(period.label)
                        }
                    }
                }
            }
        }

        // KPI Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KpiCard(
                    label = "Avg Score",
                    value = if (state.avgScore > 0) "${state.avgScore}" else "--",
                    sub = "/ 100",
                    modifier = Modifier.weight(1f),
                )
                KpiCard(
                    label = "Avg Duration",
                    value = SleepEngine.formatDuration(state.avgDurationMinutes),
                    sub = "${state.sessions.size} nights",
                    modifier = Modifier.weight(1f),
                )
                KpiCard(
                    label = "Consistency",
                    value = if (state.consistencyScore > 0) "${state.consistencyScore}%" else "--",
                    sub = "bedtime",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Sleep Score Bar Chart
        item {
            OledCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Sleep Score",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${state.period.label} overview",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                ScoreBarChart(sessions = state.sessions)
            }
        }

        // Duration & Consistency Trend Curve
        item {
            OledCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Duration Curve",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = "8h target line",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusGood,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                DurationTrendChart(sessions = state.sessions)
            }
        }

        // Average Stage Breakdown
        item {
            OledCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Average Stages",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${state.totalAudioEvents} sound events",
                        style = MaterialTheme.typography.labelMedium,
                        color = IndigoMist,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                StageProportionBar(
                    awakeMin = state.avgAwakeMinutes,
                    lightMin = state.avgLightMinutes,
                    deepMin = state.avgDeepMinutes,
                    remMin = state.avgRemMinutes,
                    barHeight = 14.dp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                StageLegendRow(
                    awakeMin = state.avgAwakeMinutes,
                    lightMin = state.avgLightMinutes,
                    deepMin = state.avgDeepMinutes,
                    remMin = state.avgRemMinutes,
                )
            }
        }

        // Habit impact correlations
        if (state.habitImpacts.isNotEmpty()) {
            item {
                OledCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Habit Impact",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "How pre-sleep tags relate to your Sleep Score",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.habitImpacts.take(5).forEach { impact ->
                            val positive = impact.scoreDelta >= 0
                            Surface(
                                color = SurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = impact.tag.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                        )
                                        Text(
                                            text = "${impact.occurrences} nights · avg ${impact.avgScoreWithTag}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextTertiary,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (positive) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                            contentDescription = null,
                                            tint = if (positive) StatusGood else StatusAlert,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${if (positive) "+" else ""}${impact.scoreDelta} pts",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = if (positive) StatusGood else StatusAlert,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Weekly AI Sleep Report via BYOK Gemini
        item {
            OledCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = IndigoContainer.copy(alpha = 0.65f),
                borderColor = IndigoPrimary.copy(alpha = 0.7f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = IndigoMist,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Weekly AI Report",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                    }
                    if (!state.reportModel.isNullOrBlank()) {
                        Text(
                            text = state.reportModel.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = IndigoMist,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!state.reportError.isNullOrBlank()) {
                    Text(
                        text = state.reportError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusAlert,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            viewModel.clearReportError()
                            onGoToSettings()
                        },
                        border = BorderStroke(1.dp, IndigoPeriwinkle),
                    ) {
                        Text("Open Gemini Settings", color = IndigoMist)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (!state.reportText.isNullOrBlank()) {
                    Text(
                        text = state.reportText.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                } else if (!state.isGeneratingReport) {
                    Text(
                        text = "Analyze your past 7 nights together with your chosen Gemini model to uncover habits, regularity patterns, and focus tips.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Button(
                    onClick = { viewModel.generateWeeklyReport() },
                    enabled = !state.isGeneratingReport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("generate_weekly_report_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IndigoPrimary,
                        contentColor = Color.White,
                    ),
                ) {
                    if (state.isGeneratingReport) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating Report…")
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (state.reportText.isNullOrBlank()) "Analyze Weekly Report" else "Refresh Weekly Report"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    OledCard(
        modifier = modifier,
        contentPadding = 14.dp,
        cornerRadius = 18.dp,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFeatureSettings = "tnum",
            ),
            color = TextPrimary,
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
        )
    }
}
