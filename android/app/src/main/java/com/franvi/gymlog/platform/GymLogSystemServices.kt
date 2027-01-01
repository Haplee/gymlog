package com.franvi.gymlog.platform

import android.app.ActivityOptions
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.MediaStore
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.franvi.gymlog.MainActivity
import com.franvi.gymlog.R
import java.util.Calendar

object GymLogNotifications {
    const val CHANNEL_REMINDERS = "gymlog_reminders"
    const val CHANNEL_REST = "gymlog_rest_timer"

    /** Canal dedicado a la alarma de fin de descanso: sonido propio en bucle +
     *  vibración + full-screen intent para la alerta a pantalla completa. */
    const val CHANNEL_REST_ALARM = "gymlog_rest_alarm"
    const val REST_ALARM_NOTIFICATION_ID = 1003

    private val REST_ALARM_VIBRATION = longArrayOf(0, 400, 200, 400, 200, 400)

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_REMINDERS,
                "Workout Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_REST,
                "Rest Timer",
                NotificationManager.IMPORTANCE_HIGH
            )
        )
        val alarmChannel = NotificationChannel(
            CHANNEL_REST_ALARM,
            if (context.getSharedPreferences(GymLogWidgetStore.PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("lang", "es") == "es") "Alarma de descanso" else "Rest alarm",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = if (context.getSharedPreferences(GymLogWidgetStore.PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("lang", "es") == "es") "Aviso sonoro al terminar el descanso" else "Sound alert when rest finishes"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val soundUri = Uri.parse("android.resource://${context.packageName}/${R.raw.timer_alarm}")
                setSound(soundUri, attrs)
                enableVibration(true)
                vibrationPattern = REST_ALARM_VIBRATION
            }
        }
        nm.createNotificationChannel(alarmChannel)
    }

    /**
     * Dispara la alarma de fin de descanso: notificación con full-screen intent
     * (lanza [com.franvi.gymlog.ui.RestAlarmActivity] por encima del bloqueo),
     * sonido en bucle por canal y vibración. Funciona con la app en segundo
     * plano o muerta porque viene de AlarmManager, no del proceso de la UI.
     */
    fun fireRestAlarm(context: Context) {
        runCatching {
            ensureChannels(context)
            val isSpanish = context.getSharedPreferences(GymLogWidgetStore.PREFS_NAME, Context.MODE_PRIVATE)
                .getString("lang", "es") == "es"
            val title = if (isSpanish) "¡Descanso terminado!" else "Rest finished!"
            val body = if (isSpanish) "Toca para cerrar la alerta." else "Tap to dismiss the alert."

            val launchFlags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            val fullScreenPi = PendingIntent.getActivity(
                context,
                1003,
                Intent(context, com.franvi.gymlog.ui.RestAlarmActivity::class.java).apply {
                    flags = launchFlags
                    putExtra("alarm_es", isSpanish)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                creatorBackgroundActivityStartOptions()
            )
            val contentPi = PendingIntent.getActivity(
                context,
                1004,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif = NotificationCompat.Builder(context, CHANNEL_REST_ALARM)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setFullScreenIntent(fullScreenPi, true)
                .setContentIntent(contentPi)
                .setAutoCancel(true)
                .setVibrate(REST_ALARM_VIBRATION)
                .build()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(REST_ALARM_NOTIFICATION_ID, notif)

            // Desde Android 14 el permiso USE_FULL_SCREEN_INTENT puede estar
            // denegado y desde Android 15 un startActivity directo desde un
            // BroadcastReceiver se bloquea por BAL. Enviar el PendingIntent con
            // opt-in explícito de lanzamiento en segundo plano aprovecha la
            // exención temporal del broadcast de AlarmManager y muestra la
            // pantalla completa de la alarma aunque la app no esté visible.
            runCatching { fullScreenPi.send(senderBackgroundActivityStartOptions()) }
        }
    }

    /**
     * Opt-in del CREADOR del PendingIntent (API 34+). Debe pasarse solo a
     * PendingIntent.getActivity: el sistema resetea este bundle si incluye el
     * modo de remitente, y sin él Android 15+ bloquea el lanzamiento en fondo.
     */
    private fun creatorBackgroundActivityStartOptions(): Bundle? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        val mode = balMode()
        return ActivityOptions.makeBasic()
            .setPendingIntentCreatorBackgroundActivityStartMode(mode)
            .toBundle()
    }

    /**
     * Opt-in del REMITENTE al enviar el PendingIntent. El broadcast de
     * AlarmManager recibe una lista temporal de apps, así que el remitente
     * puede conceder aquí el permiso y llevar RestAlarmActivity a primer plano.
     */
    private fun senderBackgroundActivityStartOptions(): Bundle? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        val mode = balMode()
        return ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(mode)
            .toBundle()
    }

    /**
     * Modo BAL para opt-in de PendingIntent. Android 16 (API 36) deprecó
     * MODE_BACKGROUND_ACTIVITY_START_ALLOWED y dejó de honrarlo con
     * targetSdk 36 (el lanzamiento en fondo se bloquea con BAL_BLOCK);
     * desde esa versión hay que usar ALLOW_ALWAYS. En 34–35 el modo legado
     * sigue siendo el correcto para lanzar desde un receiver con la app
     * en segundo plano (alarma de descanso).
     */
    @Suppress("DEPRECATION")
    private fun balMode(): Int =
        if (Build.VERSION.SDK_INT >= 36) {
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
        } else {
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
        }

    /** Cancela la notificación de alarma → detiene sonido y vibración en bucle. */
    fun dismissRestAlarmNotification(context: Context) {
        runCatching {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .cancel(REST_ALARM_NOTIFICATION_ID)
        }
    }

    fun showRestComplete(context: Context, isSpanish: Boolean) {
        runCatching {
            ensureChannels(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val title = if (isSpanish) "Descanso terminado" else "Rest finished"
            val body = if (isSpanish) "Hora de la siguiente serie." else "Time for your next set."
            val notif = NotificationCompat.Builder(context, CHANNEL_REST)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            nm.notify(1002, notif)
        }
    }

    fun playRestAlarm(context: Context) {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
            val started = tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 260)
            if (started) {
                Handler(Looper.getMainLooper()).postDelayed(
                    { runCatching { tone.release() } },
                    350L
                )
            } else {
                runCatching { tone.release() }
            }
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 140, 80, 180), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 140, 80, 180), -1))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(250)
                }
            }
        }
    }
}

/**
 * Programa/cancela la alarma exacta de fin de descanso con AlarmManager, de
 * forma que el aviso sobrevive a: app en segundo plano, pantalla apagada o
 * proceso muerto (el receiver es un componente del manifest).
 *
 * Estrategia: setExactAndAllowWhileIdle (respeta Doze) con fallback garantizado
 * a setAlarmClock si el OEM restringe las alarmas exactas.
 */
object RestAlarmScheduler {
    private const val REQUEST_CODE = 1005

    fun schedule(context: Context, seconds: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context)
        val triggerAt = System.currentTimeMillis() + seconds.coerceAtLeast(1) * 1000L
        val scheduled = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
            true
        }.getOrDefault(false)
        if (!scheduled) {
            runCatching { am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, pi), pi) }
        }
    }

    fun cancel(context: Context) {
        runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pendingIntent(context))
        }
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, RestAlarmReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

/** Recibe el disparo de AlarmManager y lanza la alerta de pantalla completa. */
class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        runCatching { GymLogNotifications.fireRestAlarm(context) }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        runCatching {
            GymLogNotifications.ensureChannels(context)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                201,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val prefs = context.getSharedPreferences(GymLogWidgetStore.PREFS_NAME, Context.MODE_PRIVATE)
            val es = prefs.getString("lang", "es") == "es"
            val notif = NotificationCompat.Builder(context, GymLogNotifications.CHANNEL_REMINDERS)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(if (es) "Hora de entrenar" else "Time to train")
                .setContentText(
                    if (es) "Registra tu sesión y mantén tu racha viva."
                    else "Log your session and keep your streak alive."
                )
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(1001, notif)
        }
    }
}

class BootReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            ReminderScheduler.rescheduleIfEnabled(context)
        }
    }
}

object ReminderScheduler {
    private const val KEY_REMINDERS_ENABLED = "reminders_enabled"
    private const val KEY_REMINDER_HOUR = "reminder_hour"
    private const val KEY_REMINDER_MINUTE = "reminder_minute"

    fun scheduleDaily(context: Context, hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        context.getSharedPreferences(GymLogWidgetStore.PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_REMINDERS_ENABLED, true)
            .putInt(KEY_REMINDER_HOUR, safeHour)
            .putInt(KEY_REMINDER_MINUTE, safeMinute)
            .apply()

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            200,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pi
        )
    }

    fun cancel(context: Context) {
        context.getSharedPreferences(GymLogWidgetStore.PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_REMINDERS_ENABLED, false)
            .apply()
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            200,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }

    fun rescheduleIfEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(GymLogWidgetStore.PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_REMINDERS_ENABLED, false)) return false
        val hour = prefs.getInt(KEY_REMINDER_HOUR, 18)
        val minute = prefs.getInt(KEY_REMINDER_MINUTE, 0)
        scheduleDaily(context, hour, minute)
        return true
    }
}

object GymLogWidgetStore {
    const val PREFS_NAME = "gymlog_widget_prefs"

    private const val KEY_REMINDERS_ENABLED = "reminders_enabled"
    private const val KEY_REMINDER_HOUR = "reminder_hour"
    private const val KEY_REMINDER_MINUTE = "reminder_minute"

    fun saveReminderSchedule(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_REMINDERS_ENABLED, enabled)
            .putInt(KEY_REMINDER_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_REMINDER_MINUTE, minute.coerceIn(0, 59))
            .apply()
    }

    fun isReminderEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_REMINDERS_ENABLED, false)
    }

    fun reminderSchedule(context: Context): Triple<Boolean, Int, Int> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_REMINDERS_ENABLED, false)
        val hour = prefs.getInt(KEY_REMINDER_HOUR, 8)
        val minute = prefs.getInt(KEY_REMINDER_MINUTE, 0)
        return Triple(enabled, hour, minute)
    }

    fun updateSummary(
        context: Context,
        streakDays: Int,
        weeklyVolumeLabel: String,
        workoutsCount: Int,
        langCode: String
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putInt("streak", streakDays)
            .putString("weekly_vol", weeklyVolumeLabel)
            .putInt("workouts", workoutsCount)
            .putString("lang", langCode)
            .apply()
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, GymLogWidgetProvider::class.java))
        if (ids.isNotEmpty()) {
            val intent = Intent(context, GymLogWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }
}

class GymLogWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(GymLogWidgetStore.PREFS_NAME, Context.MODE_PRIVATE)
        val streak = prefs.getInt("streak", 0)
        val vol = prefs.getString("weekly_vol", null) ?: "—"
        val workouts = prefs.getInt("workouts", 0)
        val es = prefs.getString("lang", "es") == "es"

        val launch = Intent(context, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            context,
            300,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_gymlog).apply {
                setTextViewText(R.id.widget_title, "GymLog")
                setTextViewText(R.id.widget_volume, vol)
                setTextViewText(
                    R.id.widget_meta,
                    if (es) "Racha ${streak}d · $workouts entrenos"
                    else "${streak}d streak · $workouts workouts"
                )
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            manager.updateAppWidget(id, views)
        }
    }
}

object SharePrintHelper {
    fun shareText(context: Context, subject: String, body: String, mimeType: String = "text/plain") {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(send, subject).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun printHtml(context: Context, jobName: String, html: String) {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val adapter = view.createPrintDocumentAdapter(jobName)
                pm.print(jobName, adapter, PrintAttributes.Builder().build())
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    /** Renders a real GymLog stats summary poster Bitmap and shares it via MediaStore (zero broad perms). */
    fun shareStatsPosterImage(
        context: Context,
        title: String,
        weeklyVolume: String,
        streakDays: Int,
        workouts: Int,
        prs: Int
    ): Boolean {
        val bmp = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#0D1012"))

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#14191D") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10B981")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val card = RectF(64f, 120f, 1016f, 960f)
        canvas.drawRoundRect(card, 48f, 48f, cardPaint)
        canvas.drawRoundRect(card, 48f, 48f, borderPaint)

        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#34D399")
            textSize = 52f
            isFakeBoldText = true
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 68f
            isFakeBoldText = true
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 36f
        }
        val bigNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A3E635")
            textSize = 92f
            isFakeBoldText = true
        }

        canvas.drawText("GYMLOG", 120f, 220f, goldPaint)
        canvas.drawText(title, 120f, 310f, titlePaint)

        canvas.drawText("VOLUMEN SEMANAL", 120f, 430f, labelPaint)
        canvas.drawText(weeklyVolume, 120f, 520f, bigNumPaint)

        canvas.drawText("RACHA", 120f, 650f, labelPaint)
        canvas.drawText("${streakDays}d", 120f, 740f, goldPaint)

        canvas.drawText("SESIONES", 440f, 650f, labelPaint)
        canvas.drawText("$workouts", 440f, 740f, bigNumPaint)

        canvas.drawText("RÉCORDS", 740f, 650f, labelPaint)
        canvas.drawText("$prs", 740f, 740f, bigNumPaint)

        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "gymlog_stats_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }
}

