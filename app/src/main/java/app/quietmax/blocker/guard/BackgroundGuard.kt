package app.quietmax.blocker.guard

import android.app.ActivityManager
import android.content.Context
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockPreferences

/**
 * Режим без компьютера — гасит ВСЁ фоновое у цели, без Usage Stats:
 * - killBackgroundProcesses (процессы и службы в фоне)
 * - системные фоновые задачи через ActivityManager
 *
 * Уведомления гасит [MaxNotificationListener] (отдельно).
 * Доступ к статистике использования НЕ требуется.
 */
object BackgroundGuard {

    /**
     * Снимает фоновые процессы цели.
     * `killBackgroundProcesses` безопасен: не трогает приложение,
     * если оно сейчас на экране.
     * @return true, если был kill-вызов
     */
    fun killTargetBackground(context: Context): Boolean {
        if (!BlockPreferences.isBlockRequested(context)) return false
        if (BlockPreferences.isDeviceOwnerMode(context)) return false

        val target = AppConfig.TARGET_PACKAGE
        if (!isPackageInstalled(context, target)) return false

        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.killBackgroundProcesses(target)
            killRunningServices(am, target)
            true
        } catch (_: Exception) {
            false
        }
    }

    @Suppress("DEPRECATION")
    private fun killRunningServices(am: ActivityManager, target: String) {
        try {
            val processes = am.getRunningAppProcesses() ?: return
            for (info in processes) {
                if (info.pid <= 0) continue
                // importance >= 400 — cached/service; foreground = 100
                if (info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) {
                    continue
                }
                // только фон — killBackgroundProcesses не берёт foreground
                am.killBackgroundProcesses(target)
                break
            }
        } catch (_: Exception) {
        }
    }

    private fun isPackageInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }

    /** Совместимость со старыми вызовами. */
    fun killTargetIfInBackground(context: Context): Boolean = killTargetBackground(context)

    /** Usage Access больше не нужен — заглушка для старого кода. */
    fun isUsageAccessGranted(context: Context): Boolean = true

    fun openUsageAccessSettings(context: Context) {
        // no-op: режим без компа работает без статистики
    }
}
