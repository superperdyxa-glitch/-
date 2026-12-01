package app.quietmax.blocker.core

import android.content.Context
import app.quietmax.blocker.config.AppConfig

/** Локальное состояние: хочет ли пользователь блокировку. */
object BlockPreferences {

    fun isBlockRequested(context: Context): Boolean =
        context.getSharedPreferences(AppConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(AppConfig.KEY_BLOCK_REQUESTED, false)

    fun setBlockRequested(context: Context, requested: Boolean) {
        context.getSharedPreferences(AppConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(AppConfig.KEY_BLOCK_REQUESTED, requested)
            .apply()
    }
}
