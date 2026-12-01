package app.quietmax.blocker.guard

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockPreferences

/**
 * Гасит ВСЕ уведомления MAX, когда включена блокировка без Device Owner.
 * Включить: Настройки → Уведомления → Доступ к уведомлениям → Тихий режим.
 */
class MaxNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!shouldMute(sbn.packageName)) return
        try {
            cancelNotification(sbn.key)
        } catch (_: Exception) {
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        cancelAllTarget()
    }

    private fun cancelAllTarget() {
        if (!shouldMute(AppConfig.TARGET_PACKAGE)) return
        try {
            activeNotifications?.forEach { sbn ->
                if (sbn.packageName == AppConfig.TARGET_PACKAGE) {
                    cancelNotification(sbn.key)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun shouldMute(pkg: String?): Boolean {
        if (pkg != AppConfig.TARGET_PACKAGE) return false
        if (!BlockPreferences.isBlockRequested(this)) return false
        if (BlockPreferences.isDeviceOwnerMode(this)) return false
        return true
    }
}
