package app.quietmax.blocker.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import app.quietmax.blocker.core.BlockService

/**
 * Приёмник Device Owner.
 * Как только приложение назначено владельцем — само включает
 * блокировку фона мессенджера MAX (ru.oneme.app).
 */
class MaxBlockAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        BlockService.onDeviceOwnerGranted(context)
    }
}
