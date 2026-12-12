package com.example.animescreensaver.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        NotificationStore.add(this, sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        NotificationStore.remove(this, sbn.key)
    }

    override fun onListenerDisconnected() {
        // Android may reconnect automatically.
        super.onListenerDisconnected()
    }
}
