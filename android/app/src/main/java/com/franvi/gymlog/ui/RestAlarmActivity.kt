package com.franvi.gymlog.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import com.franvi.gymlog.MainActivity
import com.franvi.gymlog.platform.GymLogNotifications
import com.franvi.gymlog.ui.theme.EmeraldBright
import com.franvi.gymlog.ui.theme.EmeraldPrimary
import com.franvi.gymlog.ui.theme.GymLogTheme

/**
 * Alerta a pantalla completa cuando termina el descanso: el verde esmeralda de
 * la app con «¡Descanso terminado!» en grande en el centro. Un toque la cierra;
 * si nadie toca, se para sola a los 15 s (igual que la versión web) para que un
 * móvil olvidado no suene interminablemente.
 *
 * Funciona con pantalla apagada/bloqueada porque se lanza por full-screen
 * intent desde [com.franvi.gymlog.platform.RestAlarmReceiver] y declara
 * showWhenLocked/turnScreenOn en el manifest; el sonido y la vibración los
 * lleva la notificación del canal de alarma y se detienen al cancelarla.
 */
class RestAlarmActivity : ComponentActivity() {

    private val autoStopHandler = Handler(Looper.getMainLooper())
    private var dismissed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val isSpanish = intent?.getBooleanExtra("alarm_es", true) ?: true

        setContent {
            GymLogTheme {
                RestAlarmContent(
                    isSpanish = isSpanish,
                    // Al tocar la alerta, volver a la app para continuar el
                    // entreno (en vez de dejar al usuario en el launcher).
                    onDismiss = { dismissAndFinish(goToApp = true) }
                )
            }
        }

        autoStopHandler.postDelayed({
            if (!isFinishing && !dismissed) dismissAndFinish()
        }, AUTO_STOP_MS)
    }

    private fun dismissAndFinish(goToApp: Boolean = false) {
        if (dismissed) return
        dismissed = true
        autoStopHandler.removeCallbacksAndMessages(null)
        // Cancelar la notificación detiene el sonido/vibración en bucle del canal.
        GymLogNotifications.dismissRestAlarmNotification(this)
        if (goToApp) {
            runCatching {
                startActivity(
                    Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                )
            }
        }
        finish()
    }

    override fun onDestroy() {
        autoStopHandler.removeCallbacksAndMessages(null)
        // Si la alerta sale de pantalla por cualquier vía (home, gesto, sistema),
        // la alarma sonora debe pararse también.
        if (!isChangingConfigurations) {
            GymLogNotifications.dismissRestAlarmNotification(this)
        }
        super.onDestroy()
    }

    private companion object {
        const val AUTO_STOP_MS = 15_000L
    }
}

@Composable
private fun RestAlarmContent(isSpanish: Boolean, onDismiss: () -> Unit) {
    // Tinta oscura sobre el esmeralda de la app: contraste alto y legible a un vistazo.
    val ink = Color(0xFF0A0C0E)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(EmeraldBright, EmeraldPrimary)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Alarm,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(72.dp)
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = if (isSpanish) "¡Descanso terminado!" else "Rest finished!",
            color = ink,
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (isSpanish) "Toca en cualquier lugar para cerrar" else "Tap anywhere to dismiss",
            color = ink.copy(alpha = 0.75f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center
        )
    }
}