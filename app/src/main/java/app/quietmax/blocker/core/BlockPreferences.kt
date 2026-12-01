package app.quietmax.blocker.core

import android.content.Context
import app.quietmax.blocker.config.AppConfig

/**
 * Локальное состояние:
 * - requested — пользователь хочет блокировку
 * - deviceOwnerMode — «полный» режим через ADB (иначе — работа без компьютера)
 */
object BlockPreferences {

    private const val KEY_DEVICE_OWNER_MODE = "device_owner_mode"
    private const val KEY_FORCE_STOP_PENDING = "force_stop_pending"

    fun isBlockRequested(context: Context): Boolean =
        prefs(context).getBoolean(AppConfig.KEY_BLOCK_REQUESTED, false)

    fun setBlockRequested(context: Context, requested: Boolean) {
        prefs(context).edit()
            .putBoolean(AppConfig.KEY_BLOCK_REQUESTED, requested)
            .apply()
    }

    /** true = ждём, пока accessibility сам нажмёт Force stop в настройках MAX. */
    fun isForceStopPending(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FORCE_STOP_PENDING, false)

    fun setForceStopPending(context: Context, pending: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_FORCE_STOP_PENDING, pending)
            .apply()
    }

    /** true = режим Device Owner (ADB); false = режим без компьютера. */
    fun isDeviceOwnerMode(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DEVICE_OWNER_MODE, false)

    fun setDeviceOwnerMode(context: Context, enabled: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_DEVICE_OWNER_MODE, enabled)
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(AppConfig.PREFS_NAME, Context.MODE_PRIVATE)
}
