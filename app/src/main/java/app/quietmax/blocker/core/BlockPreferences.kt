package app.quietmax.blocker.core

import android.content.Context
import app.quietmax.blocker.config.AppConfig

/**
 * Локальное состояние:
 * - requested — блокировка фона/данных включена
 * - entryBlock — ограничение входа (accessibility) включено
 * - deviceOwnerMode — режим Device Owner (ADB)
 */
object BlockPreferences {

    private const val KEY_DEVICE_OWNER_MODE = "device_owner_mode"
    private const val KEY_FORCE_STOP_PENDING = "force_stop_pending"
    private const val KEY_ENTRY_BLOCK = "entry_block_enabled"

    fun isBlockRequested(context: Context): Boolean =
        prefs(context).getBoolean(AppConfig.KEY_BLOCK_REQUESTED, false)

    fun setBlockRequested(context: Context, requested: Boolean) {
        prefs(context).edit()
            .putBoolean(AppConfig.KEY_BLOCK_REQUESTED, requested)
            .apply()
        // при включении блока вход тоже включаем по умолчанию
        if (requested && !isEntryBlockEnabled(context)) {
            // не перезаписываем явно выключенное
        }
        if (requested && !prefs(context).contains(KEY_ENTRY_BLOCK)) {
            setEntryBlockEnabled(context, true)
        }
    }

    /** Ограничение входа: accessibility не даёт открыть MAX. */
    fun isEntryBlockEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENTRY_BLOCK, true)

    fun setEntryBlockEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_ENTRY_BLOCK, enabled)
            .apply()
    }

    fun isForceStopPending(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FORCE_STOP_PENDING, false)

    fun setForceStopPending(context: Context, pending: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_FORCE_STOP_PENDING, pending)
            .apply()
    }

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
