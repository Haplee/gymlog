package com.franvi.gymlog.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.FatigueLevel
import com.franvi.gymlog.domain.FatigueSource
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.WeightSuggestion
import com.franvi.gymlog.domain.WeightUnit
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.MonoNumericStyle
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class PrCelebrationEvent(
    val id: Long = System.nanoTime(),
    val exerciseName: String,
    /** Carga efectiva de la serie: peso corporal + lastre cuando aplica. */
    val weightKg: Double,
    val reps: Int,
    val newOneRmKg: Double,
    val deltaKg: Double,
    /**
     * Desglose de la carga efectiva, para los ejercicios de peso corporal.
     *
     * Un salto al cajón de 136 kg es 106 de cuerpo + 30 de la losa: enseñar el
     * total suelto hace que parezca que alguien levantó 136 kg con las piernas
     * y, encima, se etiqueta como 1RM cuando no lo es.
     */
    val bodyweightKg: Double? = null,
    val addedKg: Double? = null
)

private data class ConfettiParticle(
    val originXFrac: Float,
    val vx: Float,
    val vy: Float,
    val sizePx: Float,
    val aspect: Float,
    val rotationSpeed: Float,
    val initialAngle: Float,
    val color: Color,
    val isCircle: Boolean
)

/**
 * Línea de detalle del récord: carga × reps y, cuando la carga incluye el peso
 * corporal, su desglose.
 *
 * El 1RM solo se nombra como tal cuando la serie es de carga externa y las
 * repeticiones son fiables (≤ 12): por encima de eso la fórmula habla de
 * resistencia, y en peso corporal el número no es un 1RM Levantable.
 */
private fun prDetailLine(event: PrCelebrationEvent, unit: WeightUnit, language: AppLanguage): String {
    val es = language == AppLanguage.ES
    val bw = event.bodyweightKg
    val added = event.addedKg
    val carga = if (bw != null && added != null && bw > 0.0 && added > 0.0) {
        val total = UnitConverter.formatWeight(event.weightKg, unit)
        if (es) {
            "${UnitConverter.formatWeight(bw, unit)} cuerpo + ${UnitConverter.formatWeight(added, unit)} = $total"
        } else {
            "${UnitConverter.formatWeight(bw, unit)} BW + ${UnitConverter.formatWeight(added, unit)} = $total"
        }
    } else {
        UnitConverter.formatWeight(event.weightKg, unit)
    }

    val e1rm = if (event.reps in 1..12 && event.newOneRmKg > 0.0) {
        val valor = UnitConverter.formatWeight(event.newOneRmKg, unit)
        if (es) " · 1RM est. $valor" else " · est. 1RM $valor"
    } else {
        ""
    }
    return "$carga × ${event.reps}$e1rm"
}

/**
 * Premium Champagne Gold & Titanium confetti celebration overlay fired on genuine PR sets.
 * Auto-dismisses after ~2.6s and can be tapped immediately to dismiss without blocking training flow.
 */
@Composable
fun PrCelebrationOverlay(
    event: PrCelebrationEvent?,
    unit: WeightUnit,
    language: AppLanguage,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGymLogColors.current
    val progress = remember(event?.id) { Animatable(0f) }

    val particles = remember(event?.id) {
        val rng = Random(event?.id ?: 1L)
        val palette = listOf(
            Color(0xFFD8BA73), // Champagne Gold
            Color(0xFFF3E2B3), // Light Foil Gold
            Color(0xFFF2F2F5), // Titanium White
            Color(0xFFB89242), // Deep Gold
            Color(0xFFE5D29F), // Pale Champagne
            Color(0xFF4ADE80)  // Subtle PR emerald spark
        )
        List(76) {
            val angle = rng.nextFloat() * Math.PI.toFloat() * 0.9f + Math.PI.toFloat() * 0.05f
            val speed = rng.nextFloat() * 0.72f + 0.35f
            ConfettiParticle(
                originXFrac = 0.5f + (rng.nextFloat() - 0.5f) * 0.24f,
                vx = cos(angle) * speed * (if (rng.nextBoolean()) 1f else -1f) * 0.85f,
                vy = -sin(angle) * speed * 1.15f - 0.15f,
                sizePx = rng.nextFloat() * 14f + 8f,
                aspect = rng.nextFloat() * 0.6f + 0.45f,
                rotationSpeed = (rng.nextFloat() - 0.5f) * 520f,
                initialAngle = rng.nextFloat() * 360f,
                color = palette[rng.nextInt(palette.size)],
                isCircle = rng.nextFloat() < 0.28f
            )
        }
    }

    LaunchedEffect(event?.id) {
        if (event != null) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2400, easing = LinearEasing)
            )
            delay(250L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = event != null,
        enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = 0.72f, stiffness = 360f), initialScale = 0.84f),
        exit = fadeOut(tween(260)),
        modifier = modifier.fillMaxSize()
    ) {
        if (event == null) return@AnimatedVisibility
        val p = progress.value
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .testTag("pr_celebration_overlay"),
            contentAlignment = Alignment.TopCenter
        ) {
            // Confetti Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val gravity = 1.65f
                val alphaFade = (1f - ((p - 0.58f) / 0.42f).coerceIn(0f, 1f))

                // Subtle expanding champagne halo behind the trophy card
                val haloRadius = (w * 0.42f) * FastOutSlowInEasing.transform((p * 1.8f).coerceAtMost(1f))
                val haloAlpha = (0.28f * (1f - p)).coerceAtLeast(0f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFD8BA73).copy(alpha = haloAlpha), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.22f),
                        radius = haloRadius.coerceAtLeast(1f)
                    ),
                    radius = haloRadius.coerceAtLeast(1f),
                    center = Offset(w * 0.5f, h * 0.22f)
                )

                particles.forEach { pt ->
                    val t = p * 1.25f
                    val x = w * pt.originXFrac + pt.vx * w * 0.62f * t
                    val y = h * 0.23f + (pt.vy * h * 0.48f * t) + (0.5f * gravity * h * 0.46f * t * t)
                    if (y < -40f || y > h + 40f || x < -40f || x > w + 40f) return@forEach
                    val color = pt.color.copy(alpha = alphaFade)
                    val angle = pt.initialAngle + pt.rotationSpeed * p
                    rotate(degrees = angle, pivot = Offset(x, y)) {
                        if (pt.isCircle) {
                            drawCircle(color = color, radius = pt.sizePx * 0.42f, center = Offset(x, y))
                        } else {
                            drawRect(
                                color = color,
                                topLeft = Offset(x - pt.sizePx * 0.5f, y - pt.sizePx * pt.aspect * 0.5f),
                                size = Size(pt.sizePx, pt.sizePx * pt.aspect)
                            )
                        }
                    }
                }
            }

            // Sleek Obsidian + Champagne Gold Floating PR Badge
            Surface(
                modifier = Modifier
                    .padding(top = 72.dp, start = 24.dp, end = 24.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = tokens.glass3.copy(alpha = 0.96f),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                shadowElevation = 12.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFFD8BA73), Color(0xFFB38B3D))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = if (language == AppLanguage.ES) "Nuevo récord personal" else "New personal record",
                            tint = Color(0xFF0A0A0D),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (language == AppLanguage.ES) "¡NUEVO PR!" else "NEW PR!",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                        Text(
                            text = event.exerciseName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = prDetailLine(event, unit, language),
                            style = MonoNumericStyle.copy(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant),
                            maxLines = 2
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tokens.successContainer,
                        border = BorderStroke(1.dp, tokens.success.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "+${UnitConverter.formatWeight(event.deltaKg, unit)}",
                            style = MonoNumericStyle.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = tokens.success
                            ),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact fatigue-aware weight suggestion bar displayed inside each exercise block.
 */
@Composable
fun WeightSuggestionBar(
    suggestion: WeightSuggestion,
    unit: WeightUnit,
    language: AppLanguage,
    onApply: () -> Unit,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!suggestion.hasBaseline || suggestion.suggestedWeightKg <= 0.0) return
    val tokens = LocalGymLogColors.current
    val (dotColor, bgColor) = when (suggestion.fatigueLevel) {
        FatigueLevel.LOW -> tokens.success to tokens.successContainer
        FatigueLevel.MODERATE -> MaterialTheme.colorScheme.primary to tokens.accentSoft
        FatigueLevel.HIGH -> tokens.warning to tokens.warningContainer
    }
    val fatigueLabel = when (suggestion.fatigueLevel) {
        FatigueLevel.LOW -> if (language == AppLanguage.ES) "Óptimo" else "Fresh"
        FatigueLevel.MODERATE -> if (language == AppLanguage.ES) "Fatiga mod." else "Mod. fatigue"
        FatigueLevel.HIGH -> if (language == AppLanguage.ES) "Fatiga alta" else "High fatigue"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = tokens.glass1,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.30f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clickable { onInspect() }
                    .testTag("fatigue_breakdown_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (language == AppLanguage.ES) "Sugerido: ${UnitConverter.formatWeight(suggestion.suggestedWeightKg, unit)}"
                            else "Suggested: ${UnitConverter.formatWeight(suggestion.suggestedWeightKg, unit)}",
                            style = MonoNumericStyle.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        Text(
                            text = "${suggestion.readinessPct}%",
                            style = MonoNumericStyle.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = dotColor
                            )
                        )
                    }
                    Text(
                        text = "$fatigueLabel · ${if (suggestion.factors.isNotEmpty()) (if (language == AppLanguage.ES) "ver factores" else "view factors") else "~${suggestion.targetReps} reps"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.mutedText,
                        maxLines = 1
                    )
                }
                Icon(
                    Icons.Default.Info,
                    contentDescription = if (language == AppLanguage.ES) "Ver desglose de fatiga" else "View fatigue breakdown",
                    tint = tokens.mutedText,
                    modifier = Modifier.size(16.dp)
                )
            }

            if (!suggestion.isBilboTarget || suggestion.suggestedWeightKg > 0.0) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onApply() }
                        .testTag("apply_suggested_weight_button"),
                    shape = RoundedCornerShape(8.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = if (language == AppLanguage.ES) "Aplicar" else "Apply",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = dotColor
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

/** Detailed bottom sheet explaining exactly how the suggested weight and fatigue readiness were calculated. */
@Composable
fun FatigueBreakdownSheetContent(
    exerciseName: String,
    suggestion: WeightSuggestion,
    unit: WeightUnit,
    language: AppLanguage,
    onApply: () -> Unit
) {
    val tokens = LocalGymLogColors.current
    val es = language == AppLanguage.ES
    val accentColor = when (suggestion.fatigueLevel) {
        FatigueLevel.LOW -> tokens.success
        FatigueLevel.MODERATE -> MaterialTheme.colorScheme.primary
        FatigueLevel.HIGH -> tokens.warning
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (es) "Cálculo de peso sugerido" else "Suggested Weight Breakdown",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = exerciseName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = UnitConverter.formatWeight(suggestion.suggestedWeightKg, unit),
                        style = MonoNumericStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = accentColor)
                    )
                    Text(
                        text = "${suggestion.readinessPct}% ${if (es) "listo" else "ready"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.mutedText
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = tokens.hairline)

        // Base load line
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(
                    text = if (es) "Base histórica (~${suggestion.targetReps} reps)" else "Historical baseline (~${suggestion.targetReps} reps)",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Text(
                text = UnitConverter.formatWeight(suggestion.baseWeightKg, unit),
                style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            )
        }

        if (suggestion.factors.isEmpty()) {
            Text(
                text = if (es) "Sin fatiga acumulada significativa: estás al 100% para este ejercicio."
                else "No significant accumulated fatigue detected: you are fresh for this lift.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.success
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestion.factors.forEach { f ->
                    val icon = when (f.source) {
                        FatigueSource.ORDER -> Icons.Default.Schedule
                        FatigueSource.LOCAL_MUSCLE -> Icons.Default.TrendingDown
                        FatigueSource.WEEKLY_VOLUME -> Icons.Default.FitnessCenter
                        FatigueSource.RECENT_MUSCLE -> Icons.Default.Schedule
                        FatigueSource.CARDIO -> Icons.Default.DirectionsRun
                        FatigueSource.WEARABLE -> Icons.Default.NightsStay
                        FatigueSource.BILBO -> Icons.Default.AutoAwesome
                    }
                    val fColor = when {
                        f.deltaPct <= -3.0 -> tokens.warning
                        f.deltaPct < 0.0 -> MaterialTheme.colorScheme.primary
                        else -> tokens.success
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(icon, contentDescription = null, tint = fColor, modifier = Modifier.size(16.dp))
                            Text(if (es) f.labelEs else f.labelEn, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            text = if (f.deltaPct == 0.0) (if (es) "Fijo" else "Locked")
                            else "${if (f.deltaPct > 0) "+" else ""}${f.deltaPct}%",
                            style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fColor)
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = tokens.hairline)
        Text(
            text = if (es) "Incluye orden del ejercicio en la sesión, fatiga del mismo músculo/sinergistas, volumen semanal (7 días), cardio reciente (72h) y datos de recuperación si Health Connect está conectado."
            else "Factors in exercise order within the session, same-muscle/synergist fatigue, 7-day weekly volume, recent cardio (72h), and Health Connect recovery telemetry when available.",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.mutedText,
            textAlign = TextAlign.Start
        )

        Button(
            onClick = onApply,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(
                text = if (es) "Aplicar ${UnitConverter.formatWeight(suggestion.suggestedWeightKg, unit)} a series pendientes"
                else "Apply ${UnitConverter.formatWeight(suggestion.suggestedWeightKg, unit)} to pending sets",
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}

