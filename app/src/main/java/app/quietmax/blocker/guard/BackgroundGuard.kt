package app.quietmax.blocker.guard

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockPreferences

/**
 * Режим без компьютера: убивает фоновые процессы цели,
 * когда она не впереди. Работает без Device Owner.
 *
 * Требует «Доступ к использованию данных» (Usage Access).
 */
object BackgroundGuard {

    fun isUsageAccessGranted(context: Context): Boolean {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return false
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            now - 60_000,
            now,
        )
        // Если статистика пустая — доступа нет
        return stats != null && stats.isNotEmpty()
    }

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // фолбэк: информировать о доступе к приложениям
            val appSettings = Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(appSettings)
        }
    }

    /**
     * Если цель не впереди — снимает её из фона.
     * @return true, если был вызван kill
     */
    fun killTargetIfInBackground(context: Context): Boolean {
        if (!BlockPreferences.isBlockRequested(context)) return false
        if (BlockPreferences.isDeviceOwnerMode(context)) return false

        val target = AppConfig.TARGET_PACKAGE
        if (!isPackageInstalled(context, target)) return false
        if (isTargetInForeground(context, target)) return false

        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.killBackgroundProcesses(target)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun isPackageInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }

    private fun isTargetInForeground(context: Context, pkg: String): Boolean {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return false
        val now = System.currentTimeMillis()
        val end = if (Build.VERSION.SDK_INT >= 23) now else now
        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            end - 5 * 60_000,
            end,
        ) ?: return false

        var latest: android.app.usage.UsageStats? = null
        for (s in stats) {
            if (s.packageName != pkg) continue
            if (latest == null || s.lastTimeUsed > latest.lastTimeUsed) {
                latest = s
            }
        }
        if (latest == null) return false
        // lastTimeUsed недавно → почти наверняка впереди / недавно была
        return now - latest.lastTimeUsed < 15_000
    }
}
