package app.quietmax.blocker.guard

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.quietmax.blocker.MainActivity
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockPreferences

/**
 * 1) Блокирует вход в MAX: окно мессенджера → HOME + kill (+ наш экран).
 * 2) Авто-нажимает «Принудительно остановить» в карточке приложения.
 */
class MaxBlockAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastBlockAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return

        // — авто force-stop —
        if (BlockPreferences.isForceStopPending(this)) {
            val isSettings = pkg.contains("settings", true) ||
                pkg.contains("transsion", true) ||
                pkg == "com.android.settings" ||
                pkg.contains("launcher", true)
            if (isSettings) {
                if (tryAutoForceStop()) {
                    BlockPreferences.setForceStopPending(this, false)
                    goHome()
                    BackgroundGuard.killTargetBackground(this)
                }
            }
        }

        // — блок входа в MAX —
        if (pkg != AppConfig.TARGET_PACKAGE) return
        if (!BlockPreferences.isBlockRequested(this)) return
        if (!BlockPreferences.isEntryBlockEnabled(this)) return
        if (BlockPreferences.isDeviceOwnerMode(this)) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED,
            -> blockNow()
        }
    }

    override fun onInterrupt() = Unit

    private fun blockNow() {
        val now = System.currentTimeMillis()
        if (now - lastBlockAt < 250) return
        lastBlockAt = now

        try {
            val am = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
            am.killBackgroundProcesses(AppConfig.TARGET_PACKAGE)
            handler.postDelayed({
                try {
                    if (BlockPreferences.isBlockRequested(this@MaxBlockAccessibilityService)) {
                        am.killBackgroundProcesses(AppConfig.TARGET_PACKAGE)
                    }
                } catch (_: Exception) {
                }
            }, 50)
            handler.postDelayed({
                try {
                    if (BlockPreferences.isBlockRequested(this@MaxBlockAccessibilityService)) {
                        am.killBackgroundProcesses(AppConfig.TARGET_PACKAGE)
                    }
                } catch (_: Exception) {
                }
            }, 150)
        } catch (_: Exception) {
        }

        // 1) HOME
        try {
            performGlobalAction(GLOBAL_ACTION_HOME)
        } catch (_: Exception) {
        }

        // 2) ещё раз HOME через intent (Transsion sometimes ignores global action)
        handler.postDelayed({
            try {
                startActivity(
                    Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }, 80)

        // 3) наш экран поверх — чтобы точно не остались в MAX
        handler.postDelayed({
            try {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
            try {
                val am = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
                am.killBackgroundProcesses(AppConfig.TARGET_PACKAGE)
            } catch (_: Exception) {
            }
        }, 160)
    }

    private fun goHome() {
        try {
            performGlobalAction(GLOBAL_ACTION_HOME)
        } catch (_: Exception) {
        }
        handler.postDelayed({
            try {
                startActivity(
                    Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }, 80)
    }

    private fun tryAutoForceStop(): Boolean {
        val root = rootInActiveWindow ?: return false
        return clickForceStop(root) || confirmDialog(root)
    }

    private fun clickForceStop(node: AccessibilityNodeInfo): Boolean {
        val text = ((node.text?.toString() ?: "") + " " +
            (node.contentDescription?.toString() ?: "")).lowercase()

        val matched = text.contains("force stop") ||
            text.contains("force-stop") ||
            text.contains("принудительно остановить") ||
            text.contains("принудительная остановка") ||
            text.contains("остановить принудительно")

        if (matched) {
            if (node.isClickable) {
                return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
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
        return false
    }

    private fun confirmDialog(root: AccessibilityNodeInfo): Boolean {
        val okLabels = setOf("ok", "okay", "хорошо", "да", "force stop", "остановить", "принудительно остановить")
        fun walk(node: AccessibilityNodeInfo): Boolean {
            val t = (node.text?.toString() ?: node.contentDescription?.toString() ?: "")
                .trim().lowercase()
            if (t in okLabels && node.isClickable) {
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
