package com.franvi.gymlog.wear.complication

import android.content.Context
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceService
import androidx.wear.watchface.complications.data.ComplicationDataSourceUpdateRequester

class StopwatchComplicationService : ComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: androidx.wear.watchface.complications.datasource.ComplicationRequest): ComplicationData {
        // Return a simple text complication showing "GymLog"
        return ComplicationData.Builder(ComplicationData.TYPE_SHORT_TEXT)
            .setShortText(ComplicationText.plainText("GymLog"))
            .build()
    }

    override fun onComplicationActivated(complicationId: Int, complicationType: Int) {
        super.onComplicationActivated(complicationId, complicationType)
        // Request updates every second when active
        ComplicationDataSourceUpdateRequester.requestUpdateAll(
            applicationContext,
            this::class.java
        )
    }

    companion object {
        fun requestUpdate(context: Context) {
            ComplicationDataSourceUpdateRequester.requestUpdateAll(
                context,
                StopwatchComplicationService::class.java
            )
        }
    }
}