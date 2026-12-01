package app.quietmax.blocker.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.quietmax.blocker.core.BlockService

/** После загрузки / обновления — восстанавливает блок (DO или режим без компа). */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                BlockService.autoSetup(context)
                BlockService.applyIfReady(context)
            }
        }
    }
}
