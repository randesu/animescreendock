package com.example.animescreensaver.notifications

import android.content.Context
import android.content.Intent
import android.service.notification.StatusBarNotification

object NotificationStore {
    private const val ACTION_CHANGED = "com.example.animescreensaver.NOTIFICATIONS_CHANGED"

    private val items = LinkedHashMap<String, NotificationItem>()

    @Synchronized
    fun add(context: Context, sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val pm = context.packageManager

        val appName = try {
            val appInfo = pm.getApplicationInfo(sbn.packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            sbn.packageName
        }

        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = (
            extras.getCharSequence("android.text")
                ?: extras.getCharSequence("android.bigText")
        )?.toString().orEmpty()

        items[sbn.key] = NotificationItem(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appName,
            title = title,
            text = text,
            timestamp = sbn.postTime
        )

        broadcast(context)
    }

    @Synchronized
    fun remove(context: Context, key: String) {
        items.remove(key)
        broadcast(context)
    }

    @Synchronized
    fun all(): List<NotificationItem> =
        items.values.sortedByDescending { it.timestamp }

    private fun broadcast(context: Context) {
        context.sendBroadcast(Intent(ACTION_CHANGED).setPackage(context.packageName))
    }

    fun action(): String = ACTION_CHANGED
}
