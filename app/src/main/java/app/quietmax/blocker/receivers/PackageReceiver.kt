package app.quietmax.blocker.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockService

/** Если цель установилась/обновилась — сразу блокирует (при включённом флаге). */
class PackageReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_PACKAGE_ADDED,
            Intent.ACTION_PACKAGE_REPLACED,
            -> {
                val pkg = intent.data?.schemeSpecificPart
                if (pkg == AppConfig.TARGET_PACKAGE) {
                    BlockService.applyIfReady(context)
                }
            }
        }
    }
}
