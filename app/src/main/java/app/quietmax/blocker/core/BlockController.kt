package app.quietmax.blocker.core

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import app.quietmax.blocker.admin.MaxBlockAdminReceiver
import app.quietmax.blocker.config.AppConfig

/**
 * Работа с Device Owner: проверка прав и блокировка/разблокировка цели.
 *
 * Блокировка — системная (suspend + hide + block uninstall),
 * поэтому фоновые процессы цели останавливает сам Android.
 */
class BlockController(private val context: Context) {

    private val dpm: DevicePolicyManager
        get() = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    private val adminComponent: ComponentName
        get() = ComponentName(context, MaxBlockAdminReceiver::class.java)

    fun isDeviceOwner(): Boolean =
        dpm.isDeviceOwnerApp(context.packageName)

    fun isTargetInstalled(): Boolean = try {
        context.packageManager.getPackageInfo(AppConfig.TARGET_PACKAGE, 0)
        true
    } catch (_: Exception) {
        false
    }

    fun isTargetBlocked(): Boolean {
        if (!isDeviceOwner() || !isTargetInstalled()) return false
        return try {
            dpm.isApplicationHidden(adminComponent, AppConfig.TARGET_PACKAGE) ||
                dpm.isPackageSuspended(adminComponent, AppConfig.TARGET_PACKAGE)
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Применяет или снимает блокировку.
     * @throws SecurityException / IllegalStateException при отказе системы
     */
    fun applyBlock(block: Boolean) {
        val target = AppConfig.TARGET_PACKAGE
        if (!isDeviceOwner()) {
            throw IllegalStateException("Сначала назначьте приложение владельцем устройства через ADB.")
        }
        if (!isTargetInstalled()) return

        if (!block) {
            dpm.setApplicationHidden(adminComponent, target, false)
            dpm.setPackagesSuspended(adminComponent, arrayOf(target), false)
            dpm.setUninstallBlocked(adminComponent, target, false)
            return
        }

        dpm.setUninstallBlocked(adminComponent, target, true)

        val failed = dpm.setPackagesSuspended(adminComponent, arrayOf(target), true)
        if (failed != null && failed.isNotEmpty()) {
            throw IllegalStateException("Android не разрешил приостановить ${AppConfig.TARGET_LABEL}.")
        }

        dpm.setApplicationHidden(adminComponent, target, true)
        if (!dpm.isApplicationHidden(adminComponent, target)) {
            throw IllegalStateException("Android не разрешил отключить ${AppConfig.TARGET_LABEL}.")
        }
    }
}
