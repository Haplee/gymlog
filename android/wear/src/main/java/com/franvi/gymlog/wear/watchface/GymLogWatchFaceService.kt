package com.franvi.gymlog.wear.watchface

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.view.SurfaceHolder
import androidx.wear.watchface.CanvasType
import androidx.wear.watchface.ComplicationSlotsManager
import androidx.wear.watchface.Renderer
import androidx.wear.watchface.WatchFace
import androidx.wear.watchface.WatchFaceService
import androidx.wear.watchface.WatchFaceType
import androidx.wear.watchface.WatchState
import androidx.wear.watchface.style.CurrentUserStyleRepository
import androidx.wear.watchface.style.UserStyleSchema
import androidx.wear.watchface.style.UserStyleSetting
import androidx.wear.watchface.style.WatchFaceLayer
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.min

class GymLogWatchFaceService : WatchFaceService() {

    override fun createUserStyleSchema(): UserStyleSchema {
        val showSeconds = UserStyleSetting.BooleanUserStyleSetting(
            id = UserStyleSetting.Id("show_seconds"),
            resources = resources,
            displayNameResourceId = android.R.string.ok,
            descriptionResourceId = android.R.string.ok,
            icon = null,
            affectsWatchFaceLayers = listOf(WatchFaceLayer.BASE),
            defaultValue = true
        )
        return UserStyleSchema(listOf(showSeconds))
    }

    override suspend fun createWatchFace(
        surfaceHolder: SurfaceHolder,
        watchState: WatchState,
        complicationSlotsManager: ComplicationSlotsManager,
        currentUserStyleRepository: CurrentUserStyleRepository
    ): WatchFace {
        val renderer = GymLogCanvasRenderer(
            surfaceHolder = surfaceHolder,
            watchState = watchState,
            currentUserStyleRepository = currentUserStyleRepository
        )
        return WatchFace(WatchFaceType.DIGITAL, renderer)
    }

    private class GymLogCanvasRenderer(
        surfaceHolder: SurfaceHolder,
        watchState: WatchState,
        currentUserStyleRepository: CurrentUserStyleRepository
    ) : Renderer.CanvasRenderer2<GymLogCanvasRenderer.SharedAssets>(
        surfaceHolder = surfaceHolder,
        currentUserStyleRepository = currentUserStyleRepository,
        watchState = watchState,
        canvasType = CanvasType.HARDWARE,
        interactiveDrawModeUpdateDelayMillis = 1000L,
        clearWithBackgroundTintBeforeRenderingHighlightLayer = true
    ) {
        class SharedAssets : Renderer.SharedAssets {
            override fun onDestroy() = Unit
        }

        private val bgPaint = Paint().apply {
            color = Color.parseColor("#0A0A0A")
            style = Paint.Style.FILL
        }
        private val circlePaint = Paint().apply {
            color = Color.parseColor("#1E1E1E")
            style = Paint.Style.STROKE
            strokeWidth = 4f
            isAntiAlias = true
        }
        private val accentPaint = Paint().apply {
            color = Color.parseColor("#FACC15")
            style = Paint.Style.STROKE
            strokeWidth = 2f
            isAntiAlias = true
        }
        private val timePaint = Paint().apply {
            color = Color.WHITE
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        private val formatter = DateTimeFormatter.ofPattern("HH:mm")

        override suspend fun createSharedAssets(): SharedAssets = SharedAssets()

        override fun render(
            canvas: Canvas,
            bounds: Rect,
            zonedDateTime: ZonedDateTime,
            sharedAssets: SharedAssets
        ) {
            val centerX = bounds.centerX().toFloat()
            val centerY = bounds.centerY().toFloat()
            val radius = (min(bounds.width(), bounds.height()) / 2f) * 0.9f

            canvas.drawRect(bounds, bgPaint)
            canvas.drawCircle(centerX, centerY, radius, circlePaint)
            canvas.drawCircle(centerX, centerY, radius * 0.95f, accentPaint)

            timePaint.textSize = radius * 0.35f
            val timeText = formatter.format(zonedDateTime)
            val textOffset = (timePaint.descent() + timePaint.ascent()) / 2f
            canvas.drawText(timeText, centerX, centerY - textOffset, timePaint)
        }

        override fun renderHighlightLayer(
            canvas: Canvas,
            bounds: Rect,
            zonedDateTime: ZonedDateTime,
            sharedAssets: SharedAssets
        ) = Unit
    }
}
