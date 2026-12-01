package app.quietmax.blocker.guard

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockPreferences

/**
 * 1) Не даёт зайти в MAX — сворачивает на главный.
 * 2) Авто-нажимает «Принудительно остановить» в карточке приложения,
 *    когда пользователь в приложении нажал «Отменить фон MAX» —
 *    руками в настройках ничего делать не нужно.
 */
class MaxBlockAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val pkg = event.packageName?.toString() ?: return

        // — авто force-stop, если запросили из приложения —
        if (BlockPreferences.isForceStopPending(this)) {
            val looksLikeSettings = pkg.contains("settings", ignoreCase = true) ||
                pkg.contains("launcher", ignoreCase = true) ||
                pkg.contains("transsion", ignoreCase = true) ||
                pkg.contains("vendor", ignoreCase = true)
            if (looksLikeSettings || pkg == "com.android.settings") {
                if (tryAutoForceStop()) {
                    BlockPreferences.setForceStopPending(this, false)
                    try {
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    } catch (_: Exception) {
                    }
                    BackgroundGuard.killTargetBackground(this)
                    return
                }
            }
        }

        // — блок входа в MAX —
        if (!BlockPreferences.isBlockRequested(this)) return
        if (BlockPreferences.isDeviceOwnerMode(this)) return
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
            performGlobalAction(GLOBAL_ACTION_HOME)
        } catch (_: Exception) {
        }
        try {
            val am = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
            am.killBackgroundProcesses(AppConfig.TARGET_PACKAGE)
        } catch (_: Exception) {
        }
    }

    /**
     * Ищет на экране кнопку «Принудительно остановить» / Force stop
     * и нажимает её. true — если нажали (или уже остановлено).
     */
    private fun tryAutoForceStop(): Boolean {
        val root = rootInActiveWindow ?: return false
        return clickForceStop(root) || confirmForceStopDialog(root)
    }

    private fun clickForceStop(node: AccessibilityNodeInfo): Boolean {
        val text = (node.text?.toString() ?: "") + " " +
            (node.contentDescription?.toString() ?: "")
        val lower = text.lowercase()

        val isForceStop = lower.contains("force stop") ||
            lower.contains("принудительн") ||
            lower.contains("остановить приложение") ||
            lower.contains("остановить ") && lower.contains("макс").not() && lower.contains("oneme").not() &&
                (lower.contains("остановить") && !lower.contains("силой остановить") ||
                    lower == "остановить" ||
                    lower.contains("force-stop"))

        // точнее: русские OEM часто пишут «Принудительно остановить»
        val matched = lower.contains("force stop") ||
            lower.contains("force-stop") ||
            lower.contains("принудительно остановить") ||
            lower.contains("принудительная остановка") ||
            lower.contains("остановить принудительно")

        if (matched && node.isClickable) {
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        if (matched && !node.isClickable) {
            // поднимаемся к кликабельному предку
            var p = node.parent
            while (p != null) {
                if (p.isClickable) {
                    return p.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                p = p.parent
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (clickForceStop(child)) return true
        }
        // unused
        @Suppress("UNUSED_EXPRESSION")
        isForceStop
        return false
    }

    /** На некоторых OEM после нажатия спрашивают «ОК / Отмена». */
    private fun confirmForceStopDialog(root: AccessibilityNodeInfo): Boolean {
        val labels = listOf("ok", "okay", "хорошо", "да", "force stop", "остановить")
        fun walk(node: AccessibilityNodeInfo): Boolean {
            val t = (node.text?.toString() ?: node.contentDescription?.toString() ?: "")
                .trim().lowercase()
            if (t in labels && node.isClickable) {
                // не жмём «Отмена»
                if (t == "cancel" || t == "отмена") return false
                return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            for (i in 0 until node.childCount) {
                val c = node.getChild(i) ?: continue
                if (walk(c)) return true
            }
            return false
        }
        return walk(root)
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
