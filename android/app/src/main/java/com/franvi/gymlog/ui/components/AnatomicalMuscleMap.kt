package com.franvi.gymlog.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.LocalReducedMotion
import com.franvi.gymlog.ui.theme.MonoNumericStyle
import com.franvi.gymlog.ui.theme.motionTween

private data class AnatomyPalette(
    val baseFill: Color,
    val baseShade: Color,
    val tendonFill: Color,
    val outline: Color,
    val crease: Color,
    val divider: Color
)

/**
 * Helper mapping normalized coordinates (width = 200, height = 400, centerX = 100)
 * onto any Canvas DrawScope, supporting exact left/right symmetry via `mirror`.
 */
private class AnatomyMapper(
    private val sx: Float,
    private val sy: Float,
    private val ox: Float,
    private val oy: Float
) {
    fun p(x: Float, y: Float, mirror: Boolean = false): Offset {
        val mx = if (mirror) 200f - x else x
        return Offset(ox + mx * sx, oy + y * sy)
    }

    fun path(mirror: Boolean = false, build: SymPathBuilder.() -> Unit): Path {
        val out = Path()
        SymPathBuilder(out, this, mirror).build()
        return out
    }
}

private class SymPathBuilder(
    val path: Path,
    private val m: AnatomyMapper,
    private val mirror: Boolean
) {
    fun move(x: Float, y: Float) {
        val pt = m.p(x, y, mirror)
        path.moveTo(pt.x, pt.y)
    }

    fun line(x: Float, y: Float) {
        val pt = m.p(x, y, mirror)
        path.lineTo(pt.x, pt.y)
    }

    fun quad(cx: Float, cy: Float, x: Float, y: Float) {
        val c = m.p(cx, cy, mirror)
        val e = m.p(x, y, mirror)
        path.quadraticTo(c.x, c.y, e.x, e.y)
    }

    fun cubic(c1x: Float, c1y: Float, c2x: Float, c2y: Float, x: Float, y: Float) {
        val c1 = m.p(c1x, c1y, mirror)
        val c2 = m.p(c2x, c2y, mirror)
        val e = m.p(x, y, mirror)
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, e.x, e.y)
    }

    fun close() = path.close()
}

private fun DrawScope.drawMuscleShape(
    path: Path,
    fill: Color,
    outline: Color,
    strokePx: Float
) {
    drawPath(path = path, color = fill)
    drawPath(
        path = path,
        color = outline,
        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawCrease(
    m: AnatomyMapper,
    color: Color,
    strokePx: Float,
    mirror: Boolean = false,
    build: SymPathBuilder.() -> Unit
) {
    drawPath(
        path = m.path(mirror, build),
        color = color,
        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

/**
 * Detects exercises that primarily train the forearms, brachioradialis, or grip.
 */
fun isForearmFocused(
    muscleDetail: String,
    nameEs: String = "",
    nameEn: String = ""
): Boolean {
    val combined = "$muscleDetail $nameEs $nameEn".lowercase()
    return "forearm" in combined ||
        "antebrazo" in combined ||
        "wrist" in combined ||
        "muñeca" in combined ||
        "brachioradialis" in combined ||
        "braquiorradial" in combined ||
        "grip" in combined ||
        "agarre" in combined ||
        "farmer" in combined ||
        "granjero" in combined
}

/**
 * High-detail editorial line-art anatomical muscle map (front & back side-by-side).
 * Preserves the exact visual style of sculpted muscle groups with crisp ink outlines,
 * internal fiber striation creases, and a vertical center divider.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnatomicalMuscleMap(
    muscleSets: Map<String, Int>,
    modifier: Modifier = Modifier,
    primaryMuscles: Set<String> = emptySet(),
    secondaryMuscles: Set<String> = emptySet(),
    compact: Boolean = false
) {
    val tokens = LocalGymLogColors.current
    val strings = LocalAppStrings.current
    val isEs = strings.language == AppLanguage.ES
    val primaryColor = MaterialTheme.colorScheme.primary
    val prAccent = tokens.prAccent
    val reducedMotion = LocalReducedMotion.current

    var selectedGroup by remember { mutableStateOf<String?>(null) }

    val palette = if (tokens.isDark) {
        // Line-art sobre fondo oscuro: los contornos casi negros (#0A0D10) hacían
        // las siluetas invisibles (issue #126). Rellenos pizarra más claros y
        // contorno pizarra claro para que el dibujo se lea de un vistazo.
        AnatomyPalette(
            baseFill = Color(0xFF2A3542),
            baseShade = Color(0xFF222C38),
            tendonFill = Color(0xFF33404E),
            outline = Color(0xFF8FA3B8),
            crease = Color(0xFF5B6B7E).copy(alpha = 0.80f),
            divider = tokens.border
        )
    } else {
        AnatomyPalette(
            baseFill = Color(0xFFD9CBB2),
            baseShade = Color(0xFFCBBBA0),
            tendonFill = Color(0xFFE7DEC9),
            outline = Color(0xFF1D2226),
            crease = Color(0xFF1D2226).copy(alpha = 0.55f),
            divider = Color(0xFFB5AE9F)
        )
    }

    val isLiveMode = primaryMuscles.isNotEmpty() || secondaryMuscles.isNotEmpty()
    val maxSets = (muscleSets.values.maxOrNull() ?: 1).coerceAtLeast(1)

    fun targetColorFor(detailKey: String, parentGroup: String): Color {
        val isSel = selectedGroup != null && (selectedGroup == parentGroup || selectedGroup == detailKey)
        if (isSel) return prAccent

        if (isLiveMode) {
            return when {
                detailKey in primaryMuscles || parentGroup in primaryMuscles -> primaryColor
                detailKey in secondaryMuscles || parentGroup in secondaryMuscles ->
                    lerp(palette.baseFill, primaryColor, 0.45f)
                else -> palette.baseFill
            }
        }
        val count = (muscleSets[detailKey] ?: 0) + (if (detailKey != parentGroup) muscleSets[parentGroup] ?: 0 else 0)
        if (count <= 0) return palette.baseFill
        val intensity = (count.toFloat() / maxSets.toFloat()).coerceIn(0.30f, 1f)
        return lerp(palette.baseFill, primaryColor, intensity)
    }

    val animSpec = motionTween<Color>(260, reducedMotion)
    val chestColor by animateColorAsState(targetColorFor("chest", "chest"), animSpec, label = "chest")
    val shoulderColor by animateColorAsState(targetColorFor("shoulders", "shoulders"), animSpec, label = "shoulders")
    val trapsColor by animateColorAsState(targetColorFor("traps", "back"), animSpec, label = "traps")
    val backColor by animateColorAsState(targetColorFor("back", "back"), animSpec, label = "back")
    val latsColor by animateColorAsState(targetColorFor("lats", "back"), animSpec, label = "lats")
    val armsColor by animateColorAsState(targetColorFor("arms", "arms"), animSpec, label = "arms")
    val forearmsColor by animateColorAsState(targetColorFor("forearms", "forearms"), animSpec, label = "forearms")
    val coreColor by animateColorAsState(targetColorFor("core", "core"), animSpec, label = "core")
    val glutesColor by animateColorAsState(targetColorFor("glutes", "legs"), animSpec, label = "glutes")
    val quadsColor by animateColorAsState(targetColorFor("quads", "legs"), animSpec, label = "quads")
    val hamsColor by animateColorAsState(targetColorFor("hamstrings", "legs"), animSpec, label = "hams")
    val calvesColor by animateColorAsState(targetColorFor("calves", "legs"), animSpec, label = "calves")

    val resolvedColors = mapOf(
        "chest" to chestColor,
        "shoulders" to shoulderColor,
        "traps" to trapsColor,
        "back" to backColor,
        "lats" to latsColor,
        "arms" to armsColor,
        "forearms" to forearmsColor,
        "core" to coreColor,
        "glutes" to glutesColor,
        "quads" to quadsColor,
        "hamstrings" to hamsColor,
        "calves" to calvesColor
    )

    val desc = if (isEs) "Mapa muscular frontal y trasero" else "Front and back anatomical muscle map"
    val aspect = if (compact) 2.25f else 1.25f
    val maxHeight = if (compact) 136.dp else 284.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = desc },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .heightIn(max = maxHeight)
        ) {
            val dividerX = size.width / 2f
            val halfW = size.width / 2f
            val figH = size.height * 0.96f
            val figW = figH * 0.50f
            val scaleX = figW / 200f
            val scaleY = figH / 400f
            val oy = (size.height - figH) / 2f
            val frontOx = (halfW - figW) / 2f
            val backOx = halfW + (halfW - figW) / 2f

            val strokeMain = (1.35f * scaleX).coerceIn(1.1f, 2.6f)
            val strokeThin = (0.85f * scaleX).coerceIn(0.65f, 1.4f)

            // Center editorial hairline divider matching reference
            drawLine(
                color = palette.divider,
                start = Offset(dividerX, size.height * 0.04f),
                end = Offset(dividerX, size.height * 0.96f),
                strokeWidth = 1.dp.toPx()
            )

            // Front Silhouette
            drawFrontBody(
                m = AnatomyMapper(scaleX, scaleY, frontOx, oy),
                p = palette,
                c = resolvedColors,
                strokeMain = strokeMain,
                strokeThin = strokeThin
            )

            // Back Silhouette
            drawBackBody(
                m = AnatomyMapper(scaleX, scaleY, backOx, oy),
                p = palette,
                c = resolvedColors,
                strokeMain = strokeMain,
                strokeThin = strokeThin
            )
        }

        if (!compact) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Text(
                    text = if (isEs) "FRONTAL" else "FRONT",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isEs) "TRASERA" else "BACK",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))

            val legendGroups = listOf(
                "chest" to (if (isEs) "Pecho" else "Chest"),
                "back" to (if (isEs) "Espalda" else "Back"),
                "shoulders" to (if (isEs) "Hombros" else "Shoulders"),
                "arms" to (if (isEs) "Brazos" else "Arms"),
                "forearms" to (if (isEs) "Antebrazos" else "Forearms"),
                "core" to "Core",
                "legs" to (if (isEs) "Piernas" else "Legs")
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                legendGroups.forEach { (key, label) ->
                    val count = muscleSets[key] ?: 0
                    val isSelected = selectedGroup == key
                    val dotColor = when {
                        isSelected -> prAccent
                        isLiveMode && key in primaryMuscles -> primaryColor
                        isLiveMode && key in secondaryMuscles -> primaryColor.copy(alpha = 0.5f)
                        count > 0 -> lerp(palette.baseFill, primaryColor, (count.toFloat() / maxSets.toFloat()).coerceIn(0.35f, 1f))
                        else -> palette.baseFill
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) tokens.accentSoft else tokens.glass2)
                            .border(
                                1.dp,
                                if (isSelected) prAccent else tokens.border,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedGroup = if (isSelected) null else key }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("muscle_chip_$key"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .border(0.6.dp, palette.outline, CircleShape)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected || count > 0) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (isSelected) prAccent else MaterialTheme.colorScheme.onSurface
                            )
                            if (count > 0) {
                                Text(
                                    text = "$count",
                                    style = MonoNumericStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = primaryColor
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            // Escala de los números: sin ella, «42» no dice nada (issue #126).
            val totalSets = muscleSets.values.sum()
            Text(
                text = if (isEs) {
                    "$totalSets series · el color indica la intensidad relativa al grupo más entrenado"
                } else {
                    "$totalSets sets · color shows intensity relative to your most trained group"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun DrawScope.drawFrontBody(
    m: AnatomyMapper,
    p: AnatomyPalette,
    c: Map<String, Color>,
    strokeMain: Float,
    strokeThin: Float
) {
    val headFill = p.tendonFill
    val traps = c["traps"] ?: p.baseFill
    val delts = c["shoulders"] ?: p.baseFill
    val chest = c["chest"] ?: p.baseFill
    val arms = c["arms"] ?: p.baseFill
    val forearms = c["forearms"] ?: p.baseFill
    val core = c["core"] ?: p.baseFill
    val quads = c["quads"] ?: p.baseFill
    val calves = c["calves"] ?: p.baseFill

    // ---- Hands & Feet base ----
    listOf(false, true).forEach { mirror ->
        // Hand (open palm + 4 fingers + thumb)
        val hand = m.path(mirror) {
            move(30f, 186f)
            line(21f, 198f) // thumb out
            quad(18f, 202f, 21f, 204f)
            line(26f, 197f)
            line(20f, 212f) // index
            quad(18f, 215f, 21f, 216f)
            line(27f, 202f)
            line(23f, 218f) // middle
            quad(22f, 222f, 25f, 222f)
            line(30f, 204f)
            line(29f, 219f) // ring
            quad(29f, 222f, 32f, 222f)
            line(34f, 204f)
            line(36f, 215f) // pinky
            quad(37f, 218f, 39f, 216f)
            line(38f, 198f)
            line(36f, 187f)
            close()
        }
        drawMuscleShape(hand, headFill, p.outline, strokeMain * 0.9f)

        // Foot planted slightly outward
        val foot = m.path(mirror) {
            move(72f, 360f)
            cubic(68f, 368f, 58f, 376f, 55f, 381f)
            cubic(54f, 385f, 64f, 386f, 71f, 384f)
            cubic(77f, 382f, 82f, 379f, 81f, 370f)
            line(80f, 360f)
            close()
        }
        drawMuscleShape(foot, headFill, p.outline, strokeMain)

        // Trapezius slope
        val trap = m.path(mirror) {
            move(89f, 62f)
            quad(76f, 73f, 65f, 79f)
            line(74f, 86f)
            quad(87f, 80f, 94f, 73f)
            close()
        }
        drawMuscleShape(trap, traps, p.outline, strokeMain)

        // Forearm (sculpted brachioradialis bulge + flexor belly + wrist tendon taper)
        val forearm = m.path(mirror) {
            move(48f, 132f)
            cubic(38f, 143f, 32f, 166f, 29f, 186f)
            line(37f, 187f)
            cubic(45f, 170f, 54f, 151f, 59f, 136f)
            close()
        }
        drawMuscleShape(forearm, forearms, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(51f, 140f); quad(42f, 160f, 33f, 183f)
        }
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(45f, 146f); quad(38f, 164f, 31f, 182f)
        }
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(55f, 144f); quad(46f, 163f, 36f, 184f)
        }

        // Biceps + upper arm inner cap
        val bicep = m.path(mirror) {
            move(63f, 96f)
            cubic(56f, 108f, 51f, 122f, 48f, 134f)
            quad(54f, 140f, 59f, 136f)
            cubic(65f, 122f, 67f, 110f, 67f, 100f)
            close()
        }
        drawMuscleShape(bicep, arms, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(59f, 105f); quad(57f, 119f, 53f, 131f)
        }

        // Rounded deltoid cap
        val delt = m.path(mirror) {
            move(65f, 79f)
            cubic(53f, 82f, 49f, 96f, 51f, 112f)
            quad(58f, 108f, 64f, 99f)
            cubic(69f, 90f, 71f, 84f, 65f, 79f)
            close()
        }
        drawMuscleShape(delt, delts, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(62f, 82f); quad(57f, 92f, 55f, 103f)
        }

        // Pectoral sculpted fan + fiber striations
        val pec = m.path(mirror) {
            move(99f, 86f)
            cubic(88f, 83f, 74f, 83f, 66f, 92f)
            cubic(64f, 104f, 69f, 116f, 81f, 118f)
            cubic(92f, 119f, 97f, 114f, 99f, 108f)
            close()
        }
        drawMuscleShape(pec, chest, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(96f, 94f); line(70f, 96f)
            move(96f, 102f); line(70f, 101f)
            move(94f, 110f); line(73f, 106f)
        }

        // Obliques & serratus wall
        val obliq = m.path(mirror) {
            move(71f, 118f)
            cubic(71f, 134f, 73f, 152f, 74f, 168f)
            cubic(79f, 178f, 88f, 190f, 96f, 198f)
            line(91f, 172f)
            cubic(85f, 155f, 84f, 134f, 85f, 119f)
            close()
        }
        drawMuscleShape(obliq, core, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(73f, 128f); line(83f, 131f)
            move(73f, 141f); line(83f, 143f)
            move(75f, 155f); line(85f, 159f)
        }

        // 3-tier Rectus Abdominis (6-pack)
        val ab1 = m.path(mirror) {
            move(98.5f, 118f); line(86f, 119f); quad(85f, 128f, 86f, 135f); line(98.5f, 136f); close()
        }
        val ab2 = m.path(mirror) {
            move(98.5f, 137f); line(86f, 136f); quad(85f, 145f, 86f, 153f); line(98.5f, 154f); close()
        }
        val ab3 = m.path(mirror) {
            move(98.5f, 155f); line(86f, 154f); cubic(87f, 169f, 91f, 184f, 98.5f, 192f); close()
        }
        drawMuscleShape(ab1, core, p.outline, strokeMain * 0.9f)
        drawMuscleShape(ab2, core, p.outline, strokeMain * 0.9f)
        drawMuscleShape(ab3, core, p.outline, strokeMain * 0.9f)

        // Hip / Pelvis groin bridge
        val groin = m.path(mirror) {
            move(100f, 193f); line(94f, 200f); line(97f, 214f); line(100f, 214f); close()
        }
        drawMuscleShape(groin, p.baseShade, p.outline, strokeMain * 0.8f)

        // Quadriceps: outer vastus lateralis sweep
        val vastLat = m.path(mirror) {
            move(72f, 188f)
            cubic(60f, 212f, 57f, 244f, 66f, 272f)
            line(73f, 266f)
            cubic(69f, 240f, 70f, 214f, 78f, 195f)
            close()
        }
        drawMuscleShape(vastLat, quads, p.outline, strokeMain)

        // Quadriceps: center rectus femoris
        val rectFem = m.path(mirror) {
            move(78f, 195f)
            cubic(71f, 218f, 71f, 246f, 75f, 270f)
            cubic(82f, 268f, 87f, 250f, 87f, 224f)
            quad(85f, 206f, 78f, 195f)
            close()
        }
        drawMuscleShape(rectFem, quads, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(79f, 206f); quad(76f, 232f, 76f, 260f)
        }

        // Inner thigh / Adductors + Vastus Medialis teardrop
        val adductor = m.path(mirror) {
            move(96f, 201f)
            cubic(90f, 216f, 86f, 238f, 84f, 256f)
            quad(88f, 267f, 81f, 278f)
            cubic(78f, 266f, 78f, 238f, 84f, 206f)
            close()
        }
        drawMuscleShape(adductor, quads, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(84f, 212f); quad(89f, 234f, 86f, 255f)
        }

        // Knee cap (patella)
        val knee = m.path(mirror) {
            move(68f, 274f)
            cubic(67f, 286f, 72f, 294f, 79f, 292f)
            cubic(84f, 287f, 83f, 275f, 75f, 271f)
            close()
        }
        drawMuscleShape(knee, p.tendonFill, p.outline, strokeMain * 0.9f)

        // Lower leg: outer gastrocnemius & shin (tibialis)
        val shin = m.path(mirror) {
            move(67f, 292f)
            cubic(61f, 308f, 62f, 326f, 69f, 344f)
            line(73f, 360f)
            line(80f, 360f)
            cubic(83f, 340f, 86f, 318f, 81f, 292f)
            close()
        }
        drawMuscleShape(shin, calves, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(72f, 298f); quad(68f, 320f, 74f, 355f)
            move(78f, 300f); quad(78f, 324f, 77f, 352f)
        }
    }

    // ---- Center Neck & Head ----
    val neck = m.path {
        move(88f, 56f); line(86f, 74f); quad(100f, 84f, 114f, 74f); line(112f, 56f); close()
    }
    drawMuscleShape(neck, p.baseShade, p.outline, strokeMain)
    drawCrease(m, p.outline, strokeThin) {
        move(91f, 58f); line(98f, 79f)
        move(109f, 58f); line(102f, 79f)
    }

    // Head + Ears
    val ears = m.path {
        move(85f, 34f); quad(81f, 35f, 83f, 44f); line(86f, 46f)
        move(115f, 34f); quad(119f, 35f, 117f, 44f); line(114f, 46f)
    }
    drawPath(ears, p.outline, style = Stroke(width = strokeMain, cap = StrokeCap.Round))

    val head = m.path {
        move(100f, 14f)
        cubic(87f, 14f, 83f, 26f, 85f, 38f)
        cubic(86f, 50f, 93f, 59f, 100f, 61f)
        cubic(107f, 59f, 114f, 50f, 115f, 38f)
        cubic(117f, 26f, 113f, 14f, 100f, 14f)
        close()
    }
    drawMuscleShape(head, headFill, p.outline, strokeMain)
    // Subtle brow shadow matching reference
    drawCrease(m, p.crease.copy(alpha = 0.25f), strokeThin * 1.1f) {
        move(88f, 29f); quad(100f, 26f, 112f, 29f)
    }
    // Navel
    drawCircle(
        color = p.outline,
        radius = 1.6f * ((strokeMain + 0.5f) / 2f),
        center = m.p(100f, 174f)
    )
}

private fun DrawScope.drawBackBody(
    m: AnatomyMapper,
    p: AnatomyPalette,
    c: Map<String, Color>,
    strokeMain: Float,
    strokeThin: Float
) {
    val headFill = p.tendonFill
    val traps = c["traps"] ?: p.baseFill
    val delts = c["shoulders"] ?: p.baseFill
    val back = c["back"] ?: p.baseFill
    val lats = c["lats"] ?: p.baseFill
    val arms = c["arms"] ?: p.baseFill
    val forearms = c["forearms"] ?: p.baseFill
    val glutes = c["glutes"] ?: p.baseFill
    val hams = c["hamstrings"] ?: p.baseFill
    val calves = c["calves"] ?: p.baseFill

    listOf(false, true).forEach { mirror ->
        // Hand (dorsal side)
        val hand = m.path(mirror) {
            move(29f, 186f)
            line(21f, 200f)
            quad(19f, 203f, 22f, 204f)
            line(27f, 197f)
            line(21f, 214f)
            quad(20f, 217f, 23f, 217f)
            line(28f, 203f)
            line(25f, 219f)
            quad(25f, 222f, 28f, 222f)
            line(31f, 204f)
            line(31f, 219f)
            quad(31f, 222f, 34f, 222f)
            line(35f, 204f)
            line(37f, 214f)
            quad(38f, 217f, 40f, 215f)
            line(38f, 197f)
            line(36f, 187f)
            close()
        }
        drawMuscleShape(hand, headFill, p.outline, strokeMain * 0.9f)

        // Foot heel
        val foot = m.path(mirror) {
            move(72f, 360f)
            cubic(70f, 370f, 64f, 377f, 59f, 381f)
            cubic(58f, 385f, 69f, 385f, 75f, 382f)
            line(81f, 378f)
            line(80f, 360f)
            close()
        }
        drawMuscleShape(foot, headFill, p.outline, strokeMain)

        // Rear Forearm (brachioradialis + extensor tendons + wrist taper)
        val forearm = m.path(mirror) {
            move(48f, 132f)
            cubic(38f, 145f, 32f, 167f, 29f, 186f)
            line(37f, 187f)
            cubic(45f, 170f, 54f, 151f, 59f, 136f)
            close()
        }
        drawMuscleShape(forearm, forearms, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(51f, 141f); quad(42f, 161f, 33f, 183f)
        }
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(45f, 148f); quad(38f, 165f, 31f, 182f)
        }

        // Triceps (horseshoe curve)
        val triceps = m.path(mirror) {
            move(62f, 97f)
            cubic(54f, 108f, 50f, 122f, 48f, 134f)
            quad(54f, 141f, 60f, 136f)
            cubic(65f, 124f, 68f, 111f, 67f, 99f)
            close()
        }
        drawMuscleShape(triceps, arms, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(55f, 104f); quad(60f, 116f, 54f, 130f)
        }

        // Rear Deltoid cap
        val delt = m.path(mirror) {
            move(66f, 78f)
            cubic(53f, 82f, 49f, 96f, 51f, 112f)
            quad(59f, 107f, 66f, 97f)
            quad(71f, 86f, 66f, 78f)
            close()
        }
        drawMuscleShape(delt, delts, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(65f, 82f); quad(59f, 92f, 54f, 102f)
        }

        // Upper/Mid Trapezius diamond wing
        val trap = m.path(mirror) {
            move(99f, 62f)
            quad(82f, 71f, 68f, 77f)
            quad(80f, 89f, 89f, 108f)
            quad(95f, 126f, 99f, 136f)
            close()
        }
        drawMuscleShape(trap, traps, p.outline, strokeMain)

        // Teres major / Rear scapula wedge
        val scapula = m.path(mirror) {
            move(68f, 88f)
            quad(79f, 92f, 88f, 107f)
            line(83f, 119f)
            cubic(75f, 116f, 68f, 107f, 67f, 96f)
            close()
        }
        drawMuscleShape(scapula, back, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(70f, 97f); line(84f, 107f)
        }

        // Latissimus dorsi wide wing
        val lat = m.path(mirror) {
            move(69f, 114f)
            cubic(72f, 134f, 75f, 152f, 77f, 168f)
            quad(86f, 174f, 93f, 170f)
            cubic(92f, 150f, 91f, 130f, 88f, 111f)
            close()
        }
        drawMuscleShape(lat, lats, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(73f, 125f); line(87f, 136f)
            move(75f, 139f); line(88f, 148f)
            move(77f, 154f); line(89f, 160f)
        }

        // Erector spinae / lumbar column
        val lowerBack = m.path(mirror) {
            move(99f, 136f); line(91f, 142f); line(91f, 172f); line(99f, 179f); close()
        }
        drawMuscleShape(lowerBack, back, p.outline, strokeMain * 0.9f)

        // Glute medius side shelf
        val glutMed = m.path(mirror) {
            move(76f, 170f); quad(68f, 180f, 67f, 192f); line(76f, 192f); line(82f, 176f); close()
        }
        drawMuscleShape(glutMed, glutes, p.outline, strokeMain * 0.9f)

        // Gluteus maximus sculpted cheek
        val glute = m.path(mirror) {
            move(99f, 180f)
            cubic(84f, 177f, 70f, 184f, 66f, 198f)
            cubic(65f, 211f, 71f, 222f, 83f, 222f)
            cubic(94f, 222f, 98f, 213f, 99f, 205f)
            close()
        }
        drawMuscleShape(glute, glutes, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(71f, 201f); quad(82f, 214f, 96f, 211f)
        }

        // Hamstrings: biceps femoris (outer) + semitendinosus (inner)
        val hamOut = m.path(mirror) {
            move(66f, 212f)
            cubic(59f, 232f, 60f, 256f, 67f, 276f)
            line(74f, 271f)
            cubic(71f, 250f, 73f, 232f, 76f, 221f)
            close()
        }
        val hamIn = m.path(mirror) {
            move(76f, 221f)
            cubic(73f, 240f, 73f, 258f, 76f, 273f)
            line(83f, 271f)
            cubic(88f, 250f, 90f, 230f, 90f, 220f)
            close()
        }
        drawMuscleShape(hamOut, hams, p.outline, strokeMain)
        drawMuscleShape(hamIn, hams, p.outline, strokeMain)

        // Gastrocnemius twin diamonds (back calves) + soleus/Achilles
        val calfMed = m.path(mirror) {
            move(75f, 286f)
            cubic(75f, 304f, 78f, 324f, 84f, 324f)
            cubic(88f, 314f, 86f, 294f, 80f, 281f)
            close()
        }
        val calfLat = m.path(mirror) {
            move(74f, 286f)
            cubic(63f, 296f, 61f, 318f, 68f, 328f)
            quad(74f, 320f, 75f, 298f)
            close()
        }
        val achilles = m.path(mirror) {
            move(68f, 328f)
            line(72f, 360f)
            line(80f, 360f)
            line(84f, 324f)
            quad(76f, 336f, 68f, 328f)
            close()
        }
        drawMuscleShape(achilles, p.tendonFill, p.outline, strokeMain)
        drawMuscleShape(calfLat, calves, p.outline, strokeMain)
        drawMuscleShape(calfMed, calves, p.outline, strokeMain)
        drawCrease(m, p.crease, strokeThin, mirror) {
            move(76f, 332f); line(76f, 358f)
        }
    }

    // Center Neck & Head (back view)
    val neck = m.path {
        move(88f, 56f); line(86f, 71f); quad(100f, 75f, 114f, 71f); line(112f, 56f); close()
    }
    drawMuscleShape(neck, p.baseShade, p.outline, strokeMain)

    val ears = m.path {
        move(85f, 34f); quad(81f, 35f, 83f, 44f); line(86f, 46f)
        move(115f, 34f); quad(119f, 35f, 117f, 44f); line(114f, 46f)
    }
    drawPath(ears, p.outline, style = Stroke(width = strokeMain, cap = StrokeCap.Round))

    val head = m.path {
        move(100f, 14f)
        cubic(87f, 14f, 83f, 26f, 85f, 38f)
        cubic(86f, 50f, 93f, 58f, 100f, 59f)
        cubic(107f, 58f, 114f, 50f, 115f, 38f)
        cubic(117f, 26f, 113f, 14f, 100f, 14f)
        close()
    }
    drawMuscleShape(head, headFill, p.outline, strokeMain)
    // Center spine line crease
    drawCrease(m, p.outline.copy(alpha = 0.65f), strokeThin) {
        move(100f, 66f); line(100f, 180f)
    }
}

