package com.franvi.gymlog.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberSystemReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        }.getOrDefault(false)
    }
}

fun motionDuration(baseMs: Int, reducedMotion: Boolean): Int = if (reducedMotion) 0 else baseMs

fun <T> motionTween(baseMs: Int, reducedMotion: Boolean): FiniteAnimationSpec<T> =
    if (reducedMotion) snap() else tween(durationMillis = baseMs)

fun <T> motionSpring(
    reducedMotion: Boolean,
    dampingRatio: Float = Spring.DampingRatioMediumBouncy,
    stiffness: Float = Spring.StiffnessMediumLow
): FiniteAnimationSpec<T> =
    if (reducedMotion) snap() else spring(dampingRatio = dampingRatio, stiffness = stiffness)

