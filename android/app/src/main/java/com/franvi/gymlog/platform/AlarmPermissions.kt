package com.franvi.gymlog.platform

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Permisos que necesita la alarma de fin de descanso.
 *
 * - POST_NOTIFICATIONS (API 33+): sin él no se publica la notificación-alarma
 *   y no suena nada. Se pide en contexto, la primera vez que arranca un descanso.
 * - USE_FULL_SCREEN_INTENT (API 34+): app-op que el usuario concede en ajustes
 *   y que permite que el aviso aparezca por encima del bloqueo encendiendo la
 *   pantalla. Sin él, la alarma cae en heads-up + sonido (sigue sonando).
 *
 * Los avisos in-app se muestran una sola vez por instalación: los flags viven
 * en SharedPreferences propias para no tocar el esquema de preferencias.
 */
object AlarmPermissions {

    private const val PREFS = "gymlog_alarm_prefs"
    private const val KEY_NOTIF_ASKED = "notif_prompt_asked"
    private const val KEY_FSI_ASKED = "fsi_prompt_asked"

    fun notificationsGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** API 34+: el full-screen intent lo decide un app-op que el usuario concede en ajustes. */
    fun needsFullScreenOptIn(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return !nm.canUseFullScreenIntent()
    }

    /** Abre el ajuste sistemático de notificaciones a pantalla completa de esta app. */
    fun openFullScreenSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrElse {
            // Fallback: detalles de la app (ahí está el acceso a permisos especiales).
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            }.getOrDefault(false)
        }
    }

    fun isNotifPromptAsked(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_NOTIF_ASKED, false)

    fun markNotifPromptAsked(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_NOTIF_ASKED, true).apply()
    }

    fun isFsiPromptAsked(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_FSI_ASKED, false)

    fun markFsiPromptAsked(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_FSI_ASKED, true).apply()
    }
}