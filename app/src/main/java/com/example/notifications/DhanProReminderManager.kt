package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DhanProReminderManager {
    private const val TAG = "DhanProReminder"
    const val CHANNEL_ID = "dhanpro_reminders"
    private const val CHANNEL_NAME = "Pengingat Produktivitas DhanPro"
    private const val CHANNEL_DESC = "Pengingat harian dan notifikasi jadwal tugas DhanPro"

    private const val DAILY_REQUEST_CODE = 9001
    private const val DAILY_NOTIFICATION_ID = 9001
    private const val TEST_NOTIFICATION_ID = 9002

    const val EXTRA_TITLE = "extra_reminder_title"
    const val EXTRA_BODY = "extra_reminder_body"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

    private val TIME_REGEX = Regex("""(\d{1,2})[:.](\d{2})""")

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = CHANNEL_DESC
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun parseStartTime(timeSlot: String): Pair<Int, Int>? {
        val startPart = timeSlot.substringBefore("-").trim()
        val match = TIME_REGEX.find(startPart) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }

    fun computeNextDailyTriggerMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    fun computeTaskTriggerMillis(
        dateKey: String,
        timeSlot: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long {
        val parsedDate = try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(dateKey)
        } catch (_: Exception) {
            null
        } ?: return 0L

        val (hour, minute) = parseStartTime(timeSlot) ?: (9 to 0)
        val startCal = Calendar.getInstance().apply {
            time = parsedDate
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMillis = startCal.timeInMillis
        val reminderMillis = startMillis - 15L * 60L * 1000L

        return when {
            reminderMillis > nowMillis -> reminderMillis
            startMillis > nowMillis -> nowMillis + 10_000L
            else -> 0L
        }
    }

    fun formatTime(hour: Int, minute: Int): String {
        return String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    }

    fun scheduleDailyReminder(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int,
    ) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildReceiverPendingIntent(
            context = context,
            requestCode = DAILY_REQUEST_CODE,
            notificationId = DAILY_NOTIFICATION_ID,
            title = "Waktunya Fokus di DhanPro",
            body = "Cek jadwal tugas, roadmap belajar, dan catatan produktif Anda hari ini.",
        )

        alarmManager.cancel(pendingIntent)
        if (!enabled) return

        val triggerAt = computeNextDailyTriggerMillis(hour, minute)
        try {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                AlarmManager.INTERVAL_DAY,
                pendingIntent,
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Failed to schedule daily reminder", e)
        }
    }

    fun scheduleTaskReminder(
        context: Context,
        todoId: String,
        title: String,
        dateKey: String,
        timeSlot: String,
    ): Boolean {
        if (todoId.isBlank()) return false
        ensureChannel(context)
        val triggerAt = computeTaskTriggerMillis(dateKey, timeSlot)
        if (triggerAt <= 0L) {
            return false
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val requestCode = requestCodeForTodo(todoId)
        val pendingIntent = buildReceiverPendingIntent(
            context = context,
            requestCode = requestCode,
            notificationId = requestCode,
            title = "Pengingat Jadwal: $title",
            body = "Sesi dijadwalkan ($timeSlot) pada $dateKey. Tetap fokus dengan DhanPro!",
        )

        return try {
            alarmManager.cancel(pendingIntent)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent,
            )
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Failed to schedule task reminder for $todoId", e)
            false
        }
    }

    fun cancelTaskReminder(context: Context, todoId: String) {
        if (todoId.isBlank()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = requestCodeForTodo(todoId)
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun sendTestNotification(context: Context): Boolean {
        if (!canPostNotifications(context)) return false
        postNotification(
            context = context,
            notificationId = TEST_NOTIFICATION_ID,
            title = "Pengingat DhanPro Aktif",
            body = "Notifikasi produktivitas siap mengingatkan jadwal belajar & target kerja Anda.",
        )
        return true
    }

    fun postNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
    ) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_dhanpro)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission rejected at notify time", e)
        }
    }

    private fun buildReceiverPendingIntent(
        context: Context,
        requestCode: Int,
        notificationId: Int,
        title: String,
        body: String,
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun requestCodeForTodo(todoId: String): Int {
        // Stable non-colliding positive code outside daily/test codes
        return 10_000 + (todoId.hashCode() and 0x0FFF_FFFF) % 1_000_000
    }
}
