package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(DhanProReminderManager.EXTRA_TITLE)
            ?: "Pengingat DhanPro"
        val body = intent.getStringExtra(DhanProReminderManager.EXTRA_BODY)
            ?: "Saatnya melanjutkan target dan jadwal Anda di DhanPro."
        val notificationId = intent.getIntExtra(
            DhanProReminderManager.EXTRA_NOTIFICATION_ID,
            9001,
        )
        DhanProReminderManager.postNotification(
            context = context.applicationContext,
            notificationId = notificationId,
            title = title,
            body = body,
        )
    }
}
