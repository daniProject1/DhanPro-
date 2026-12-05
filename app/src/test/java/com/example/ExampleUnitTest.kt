package com.example

import com.example.notifications.DhanProReminderManager
import com.example.util.DateHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {
    @Test
    fun parseStartTime_handlesValidAndFlexibleSlots() {
        assertEquals(9 to 30, DhanProReminderManager.parseStartTime("09:30 - 11:00"))
        assertEquals(14 to 5, DhanProReminderManager.parseStartTime("14.05"))
        assertNull(DhanProReminderManager.parseStartTime("Fleksibel"))
        assertNull(DhanProReminderManager.parseStartTime("25:00 - 26:00"))
    }

    @Test
    fun computeNextDailyTriggerMillis_rollsToNextDayIfPassed() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val futureSameDay = DhanProReminderManager.computeNextDailyTriggerMillis(12, 30, nowCal.timeInMillis)
        val futureCal = Calendar.getInstance().apply { timeInMillis = futureSameDay }
        assertEquals(10, futureCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(12, futureCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, futureCal.get(Calendar.MINUTE))

        val nextDayTrigger = DhanProReminderManager.computeNextDailyTriggerMillis(8, 0, nowCal.timeInMillis)
        val nextDayCal = Calendar.getInstance().apply { timeInMillis = nextDayTrigger }
        assertEquals(11, nextDayCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, nextDayCal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun computeTaskTriggerMillis_schedulesFifteenMinutesBefore() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val trigger = DhanProReminderManager.computeTaskTriggerMillis(
            dateKey = "2026-05-10",
            timeSlot = "09:00 - 10:00",
            nowMillis = nowCal.timeInMillis,
        )
        val triggerCal = Calendar.getInstance().apply { timeInMillis = trigger }
        assertEquals(8, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, triggerCal.get(Calendar.MINUTE))

        val pastTrigger = DhanProReminderManager.computeTaskTriggerMillis(
            dateKey = "2026-05-10",
            timeSlot = "07:00 - 07:30",
            nowMillis = nowCal.timeInMillis,
        )
        assertEquals(0L, pastTrigger)
    }

    @Test
    fun dateHelper_countdownBadge_formatsToday() {
        val today = DateHelper.todayKey()
        assertEquals("Hari ini", DateHelper.formatCountdownBadge(today))
        val tomorrow = DateHelper.addDays(today, 1)
        assertTrue(DateHelper.formatCountdownBadge(tomorrow) == "H-1")
    }
}
