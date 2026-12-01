package app.quietmax.blocker.guard

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockPreferences

/**
 * Не даёт **зайти** в MAX: как только окно мессенджера появляется —
 * сразу сворачивает на главный экран и снимает фоновый процесс.
 *
 * Работает без ADB. Включается один раз:
 * Настройки → Специальные возможности → Тихий режим.
 */
class MaxBlockAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!BlockPreferences.isBlockRequested(this)) return
        if (BlockPreferences.isDeviceOwnerMode(this)) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg != AppConfig.TARGET_PACKAGE) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED,
            -> blockNow()
        }
    }

    override fun onInterrupt() {
        // noop
    }

    private fun blockNow() {
        try {
            // сразу на главный — «зайти» не получится
            performGlobalAction(GLOBAL_ACTION_HOME)
        } catch (_: Exception) {
        }
        try {
            val am = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
            am.killBackgroundProcesses(AppConfig.TARGET_PACKAGE)
        } catch (_: Exception) {
        }
    }

    companion object {
        fun isEnabled(context: android.content.Context): Boolean {
            val expected = context.packageName + "/" +
                MaxBlockAccessibilityService::class.java.name
            val enabled = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
