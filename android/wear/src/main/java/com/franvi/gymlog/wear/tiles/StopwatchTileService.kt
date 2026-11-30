package com.franvi.gymlog.wear.tiles

import android.content.Context
import android.graphics.Color
import androidx.wear.tiles.Tile
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import androidx.wear.tiles.timeline.Timeline
import androidx.wear.tiles.timeline.TimelineBuilders
import androidx.wear.tiles.LayoutElementBuilders
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.Futures

class StopwatchTileService : TileService() {

    override fun onTileRequest(requestParams: androidx.wear.tiles.RequestBuilders.TileRequest): ListenableFuture<Tile> {
        val tile = Tile.Builder()
            .setResourcesVersion("1")
            .setFreshnessIntervalMillis(1000)
            .setTimeline(getTimeline())
            .build()
        return Futures.immediateFuture(tile)
    }

    private fun getTimeline(): Timeline {
        val now = System.currentTimeMillis()
        return Timeline.Builder()
            .addTimelineEntry(
                TimelineBuilders.TimelineEntry.Builder()
                    .setLayout(getTileLayout())
                    .build()
            )
            .build()
    }

    private fun getTileLayout(): LayoutElementBuilders.LayoutElement {
        return LayoutElementBuilders.Box.Builder()
            .setWidth(LayoutElementBuilders.DimensionBuilders.dp(100f))
            .setHeight(LayoutElementBuilders.DimensionBuilders.dp(100f))
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(
                LayoutElementBuilders.Text.Builder("GymLog", LayoutElementBuilders.Text.Builder.FONT_SIZE_LARGE)
                    .setColor(Color.YELLOW)
                    .build()
            )
            .build()
    }

    companion object {
        fun requestUpdate(context: Context) {
            // Tile updates are handled by the system based on freshnessIntervalMillis
        }
    }
}