package com.franvi.gymlog.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.domain.HeatmapDay
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.WeightUnit
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.LocalReducedMotion
import com.franvi.gymlog.ui.theme.MonoNumericStyle
import com.franvi.gymlog.ui.theme.motionTween

private fun buildSmoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }
    for (i in 0 until points.lastIndex) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val midX = (p0.x + p1.x) / 2f
        path.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
    }
    return path
}

@Composable
fun WeeklyVolumeBarChart(
    dayLabels: List<String>,
    valuesKg: List<Double>,
    unit: WeightUnit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val prAccent = LocalGymLogColors.current.prAccent
    val mutedBar = MaterialTheme.colorScheme.surfaceContainerHigh
    val gridColor = LocalGymLogColors.current.border
    val reducedMotion = LocalReducedMotion.current
    val animFrac by animateFloatAsState(
        targetValue = 1f,
        animationSpec = motionTween(500, reducedMotion),
        label = "bar_grow"
    )
    val maxVal = (valuesKg.maxOrNull() ?: 0.0).coerceAtLeast(100.0)
    val avgVal = if (valuesKg.any { it > 0 }) valuesKg.filter { it > 0 }.average() else 0.0
    val peakIndex = valuesKg.indices.maxByOrNull { valuesKg[it] } ?: -1

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .padding(top = 8.dp, bottom = 4.dp)
        ) {
            val count = valuesKg.size.coerceAtLeast(1)
            val gap = size.width * 0.045f
            val barWidth = (size.width - gap * (count - 1)) / count
            val bottomY = size.height
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                val y = bottomY * (1f - frac)
                drawLine(
                    color = gridColor.copy(alpha = 0.65f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash
                )
            }

            if (avgVal > 0) {
                val avgY = bottomY - (avgVal / maxVal).toFloat() * (bottomY - 12f)
                drawLine(
                    color = primary.copy(alpha = 0.60f),
                    start = Offset(0f, avgY),
                    end = Offset(size.width, avgY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                )
            }

            valuesKg.forEachIndexed { i, v ->
                val x = i * (barWidth + gap)
                val targetH = if (v > 0) ((v / maxVal).toFloat() * (bottomY - 12f)).coerceAtLeast(8f) else 5f
                val barHeight = targetH * animFrac
                val isPeak = v > 0 && i == peakIndex
                val brush = when {
                    v <= 0 -> Brush.verticalGradient(listOf(mutedBar.copy(alpha = 0.45f), mutedBar.copy(alpha = 0.2f)))
                    isPeak -> Brush.verticalGradient(listOf(prAccent, primary))
                    else -> Brush.verticalGradient(listOf(primary.copy(alpha = 0.72f), primary.copy(alpha = 0.22f)))
                }
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(x, bottomY - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            dayLabels.forEachIndexed { idx, label ->
                val isPeak = idx == peakIndex && valuesKg.getOrElse(idx) { 0.0 } > 0
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isPeak) primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (valuesKg.getOrElse(idx) { 0.0 } > 0) {
                        Text(
                            text = UnitConverter.formatVolume(valuesKg[idx], unit).replace(" ${unit.symbol}", ""),
                            style = MonoNumericStyle.copy(fontSize = 9.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MuscleDistributionBars(
    entries: List<Pair<String, Int>>,
    modifier: Modifier = Modifier
) {
    val total = entries.sumOf { it.second }.coerceAtLeast(1)
    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        LocalGymLogColors.current.accentHighlight,
        LocalGymLogColors.current.cardio,
        LocalGymLogColors.current.warning,
        MaterialTheme.colorScheme.onSurfaceVariant
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        entries.forEachIndexed { idx, (label, count) ->
            val pct = count.toFloat() / total.toFloat()
            val barColor = palette[idx % palette.size]
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = "$count (${(pct * 100).toInt()}%)",
                        style = MonoNumericStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(pct.coerceIn(0.03f, 1f))
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(barColor)
                    )
                }
            }
        }
    }
}

@Composable
fun BodyWeightTrendChart(
    weightsKg: List<Double>,
    labels: List<String>,
    unit: WeightUnit,
    modifier: Modifier = Modifier
) {
    if (weightsKg.isEmpty()) return
    val strings = LocalAppStrings.current
    val accent = MaterialTheme.colorScheme.primary
    val prAccent = LocalGymLogColors.current.prAccent
    val grid = LocalGymLogColors.current.border
    val minW = weightsKg.minOrNull() ?: 0.0
    val maxW = weightsKg.maxOrNull() ?: 0.0
    val span = (maxW - minW).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "${strings.minLabel} ${UnitConverter.formatWeight(minW, unit)}",
                style = MonoNumericStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
            Text(
                text = "${strings.actualLabel} ${UnitConverter.formatWeight(weightsKg.last(), unit)}",
                style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent)
            )
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
        ) {
            val w = size.width
            val h = size.height
            val padY = 14f
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            drawLine(grid, Offset(0f, h - padY), Offset(w, h - padY), 1.dp.toPx(), pathEffect = dash)
            drawLine(grid.copy(alpha = 0.6f), Offset(0f, h / 2f), Offset(w, h / 2f), 1.dp.toPx(), pathEffect = dash)
            drawLine(grid, Offset(0f, padY), Offset(w, padY), 1.dp.toPx(), pathEffect = dash)

            if (weightsKg.size == 1) {
                drawCircle(prAccent, radius = 6.dp.toPx(), center = Offset(w / 2f, h / 2f))
                return@Canvas
            }
            val pts = weightsKg.mapIndexed { idx, value ->
                val x = (idx.toFloat() / (weightsKg.size - 1)) * (w - 20f) + 10f
                val norm = ((value - minW) / span).toFloat()
                val y = (h - padY) - norm * (h - padY * 2f)
                Offset(x, y)
            }
            val linePath = buildSmoothPath(pts)
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, h)
                lineTo(pts.first().x, h)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.25f), Color.Transparent))
            )
            drawPath(
                path = linePath,
                color = accent,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
            pts.forEachIndexed { idx, p ->
                val isLast = idx == pts.lastIndex
                drawCircle(
                    color = if (isLast) prAccent else accent,
                    radius = if (isLast) 5.dp.toPx() else 3.dp.toPx(),
                    center = p
                )
            }
        }
        if (labels.size >= 2) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(labels.first(), style = MonoNumericStyle.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(labels.last(), style = MonoNumericStyle.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun OneRmProgressionChart(
    valuesKg: List<Double>,
    labels: List<String>,
    unit: WeightUnit,
    modifier: Modifier = Modifier,
    highlightPrDots: Boolean = true
) {
    if (valuesKg.isEmpty()) return
    val strings = LocalAppStrings.current
    val accent = MaterialTheme.colorScheme.primary
    val prAccent = LocalGymLogColors.current.prAccent
    val grid = LocalGymLogColors.current.border
    val minV = valuesKg.minOrNull() ?: 0.0
    val maxV = valuesKg.maxOrNull() ?: 0.0
    val span = (maxV - minV).coerceAtLeast(2.5)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "${strings.minLabel} ${UnitConverter.formatWeight(minV, unit)}",
                style = MonoNumericStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
            Text(
                text = "${strings.peakLabel} ${UnitConverter.formatWeight(maxV, unit)}",
                style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = prAccent)
            )
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp)
        ) {
            val w = size.width
            val h = size.height
            val padY = 16f
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            drawLine(grid, Offset(0f, h - padY), Offset(w, h - padY), 1.dp.toPx(), pathEffect = dash)
            drawLine(grid.copy(alpha = 0.65f), Offset(0f, h / 2f), Offset(w, h / 2f), 1.dp.toPx(), pathEffect = dash)
            drawLine(grid, Offset(0f, padY), Offset(w, padY), 1.dp.toPx(), pathEffect = dash)

            if (valuesKg.size == 1) {
                drawCircle(prAccent, radius = 6.dp.toPx(), center = Offset(w / 2f, h / 2f))
                return@Canvas
            }
            val pts = valuesKg.mapIndexed { idx, value ->
                val x = (idx.toFloat() / (valuesKg.size - 1)) * (w - 22f) + 11f
                val norm = ((value - minV) / span).toFloat()
                val y = (h - padY) - norm * (h - padY * 2f)
                Offset(x, y)
            }
            val linePath = buildSmoothPath(pts)
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, h)
                lineTo(pts.first().x, h)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.25f), Color.Transparent))
            )
            drawPath(
                path = linePath,
                color = accent,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
            var runningBest = Double.NEGATIVE_INFINITY
            pts.forEachIndexed { idx, p ->
                val v = valuesKg[idx]
                val isNewPeak = highlightPrDots && v > runningBest
                if (v > runningBest) runningBest = v
                drawCircle(
                    color = if (isNewPeak || idx == pts.lastIndex) prAccent else accent,
                    radius = if (idx == pts.lastIndex) 5.dp.toPx() else if (isNewPeak) 4.dp.toPx() else 2.8.dp.toPx(),
                    center = p
                )
            }
        }
        if (labels.size >= 2) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(labels.first(), style = MonoNumericStyle.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(labels.last(), style = MonoNumericStyle.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ConsistencyHeatmap(
    days: List<HeatmapDay>,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val prAccent = LocalGymLogColors.current.prAccent
    val emptyCell = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
    val reducedMotion = LocalReducedMotion.current
    val alphaAnim = animateFloatAsState(
        targetValue = 1f,
        animationSpec = motionTween(550, reducedMotion),
        label = "heatmap_alpha"
    )
    val strings = LocalAppStrings.current
    val isEs = strings.language == com.franvi.gymlog.domain.AppLanguage.ES

    fun cellColor(intensity: Int): Color = when (intensity) {
        0 -> emptyCell
        1 -> accent.copy(alpha = 0.25f * alphaAnim.value)
        2 -> accent.copy(alpha = 0.50f * alphaAnim.value)
        3 -> accent.copy(alpha = 0.78f * alphaAnim.value)
        else -> prAccent.copy(alpha = 0.92f * alphaAnim.value)
    }

    // Semanas como columnas (más antigua a la izquierda) + etiqueta de mes cuando
    // la columna cambia de mes + leyenda menos→más: antes no había ni meses ni
    // escala y el mapa no se podía leer (issue #126).
    val columns = days.chunked(7)
    val columnMonths = columns.map { week ->
        week.firstOrNull()?.dateIso?.take(7)?.let { ym ->
            runCatching {
                java.text.SimpleDateFormat("MMM", if (isEs) java.util.Locale("es", "ES") else java.util.Locale.ENGLISH)
                    .format(java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse("${ym}-01"))
            }.getOrNull()
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            columns.forEachIndexed { weekIdx, week ->
                val showMonth = columnMonths.getOrElse(weekIdx) { null } != null &&
                    (weekIdx == 0 || columnMonths[weekIdx] != columnMonths[weekIdx - 1])
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (showMonth) columnMonths[weekIdx].orEmpty() else " ",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    week.forEach { day ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(cellColor(day.intensity))
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (isEs) "Menos" else "Less",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            listOf(0, 1, 2, 3, 4).forEach { intensity ->
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(cellColor(intensity))
                )
            }
            Text(
                text = if (isEs) "Más" else "More",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (isEs) "12 semanas" else "12 weeks",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Dual front/back anatomical muscle map in crisp line-art style.
 * Supports either historical set counts (`muscleSets`) OR live session highlighting
 * (`primaryMuscles` at 100% primary accent, `secondaryMuscles` at 45%).
 */
@Composable
fun MuscleBodyMap(
    muscleSets: Map<String, Int>,
    modifier: Modifier = Modifier,
    primaryMuscles: Set<String> = emptySet(),
    secondaryMuscles: Set<String> = emptySet(),
    compact: Boolean = false
) {
    AnatomicalMuscleMap(
        muscleSets = muscleSets,
        modifier = modifier,
        primaryMuscles = primaryMuscles,
        secondaryMuscles = secondaryMuscles,
        compact = compact
    )
}

