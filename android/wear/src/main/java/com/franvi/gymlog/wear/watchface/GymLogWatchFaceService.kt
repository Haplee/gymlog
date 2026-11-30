package com.franvi.gymlog.wear.watchface

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.wear.watchface.WatchFaceService
import androidx.wear.watchface.renderer.CanvasRenderer
import androidx.wear.watchface.style.UserStyleSchema
import androidx.wear.watchface.style.UserStyleSetting
import androidx.wear.watchface.style.BooleanUserStyleSetting
import androidx.wear.watchface.style.ListUserStyleSetting
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.rendering.ComplicationRenderer
import kotlinx.coroutines.flow.MutableStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class GymLogWatchFaceService : WatchFaceService() {

    override fun createUserStyleSchema(): UserStyleSchema {
        return UserStyleSchema.Builder()
            .addSetting(
                BooleanUserStyleSetting.Builder("show_seconds")
                    .setTitle("Mostrar segundos")
                    .setDefaultValue(true)
                    .build()
            )
            .addSetting(
                ListUserStyleSetting.Builder("complication_position")
                    .setTitle("Posición complicación")
                    .setEntries(listOf("Arriba", "Abajo", "Izquierda", "Derecha"))
                    .setDefaultValue(1)
                    .build()
            )
            .build()
    }

    override fun createRenderer(
        watchState: WatchFaceService.WatchState,
        complicationRenderer: ComplicationRenderer,
        currentUserStyle: androidx.wear.watchface.style.UserStyle
    ): Renderer {
        return CanvasRenderer(
            watchState,
            complicationRenderer,
            currentUserStyle
        ) { canvas, bounds, zonedDateTime ->
            drawWatchFace(canvas, bounds, zonedDateTime)
        }
    }

    private fun drawWatchFace(canvas: Canvas, bounds: Rect, zonedDateTime: java.time.ZonedDateTime) {
        val centerX = bounds.centerX().toFloat()
        val centerY = bounds.centerY().toFloat()
        val radius = (min(bounds.width(), bounds.height()) / 2f) * 0.9f

        // Background
        val bgPaint = Paint().apply {
            color = Color.parseColor("#0A0A0A")
            style = Paint.Style.FILL
        }
        canvas.drawRect(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat(), bgPaint)

        // Outer circle
        val circlePaint = Paint().apply {
            color = Color.parseColor("#1E1E1E")
            style = Paint.Style.STROKE
            strokeWidth = 4f
            isAntiAlias = true
        }
        canvas.drawCircle(centerX, centerY, radius, circlePaint)

        // Accent circle
        val accentPaint = Paint().apply {
            color = Color.parseColor("#FACC15")
            style = Paint.Style.STROKE
            strokeWidth = 2f
            isAntiAlias = true
        }
        canvas.drawCircle(centerX, centerY, radius * 0.95f, accentPaint)

        // Time text
        val timeFormat = if (showSeconds(zonedDateTime)) "HH:mm:ss" else "HH:mm"
        val timeText = SimpleDateFormat(timeFormat, Locale.getDefault()).apply {
            timeZone = zonedDateTime.zone.toZoneId().rules.getOffset(java.time.Instant.now())
        }.format(Date(zonedDateTime.toInstant().toEpochMilli()))

        val timePaint = Paint().apply {
            color = Color.WHITE
            textSize = radius * 0.35f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        val textBounds = Rect()
        timePaint.getTextBounds(timeText, 0, timeText.length, textBounds)
        canvas.drawText(timeText, centerX, centerY + textBounds.height() / 2f, timePaint)

        // GymLog label
        val labelPaint = Paint().apply {
            color = Color.parseColor("#FACC15")
            textSize = radius * 0.12f
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("GYMLOG", centerX, centerY + radius * 0.55f, labelPaint)

        // Date
        val dateText = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(zonedDateTime.toInstant().toEpochMilli()))
        val datePaint = Paint().apply {
            color = Color.parseColor("#888888")
            textSize = radius * 0.09f
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(dateText, centerX, centerY + radius * 0.7f, datePaint)
    }

    private fun showSeconds(zonedDateTime: java.time.ZonedDateTime): Boolean = true
}