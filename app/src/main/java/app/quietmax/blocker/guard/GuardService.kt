package app.quietmax.blocker.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import app.quietmax.blocker.R
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockPreferences

/**
 * Фоновый страж без Device Owner:
 * периодически гасит фоновые процессы MAX, пока включена блокировка.
 */
class GuardService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            if (!BlockPreferences.isBlockRequested(this@GuardService) ||
                BlockPreferences.isDeviceOwnerMode(this@GuardService)
            ) {
                stopSelf()
                return
            }
            BackgroundGuard.killTargetIfInBackground(this@GuardService)
            handler.postDelayed(this, INTERVAL_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, buildNotification())
        handler.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.guard_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            channel.setShowBadge(false)
            nm.createNotificationChannel(channel)
        }
        val builder = if (android.os.Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle(getString(R.string.guard_notification_title, AppConfig.TARGET_LABEL))
            .setContentText(getString(R.string.guard_notification_text))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_STOP = "app.quietmax.blocker.guard.STOP"
        private const val CHANNEL_ID = "quiet_max_guard"
        private const val NOTIFICATION_ID = 42
        private const val INTERVAL_MS = 5_000L

        fun start(context: Context) {
            val intent = Intent(context, GuardService::class.java)
            try {
                context.startForegroundService(intent)
            } catch (_: Exception) {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, GuardService::class.java).setAction(ACTION_STOP)
            try {
                context.startService(intent)
            } catch (_: Exception) {
                context.stopService(Intent(context, GuardService::class.java))
            }
        }

        fun isRunning(context: Context): Boolean {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            @Suppress("DEPRECATION")
            for (info in am.getRunningServices(50)) {
                if (info.service.className == GuardService::class.java.name) return true
            }
            return false
        }
    }
}
