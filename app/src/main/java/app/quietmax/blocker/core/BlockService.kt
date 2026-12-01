package app.quietmax.blocker.core

import android.content.Context
import app.quietmax.blocker.config.AppConfig

/**
 * Единая точка входа для переключения блокировки
 * и авто-повтора после загрузки / установки цели.
 *
 * После Device Owner приложение само держит фон мессенджера
 * выключенным: без лишних нажатий, только целевой пакет.
 */
object BlockService {

    /**
     * Если пользователь просил блокировку (или она уже включена по умолчанию
     * после Device Owner), есть DO и цель установлена — применяет блок.
     */
    fun applyIfReady(context: Context) {
        if (!BlockPreferences.isBlockRequested(context)) return
        val controller = BlockController(context)
        if (!controller.isDeviceOwner()) return
        if (!controller.isTargetInstalled()) return
        try {
            controller.applyBlock(block = true)
        } catch (_: Throwable) {
            // следующий onResume / receiver повторит
        }
    }

    /**
     * Полный цикл «в одиночку»: включает флаг и сразу блокирует фон цели.
     * @return null при успехе, иначе исключение для диалога
     */
    fun enableBlocking(context: Context): Throwable? {
        return try {
            val controller = BlockController(context)
            if (!controller.isDeviceOwner()) {
                return IllegalStateException(
                    "Сначала назначьте приложение владельцем устройства через ADB."
                )
            }
            if (controller.isTargetInstalled()) {
                controller.applyBlock(block = true)
            }
            BlockPreferences.setBlockRequested(context, true)
            null
        } catch (t: Throwable) {
            t
        }
    }

    fun disableBlocking(context: Context): Throwable? {
        return try {
            val controller = BlockController(context)
            if (!controller.isDeviceOwner()) {
                return IllegalStateException(
                    "Сначала назначьте приложение владельцем устройства через ADB."
                )
            }
            if (controller.isTargetInstalled()) {
                controller.applyBlock(block = false)
            }
            BlockPreferences.setBlockRequested(context, false)
            null
        } catch (t: Throwable) {
            t
        }
    }

    /**
     * Старый API для кнопок: true — включить блок, false — снять.
     */
    fun setBlock(context: Context, block: Boolean): Throwable? =
        if (block) enableBlocking(context) else disableBlocking(context)

    /**
     * Вызывается, когда приложение стало Device Owner:
     * сразу включает блок фона цели, чтобы работало «в одиночку».
     */
    fun onDeviceOwnerGranted(context: Context) {
        BlockPreferences.setBlockRequested(context, true)
        applyIfReady(context)
    }
}
