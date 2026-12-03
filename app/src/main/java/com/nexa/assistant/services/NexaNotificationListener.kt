package com.nexa.assistant.services

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.CopyOnWriteArrayList

data class NotifItem(val app: String, val title: String, val text: String, val time: Long)

/** Collects recent notifications so the assistant can read them (only if the user gave Notification access). */
class NexaNotificationListener : NotificationListenerService() {

    companion object {
        val recent = CopyOnWriteArrayList<NotifItem>()
        @Volatile
        var connected = false
    }

    override fun onListenerConnected() {
        connected = true
        try {
            activeNotifications?.forEach { add(it) }
        } catch (_: Exception) {
        }
    }

    override fun onListenerDisconnected() {
        connected = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        add(sbn)
    }

    private fun add(sbn: StatusBarNotification) {
        try {
            if (sbn.packageName == packageName) return
            val n = sbn.notification ?: return
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
            val extras = n.extras ?: return
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            if (title.isBlank() && text.isBlank()) return
            val label = try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
            } catch (_: Exception) {
                sbn.packageName
            }
            recent.add(NotifItem(label, title, text, sbn.postTime))
            while (recent.size > 50) recent.removeAt(0)
        } catch (_: Exception) {
        }
    }
}
