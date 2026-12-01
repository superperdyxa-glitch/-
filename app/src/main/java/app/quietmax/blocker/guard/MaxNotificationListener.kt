package app.quietmax.blocker.guard

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockPreferences

/**
 * Гасит уведомления MAX, когда включена блокировка без Device Owner.
 * Включается пользователем: Слушатели уведомлений → Тихий режим.
 */
class MaxNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName != AppConfig.TARGET_PACKAGE) return
        if (!BlockPreferences.isBlockRequested(this)) return
        if (BlockPreferences.isDeviceOwnerMode(this)) return
        try {
            cancelNotification(sbn.key)
        } catch (_: Exception) {
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        // снять уже висящие
        if (!BlockPreferences.isBlockRequested(this)) return
        if (BlockPreferences.isDeviceOwnerMode(this)) return
        try {
            activeNotifications?.forEach { sbn ->
                if (sbn.packageName == AppConfig.TARGET_PACKAGE) {
                    cancelNotification(sbn.key)
                }
            }
        } catch (_: Exception) {
        }
    }
}
