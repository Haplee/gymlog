package com.franvi.gymlog

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import com.franvi.gymlog.platform.BootReminderReceiver
import com.franvi.gymlog.platform.GymLogWidgetStore
import com.franvi.gymlog.platform.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ReminderSchedulingTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences(GymLogWidgetStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun scheduleDaily_persistsEnabledAndClampsTimes() {
        ReminderScheduler.scheduleDaily(context, hour = 31, minute = -5)

        val (enabled, hour, minute) = GymLogWidgetStore.reminderSchedule(context)
        assertTrue(enabled)
        assertTrue(GymLogWidgetStore.isReminderEnabled(context))
        assertEquals(23, hour)
        assertEquals(0, minute)
    }

    @Test
    fun cancel_persistsDisabledAndKeepsLastTimes() {
        ReminderScheduler.scheduleDaily(context, 6, 45)
        ReminderScheduler.cancel(context)

        val (enabled, hour, minute) = GymLogWidgetStore.reminderSchedule(context)
        assertFalse(enabled)
        assertFalse(GymLogWidgetStore.isReminderEnabled(context))
        assertEquals(6, hour)
        assertEquals(45, minute)
    }

    @Test
    fun bootReceiver_doesNothingWhenReminderDisabled() {
        ReminderScheduler.cancel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = shadowOf(alarmManager)

        BootReminderReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))

        assertTrue(shadowAlarm.scheduledAlarms.isEmpty())
        assertFalse(GymLogWidgetStore.isReminderEnabled(context))
    }

    @Test
    fun bootReceiver_reschedulesDailyAlarmWhenEnabled() {
        ReminderScheduler.cancel(context)
        GymLogWidgetStore.saveReminderSchedule(context, enabled = true, hour = 7, minute = 30)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarm = shadowOf(alarmManager)
        assertTrue(shadowAlarm.scheduledAlarms.isEmpty())

        BootReminderReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))

        assertEquals(1, shadowAlarm.scheduledAlarms.size)
        val (enabled, hour, minute) = GymLogWidgetStore.reminderSchedule(context)
        assertTrue(enabled)
        assertEquals(7, hour)
        assertEquals(30, minute)
    }
}
