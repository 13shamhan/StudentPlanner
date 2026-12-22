package ru.university.studentplanner.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.dp
import ru.university.studentplanner.R
import ru.university.studentplanner.model.*
import ru.university.studentplanner.ui.theme.statusColors

@Composable
fun TaskProgressCard(summary: PlannerSummary) {
    val percent = (summary.completionProgress * 100).toInt()
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Прогресс заданий", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text("$percent%", style = MaterialTheme.typography.headlineMedium)
            }
            LinearProgressIndicator(
                progress = { summary.completionProgress }, modifier = Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)
            )
            Text("Выполнено ${summary.completedTasks} из ${summary.totalTasks} заданий",
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun TaskDistributionCard(summary: PlannerSummary) {
    val segments = summary.taskSegments()
    val colors = statusColors()
    val percent = (summary.completionProgress * 100).toInt()
    val percentDescription = stringResource(R.string.progress_percent, percent)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            SectionTitle(stringResource(R.string.completion_progress))
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val diameter = (200.dp * LocalDensity.current.fontScale).coerceAtMost(maxWidth)
                Box(
                    Modifier.size(diameter).clearAndSetSemantics {
                        contentDescription = "$percentDescription. Выполненные: ${segments.completed}. " +
                            "Невыполненные без просрочки: ${segments.pending}. Просроченные: ${segments.overdue}."
                        progressBarRangeInfo = ProgressBarRangeInfo(summary.completionProgress, 0f..1f)
                    },
                    contentAlignment = Alignment.Center
                ) {
                    val neutral = MaterialTheme.colorScheme.outlineVariant
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 18.dp.toPx()
                        val inset = stroke / 2
                        drawCircle(color = neutral, radius = (size.minDimension - stroke) / 2,
                            style = Stroke(stroke))
                        if (segments.total > 0) {
                            val values = listOf(segments.completed, segments.pending, segments.overdue)
                            val segmentColors = listOf(colors.completed, colors.pending, colors.overdue)
                            var start = -90f
                            values.forEachIndexed { index, count ->
                                if (count > 0) {
                                    val sweep = 360f * count / segments.total
                                    drawArc(
                                        color = segmentColors[index], startAngle = start, sweepAngle = sweep,
                                        useCenter = false, topLeft = Offset(inset, inset),
                                        size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke)
                                    )
                                    start += sweep
                                }
                            }
                        }
                    }
                    Text("$percent%", style = MaterialTheme.typography.headlineMedium)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendItem("Выполненные", segments.completed, colors.completed)
                LegendItem("Невыполненные без просрочки", segments.pending, colors.pending)
                LegendItem("Просроченные", segments.overdue, colors.overdue)
            }
            if (summary.totalTasks == 0) {
                Text(stringResource(R.string.statistics_empty),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, value: Int, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(Modifier.size(12.dp), color = color, shape = MaterialTheme.shapes.small) {}
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value.toString(), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun SubjectProgressCard(item: SubjectProgress) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(item.subject, style = MaterialTheme.typography.titleMedium)
            Text("Выполнено ${item.summary.completedTasks} из ${item.summary.totalTasks}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator(
                progress = { item.summary.completionProgress }, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

