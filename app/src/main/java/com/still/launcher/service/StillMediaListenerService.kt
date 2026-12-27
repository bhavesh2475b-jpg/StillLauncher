package com.still.launcher.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.still.launcher.StillApplication

/**
 * Privacy-first NotificationListenerService registered solely so MediaSessionManager
 * can grant Still access to active media sessions for the Home screen Music Widget.
 * Notifications themselves are never read, inspected, or stored.
 */
class StillMediaListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        (application as? StillApplication)?.mediaRepository?.refresh()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        (application as? StillApplication)?.mediaRepository?.refresh()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Intentionally ignored — Still does not read or store notification content.
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // Intentionally ignored.
    }
}
