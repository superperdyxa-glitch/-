package app.quietmax.blocker.guard

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockPreferences

/**
 * Режим без компьютера — гасит фон MAX.
 * [powerKill] — агрессивный «залп» kill при нажатии кнопки.
 */
object BackgroundGuard {

    data class PowerKillResult(
        val killCalls: Int,
        val targetInstalled: Boolean,
        val note: String,
    )

    /**
     * Kill фона: несколько выстрелов подряд, чтобы MAX не успел ожить после job.
     */
    fun killTargetBackground(context: Context): Boolean {
        if (!BlockPreferences.isBlockRequested(context)) return false
        if (BlockPreferences.isDeviceOwnerMode(context)) return false

        val target = AppConfig.TARGET_PACKAGE
        if (!isPackageInstalled(context, target)) return false

        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.killBackgroundProcesses(target)
            val handler = Handler(Looper.getMainLooper())
            handler.postDelayed({
                try {
                    if (BlockPreferences.isBlockRequested(context)) {
                        am.killBackgroundProcesses(target)
                    }
                } catch (_: Exception) {
                }
            }, 70)
            handler.postDelayed({
                try {
                    if (BlockPreferences.isBlockRequested(context)) {
                        am.killBackgroundProcesses(target)
                    }
                } catch (_: Exception) {
                }
            }, 180)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Агрессивный залп: несколько kill подряд + повтор через паузы.
     * Job'ы и push чужого приложения отменить обычное приложение не может —
     * это ограничение Android (нужен Device Owner / shell).
     */
    fun powerKill(context: Context, onDone: (PowerKillResult) -> Unit) {
        val target = AppConfig.TARGET_PACKAGE
        if (!isPackageInstalled(context, target)) {
            onDone(
                PowerKillResult(
                    killCalls = 0,
                    targetInstalled = false,
                    note = "Пакет не установлен",
                )
            )
            return
        }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        var calls = 0
        val handler = Handler(Looper.getMainLooper())
        // 6 залпов с паузой 250 мс — шанс поймать окно после job
        val total = 6
        val step = object : Runnable {
            override fun run() {
                try {
                    am.killBackgroundProcesses(target)
                    calls++
                } catch (_: Exception) {
                }
                if (calls < total) {
                    handler.postDelayed(this, 250L)
                } else {
                    onDone(
                        PowerKillResult(
                            killCalls = calls,
                            targetInstalled = true,
                            note = "Выполнено $calls kill-вызовов. " +
                                "Job'ы и push Android сам не отменит — " +
                                "для полной блокировки нужен Device Owner (ADB).",
                        )
                    )
                }
            }
        }
        handler.post(step)
    }

    /** Открывает карточку приложения — там «Принудительно остановить». */
    fun openTargetAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${AppConfig.TARGET_PACKAGE}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    /**
     * Ограничение фоновых данных MAX (где поддерживается OEM).
     * Не гарантирует 0% трафика — полный запрет сети только через Device Owner / firewall.
     */
    fun openTargetDataUsage(context: Context) {
        val attempts = listOf(
            Intent(Settings.ACTION_DATA_USAGE_SETTINGS),
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${AppConfig.TARGET_PACKAGE}"),
            ),
        )
        for (intent in attempts) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Exception) {
            }
        }
    }

    /** Открывает слушатель уведомлений (гашение пушей MAX). */
    fun openNotificationListenerSettings(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    fun isPackageInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }

    fun killTargetIfInBackground(context: Context): Boolean = killTargetBackground(context)

    fun isUsageAccessGranted(context: Context): Boolean = true

    fun openUsageAccessSettings(context: Context) {
        // не используется
    }
}
