package com.franvi.gymlog.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.data.local.BilboCycleEntity
import com.franvi.gymlog.data.local.PersonalRecordEntity
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.BilboDecision
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.WeightUnit
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.ui.theme.InterFontFamily
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.MonoNumericStyle
import com.franvi.gymlog.ui.viewmodel.RestTimerState

enum class GlassTier { T1, T2, T3 }

/**
 * Emblema GymLog: la G hexagonal en verde esmeralda (#10B981) con su trazo lima
 * (#A3E635), sobre el gris carbón de la app.
 *
 * Misma geometría que `public/logo/gymlog-mark.svg`, el favicon y
 * `ic_launcher_foreground.xml`: cabecera, icono y splash son el mismo signo.
 *
 * `ringColor`/`barColor` se han quedado por compatibilidad con las llamadas
 * existentes; la marca lleva sus colores fijos porque es identidad, no tema.
 */
@Composable
fun GymLogBrandMark(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") ringColor: Color = Color(0xFF10B981),
    @Suppress("UNUSED_PARAMETER") barColor: Color = Color(0xFFA3E635)
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = "GymLog" }
    ) {
        // El dibujo vive en el lienzo de 1024 del SVG fuente.
        val s = size.minDimension / 1024f
        val ox = (size.width - 1024f * s) / 2f
        val oy = (size.height - 1024f * s) / 2f

        fun polygon(vararg pts: Pair<Float, Float>) = androidx.compose.ui.graphics.Path().apply {
            pts.forEachIndexed { i, (x, y) ->
                val px = ox + x * s
                val py = oy + y * s
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }

        // G hexagonal, en verde esmeralda.
        drawPath(
            path = polygon(
                512f to 212f, 661.8f to 298.5f, 661.8f to 425.5f, 512f to 339f,
                362.2f to 425.5f, 362.2f to 598.5f, 512f to 685f, 637.8f to 612.4f,
                637.8f to 739.4f, 512f to 812f, 252.2f to 662f, 252.2f to 362f
            ),
            color = Color(0xFF10B981)
        )
        // Trazo lima: la barra que cruza la G.
        drawPath(
            path = polygon(
                512f to 488.5f, 771.8f to 488.5f, 771.8f to 662f,
                661.8f to 725.5f, 661.8f to 598.5f, 512f to 598.5f
            ),
            color = Color(0xFFA3E635)
        )
    }
}

/**
 * Refined GymLogLogo — precision geometric V4 mark paired with bold display wordmark.
 */
@Composable
fun GymLogLogo(modifier: Modifier = Modifier) {
    val tokens = LocalGymLogColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(
                    if (tokens.isDark) {
                        Brush.radialGradient(listOf(Color(0xFF162428), Color(0xFF0D1012)))
                    } else {
                        Brush.linearGradient(listOf(tokens.glass2, tokens.glass3))
                    }
                )
                .border(1.dp, tokens.accentBorder.copy(alpha = 0.65f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            GymLogBrandMark(modifier = Modifier.size(23.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Gym",
                fontFamily = com.franvi.gymlog.ui.theme.SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                letterSpacing = (-0.6).sp,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Log",
                fontFamily = com.franvi.gymlog.ui.theme.SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp,
                letterSpacing = (-0.6).sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * Hero Brand Crest — machined dark emblem with subtle emerald studio halo for Auth/Showcase.
 */
@Composable
fun BrandCrestHero(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val tokens = LocalGymLogColors.current
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(
                if (tokens.isDark) {
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF1A2D31), Color(0xFF0D1012))
                    )
                } else {
                    Brush.linearGradient(listOf(tokens.glass1, tokens.glass2))
                }
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    colors = listOf(primary.copy(alpha = 0.65f), tokens.border)
                ),
                RoundedCornerShape(size * 0.28f)
            ),
        contentAlignment = Alignment.Center
    ) {
        GymLogBrandMark(modifier = Modifier.size(size * 0.72f))
    }
}

/**
 * MuscleEmblemBadge — distinctive color-coded monogram emblem per muscle group.
 */
@Composable
fun MuscleEmblemBadge(
    muscleGroup: com.franvi.gymlog.domain.MuscleGroup,
    size: androidx.compose.ui.unit.Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGymLogColors.current
    val (code, baseTint) = when (muscleGroup) {
        com.franvi.gymlog.domain.MuscleGroup.CHEST -> "CH" to Color(0xFFE5C07B)
        com.franvi.gymlog.domain.MuscleGroup.BACK -> "BK" to Color(0xFF7CA7E8)
        com.franvi.gymlog.domain.MuscleGroup.LEGS -> "LG" to Color(0xFF34D399)
        com.franvi.gymlog.domain.MuscleGroup.SHOULDERS -> "SH" to Color(0xFFE8A85A)
        com.franvi.gymlog.domain.MuscleGroup.ARMS -> "AR" to Color(0xFFD49BB8)
        com.franvi.gymlog.domain.MuscleGroup.CORE -> "CR" to Color(0xFF56BFA8)
        com.franvi.gymlog.domain.MuscleGroup.FULL_BODY -> "FB" to Color(0xFFA398E6)
    }
    // Light theme needs deeper tints to keep the monogram readable on glass surfaces.
    val tint = if (tokens.isDark) baseTint else baseTint.darkenEmblemTint()
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = code,
            fontFamily = com.franvi.gymlog.ui.theme.SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (size >= 44.dp) 14.sp else 12.sp,
            letterSpacing = 0.5.sp,
            color = tint
        )
    }
}

private fun Color.darkenEmblemTint(): Color = Color(
    red = red * 0.58f,
    green = green * 0.58f,
    blue = blue * 0.58f,
    alpha = alpha
)

/**
 * Astryx PageHeader — disciplined editorial top header with subtle bottom hairline.
 */
@Composable
fun PageHeader(
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGymLogColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (leading != null) {
                    leading()
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
        HorizontalDivider(thickness = 1.dp, color = tokens.hairline)
    }
}

/**
 * Astryx GlassCard — translucent layered surface (glass-1/2/3) with 1px luminous hairline.
 */
@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    tier: GlassTier = GlassTier.T2,
    containerColor: Color? = null,
    borderColor: Color = LocalGymLogColors.current.border,
    contentPadding: androidx.compose.ui.unit.Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalGymLogColors.current
    val resolvedBg = containerColor ?: when (tier) {
        GlassTier.T1 -> tokens.glass1
        GlassTier.T2 -> tokens.glass2
        GlassTier.T3 -> tokens.glass3
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = resolvedBg,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Astryx BilboCycleCard — structured autoregulation card with cycle progress & next load.
 */
@Composable
fun BilboCycleCard(
    cycle: BilboCycleEntity,
    unit: WeightUnit,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val decision = BilboDecision.fromKey(cycle.lastDecision)
    val badgeBg = when (decision) {
        BilboDecision.ADVANCE -> tokens.successContainer
        BilboDecision.CLOSE_CYCLE -> tokens.accentSoft
        BilboDecision.DELOAD -> tokens.warningContainer
        BilboDecision.HOLD -> tokens.glass3
    }
    val badgeFg = when (decision) {
        BilboDecision.ADVANCE -> tokens.success
        BilboDecision.CLOSE_CYCLE -> MaterialTheme.colorScheme.primary
        BilboDecision.DELOAD -> tokens.warning
        BilboDecision.HOLD -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = tokens.accentSoft,
        border = BorderStroke(1.dp, tokens.accentBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.bilboTitle.uppercase()} · C${cycle.cycleNumber}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
                PillBadge(
                    text = strings.bilboDecisionLabel(decision),
                    containerColor = badgeBg,
                    contentColor = badgeFg
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (language == AppLanguage.ES) cycle.lastNoteEs else cycle.lastNoteEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (cycle.bestRepsInCycle > 0) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${strings.bilboMaxRepsLabel}: ${cycle.bestRepsInCycle} · +${cycle.incrementKg} kg",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = UnitConverter.formatWeight(cycle.currentWeightKg, unit),
                    style = MonoNumericStyle.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
            }
            val progress = (cycle.bestRepsInCycle.toFloat() / 20f).coerceIn(0.08f, 1f)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = tokens.glass3
            )
        }
    }
}

/**
 * Astryx ConfirmDialog — consistent hairline glass-3 confirmation modal.
 */
@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    cancelLabel: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGymLogColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.glass3,
        shape = RoundedCornerShape(14.dp),
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    contentColor = if (isDestructive) Color.White else MaterialTheme.colorScheme.onPrimary
                )
            ) { Text(confirmLabel, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(cancelLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
fun SyncStatusPill(
    isConfigured: Boolean,
    isSignedIn: Boolean,
    isSyncing: Boolean,
    outboxCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val (label, icon, bg, fg) = when {
        isSyncing -> Quad(strings.pendingSync, Icons.Default.CloudSync, tokens.accentSoft, MaterialTheme.colorScheme.primary)
        !isConfigured -> Quad(strings.offlineMode, Icons.Default.CloudOff, tokens.glass3, MaterialTheme.colorScheme.onSurfaceVariant)
        isSignedIn && outboxCount == 0 -> Quad(strings.synced, Icons.Default.CloudDone, tokens.successContainer, tokens.success)
        isSignedIn && outboxCount > 0 -> Quad("$outboxCount ${strings.pendingSync.lowercase()}", Icons.Default.CloudSync, tokens.warningContainer, tokens.warning)
        else -> Quad(strings.offlineMode, Icons.Default.CloudOff, tokens.glass3, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable { onClick() }
            .testTag("sync_status_pill"),
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
fun PillBadge(
    text: String,
    containerColor: Color = LocalGymLogColors.current.glass3,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(11.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MetricBentoTile(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    subtitle: String? = null,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    StudioCard(modifier = modifier, tier = GlassTier.T2, contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MonoNumericStyle.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LanguageTogglePill(
    current: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGymLogColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = tokens.glass2,
        border = BorderStroke(1.dp, tokens.border)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppLanguage.entries.forEach { lang ->
                val active = lang == current
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) tokens.glass3 else Color.Transparent)
                        .then(
                            if (active) Modifier.border(1.dp, tokens.accentBorder, RoundedCornerShape(7.dp))
                            else Modifier
                        )
                        .clickable { onSelect(lang) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("lang_toggle_${lang.code}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lang.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SectionTitle(
    title: String,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        trailing?.invoke()
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    body: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    action: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGymLogColors.current
    StudioCard(modifier = modifier, tier = GlassTier.T1, contentPadding = 20.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tokens.glass3)
                    .border(1.dp, tokens.border, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (action != null) {
                Spacer(Modifier.height(12.dp))
                action()
            }
        }
    }
}

@Composable
fun RestTimerFloatingPill(
    state: RestTimerState,
    onTogglePause: () -> Unit,
    onAdjust: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    AnimatedVisibility(
        visible = state.isVisible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier
    ) {
        val progress = if (state.totalSeconds > 0) {
            state.remainingSeconds.toFloat() / state.totalSeconds.toFloat()
        } else 0f
        val mm = state.remainingSeconds / 60
        val ss = state.remainingSeconds % 60
        val timeText = String.format("%02d:%02d", mm, ss)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(12.dp),
            color = tokens.glass3,
            border = BorderStroke(1.dp, tokens.accentBorder),
            shadowElevation = 6.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Timer, contentDescription = strings.restTimerTitle, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = timeText,
                        style = MonoNumericStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary),
                        maxLines = 1
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp).testTag("timer_dismiss")) {
                        Icon(Icons.Default.Close, contentDescription = strings.close, modifier = Modifier.size(18.dp))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { onAdjust(-15) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("timer_minus_15")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = strings.timerMinus15, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("timer_toggle")
                    ) {
                        Icon(
                            if (state.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.isRunning) strings.pauseTimerCta else strings.resumeTimerCta,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { onAdjust(15) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("timer_plus_15")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = strings.timerPlus15, modifier = Modifier.size(18.dp))
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = tokens.glass2
                )
            }
        }
    }
}

/**
 * Astryx Ambient dark canvas — deep Obsidian with subtle warm champagne zenith aura.
 */
@Composable
fun AstryxAmbientBox(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    val tokens = LocalGymLogColors.current
    val bg = MaterialTheme.colorScheme.background
    val glowPrimary = if (tokens.isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
    val glowSecondary = if (tokens.isDark) Color(0x0838BDF8) else Color(0x040284C7)
    Box(
        modifier = modifier
            .background(bg)
            .background(
                Brush.radialGradient(
                    colors = listOf(glowPrimary, Color.Transparent),
                    center = Offset(520f, -60f),
                    radius = 960f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(glowSecondary, Color.Transparent),
                    center = Offset(1040f, 720f),
                    radius = 760f
                )
            ),
        content = content
    )
}

/**
 * Astryx Segmented Control — crisp dark track with luminous hairline active pill.
 */
@Composable
fun AstryxSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "seg"
) {
    val tokens = LocalGymLogColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = tokens.glass1,
        border = BorderStroke(1.dp, tokens.borderStrong)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            options.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) tokens.glass3 else Color.Transparent)
                        .then(
                            if (active) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                            else Modifier
                        )
                        .clickable { onSelect(idx) }
                        .testTag("${tagPrefix}_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Astryx Pill Chip — clean compact filter pill preserving 48.dp touch target.
 */
@Composable
fun AstryxPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    val tokens = LocalGymLogColors.current
    val bg = if (selected) accent.copy(alpha = 0.14f) else tokens.glass2
    val borderCol = if (selected) accent.copy(alpha = 0.48f) else tokens.border
    val contentCol = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentCol, modifier = Modifier.size(13.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = contentCol,
                maxLines = 1
            )
        }
    }
}

/**
 * Astryx Compact Numeric Cell — sleek BasicTextField pill for athletic set logging rows.
 */
@Composable
fun AstryxNumericCell(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val tokens = LocalGymLogColors.current
    val focused = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val borderCol = if (focused.value) MaterialTheme.colorScheme.primary else tokens.borderStrong

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused.value) tokens.glass2 else tokens.glass1)
            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MonoNumericStyle.copy(
                    fontSize = 15.sp,
                    color = tokens.mutedText
                )
            )
        }
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MonoNumericStyle.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            ),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .androidxOnFocusChanged { focused.value = it }
        )
    }
}

private fun Modifier.androidxOnFocusChanged(onFocus: (Boolean) -> Unit): Modifier =
    this.onFocusChanged { onFocus(it.isFocused) }

/**
 * Astryx Stepper — crisp - / value / + control for sets/reps/rest configuration.
 */
@Composable
fun AstryxStepper(
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    suffix: String = "",
    modifier: Modifier = Modifier,
    displayValue: String? = null
) {
    val tokens = LocalGymLogColors.current
    val strings = LocalAppStrings.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = tokens.glass1,
        border = BorderStroke(1.dp, tokens.borderStrong)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clickable { onDecrement() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Remove, contentDescription = strings.decrementCd, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = displayValue ?: "$value$suffix",
                style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.padding(horizontal = 6.dp),
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clickable { onIncrement() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.incrementCd, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/**
 * PremiumRingGauge — animated Canvas radial arc gauge with multi-stop gradient sweep
 * and tabular numeric centerpiece for the flagship Train dashboard.
 */
@Composable
fun PremiumRingGauge(
    title: String,
    valueText: String,
    subtitle: String,
    progress: Float,
    startColor: Color,
    endColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ringSize: Dp = 88.dp,
    badgeText: String? = null,
    testTag: String? = null
) {
    val tokens = LocalGymLogColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "ring_$title"
    )
    val trackColor = if (tokens.isDark) Color(0x18FFFFFF) else Color(0x14000000)

    StudioCard(
        tier = GlassTier.T2,
        contentPadding = 14.dp,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .semantics { contentDescription = "$title $valueText $subtitle" }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                // Dos líneas antes que truncar: «RECUPERACIÓN» y «VOLUMEN SEMANAL»
                // salían cortados («RECUPERAC…») en tarjetas de medio ancho.
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 0.4.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!badgeText.isNullOrBlank()) {
                PillBadge(
                    text = badgeText,
                    containerColor = startColor.copy(alpha = 0.14f),
                    contentColor = startColor
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ringSize),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(ringSize)) {
                val strokeWidth = 7.dp.toPx()
                val inset = strokeWidth / 2f + 2.dp.toPx()
                val arcDiameter = size.minDimension - inset * 2f
                val topLeft = Offset((size.width - arcDiameter) / 2f, (size.height - arcDiameter) / 2f)
                val arcSize = Size(arcDiameter, arcDiameter)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                val sweep = animatedProgress * 360f
                if (sweep > 1.5f) {
                    val gradient = Brush.linearGradient(
                        colors = listOf(startColor, endColor),
                        start = Offset(topLeft.x, topLeft.y + arcDiameter),
                        end = Offset(topLeft.x + arcDiameter, topLeft.y)
                    )
                    drawArc(
                        brush = gradient,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    // Specular tip accent dot
                    val angleRad = Math.toRadians((-90f + sweep).toDouble())
                    val radius = arcDiameter / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val tip = Offset(
                        x = center.x + (radius * kotlin.math.cos(angleRad)).toFloat(),
                        y = center.y + (radius * kotlin.math.sin(angleRad)).toFloat()
                    )
                    drawCircle(
                        color = endColor,
                        radius = strokeWidth * 0.28f,
                        center = tip
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = valueText,
                    style = MonoNumericStyle.copy(
                        fontFamily = com.franvi.gymlog.ui.theme.SpaceGroteskFontFamily,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * WeeklyCalendarStrip — interactive 7-day Monday-Sunday timeline with logged workout
 * (emerald dot), scheduled routine (champagne dot), and today halo states.
 */
@Composable
fun WeeklyCalendarStrip(
    weekDates: List<String>,
    dayLabels: List<String>,
    todayIso: String,
    selectedIndex: Int,
    workoutDateSet: Set<String>,
    scheduledDaySet: Set<Int>,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGymLogColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        weekDates.forEachIndexed { idx, iso ->
            val isToday = iso == todayIso
            val isSelected = idx == selectedIndex
            val hasWorkout = iso in workoutDateSet
            val hasRoutine = idx in scheduledDaySet
            val dayNum = iso.takeLast(2).trimStart('0').ifEmpty { "0" }
            val label = dayLabels.getOrElse(idx) { "" }

            val bg = when {
                isSelected -> tokens.glass3
                isToday -> tokens.accentSoft
                else -> tokens.glass1
            }
            val border = when {
                isSelected -> MaterialTheme.colorScheme.primary
                isToday -> tokens.accentBorder
                else -> tokens.border
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(12.dp))
                    .clickable { onSelectIndex(idx) }
                    .padding(vertical = 8.dp)
                    .testTag("calendar_day_$idx"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 10.sp
                    ),
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        isToday -> MaterialTheme.colorScheme.onSurface
                        else -> tokens.mutedText
                    }
                )
                Text(
                    text = dayNum,
                    style = MonoNumericStyle.copy(
                        fontSize = 14.sp,
                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface
                        else if (isToday) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(6.dp)
                ) {
                    if (hasWorkout) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(tokens.success)
                        )
                    }
                    if (hasRoutine && !hasWorkout) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.78f))
                        )
                    }
                }
            }
        }
    }
}

/**
 * FeaturedSpotlightCard — premium spotlight combining the athlete's best/latest PR
 * and active Bilbo autoregulation cycle with one-tap navigation to Stats.
 */
@Composable
fun FeaturedSpotlightCard(
    topPr: PersonalRecordEntity?,
    topPrExerciseName: String?,
    topPrLoadType: String? = null,
    userBodyWeightKg: Double? = null,
    activeBilbo: BilboCycleEntity?,
    bilboExerciseName: String?,
    unit: WeightUnit,
    language: AppLanguage,
    onViewStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (topPr == null && activeBilbo == null) return
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current

    StudioCard(
        tier = GlassTier.T2,
        borderColor = tokens.accentBorder,
        contentPadding = 16.dp,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onViewStats() }
            .testTag("featured_spotlight_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(tokens.accentSoft)
                        .border(1.dp, tokens.accentBorder, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = strings.spotlightTitle.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 0.9.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = strings.viewProgressAction,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (topPr != null) {
            Spacer(Modifier.height(12.dp))
            val isBodyweightLoad = topPrLoadType == "bodyweight" || topPrLoadType == "bodyweight_loaded"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.topPrLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.mutedText
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = topPrExerciseName ?: topPr.exerciseId,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${UnitConverter.formatWeight(topPr.weightKg, unit)} × ${topPr.reps} · ${topPr.repBand}",
                        style = MonoNumericStyle.copy(
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    // Ejercicios corporales/lastrados (p.ej. salto al cajón): el peso
                    // registrado ya incluye el cuerpo, así que se muestra desglosado
                    // y sin llamarlo 1RM (issue #126).
                    if (isBodyweightLoad && userBodyWeightKg != null && userBodyWeightKg > 0.0 && topPr.weightKg > userBodyWeightKg) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = strings.bwBreakdownLine(
                                UnitConverter.formatWeight(userBodyWeightKg, unit),
                                UnitConverter.formatWeight(topPr.weightKg - userBodyWeightKg, unit),
                                UnitConverter.formatWeight(topPr.weightKg, unit)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.mutedText,
                            modifier = Modifier.testTag("pr_bw_breakdown")
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isBodyweightLoad) strings.totalLoadLabel else strings.oneRmShort,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.mutedText
                    )
                    Text(
                        text = UnitConverter.formatWeight(
                            if (isBodyweightLoad && topPr.weightKg > 0.0) topPr.weightKg
                            else topPr.oneRmKg.takeIf { it > 0 } ?: topPr.weightKg,
                            unit
                        ),
                        style = MonoNumericStyle.copy(
                            fontFamily = com.franvi.gymlog.ui.theme.SpaceGroteskFontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        if (topPr != null && activeBilbo != null) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(thickness = 1.dp, color = tokens.hairline)
            Spacer(Modifier.height(12.dp))
        } else if (activeBilbo != null) {
            Spacer(Modifier.height(12.dp))
        }

        if (activeBilbo != null) {
            val decision = BilboDecision.fromKey(activeBilbo.lastDecision)
            val badgeBg = when (decision) {
                BilboDecision.ADVANCE -> tokens.successContainer
                BilboDecision.CLOSE_CYCLE -> tokens.accentSoft
                BilboDecision.DELOAD -> tokens.warningContainer
                BilboDecision.HOLD -> tokens.glass3
            }
            val badgeFg = when (decision) {
                BilboDecision.ADVANCE -> tokens.success
                BilboDecision.CLOSE_CYCLE -> MaterialTheme.colorScheme.primary
                BilboDecision.DELOAD -> tokens.warning
                BilboDecision.HOLD -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${strings.bilboTitle} · C${activeBilbo.cycleNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.mutedText
                        )
                        Text(
                            text = bilboExerciseName ?: activeBilbo.exerciseId,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PillBadge(
                            text = strings.bilboDecisionLabel(decision),
                            containerColor = badgeBg,
                            contentColor = badgeFg
                        )
                        Text(
                            text = UnitConverter.formatWeight(activeBilbo.currentWeightKg, unit),
                            style = MonoNumericStyle.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
                val note = if (language == AppLanguage.ES) activeBilbo.lastNoteEs else activeBilbo.lastNoteEn
                if (note.isNotBlank()) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val bilboProgress = (activeBilbo.bestRepsInCycle.toFloat() / 20f).coerceIn(0.08f, 1f)
                LinearProgressIndicator(
                    progress = { bilboProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = tokens.glass3
                )
            }
        }
    }
}




