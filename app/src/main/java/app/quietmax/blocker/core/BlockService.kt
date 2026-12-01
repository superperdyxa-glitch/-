package app.quietmax.blocker.core

import android.content.Context
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.guard.BackgroundGuard
import app.quietmax.blocker.guard.GuardService

/**
 * Общий вход для кнопок и receiver'ов.
 *
 * **Основной режим — без компьютера:** убивает фон MAX (процессы/службы)
 * и не требует ADB, Usage Stats и прочего.
 * Device Owner (ADB) — опционально, сильнее.
 */
object BlockService {

    /**
     * Автонастройка при первом запуске / обновлении / загрузке.
     * Без диалогов: включает блок, ограничение входа и страж.
     */
    fun autoSetup(context: Context) {
        // если пользователь явно выключал — не включаем снова
        val prefs = context.getSharedPreferences(AppConfig.PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(AppConfig.KEY_BLOCK_REQUESTED)) {
            BlockPreferences.setBlockRequested(context, true)
            BlockPreferences.setEntryBlockEnabled(context, true)
            BlockPreferences.setDeviceOwnerMode(context, false)
        }
        if (BlockPreferences.isBlockRequested(context)) {
            if (!prefs.contains("entry_block_enabled")) {
                BlockPreferences.setEntryBlockEnabled(context, true)
            }
            applyIfReady(context)
        }
    }

    fun applyIfReady(context: Context) {
        if (!BlockPreferences.isBlockRequested(context)) return

        if (BlockPreferences.isDeviceOwnerMode(context)) {
            val controller = BlockController(context)
            if (!controller.isDeviceOwner()) return
            if (!controller.isTargetInstalled()) return
            try {
                controller.applyBlock(block = true)
            } catch (_: Throwable) {
            }
            return
        }

        // режим без компьютера
        GuardService.start(context)
        BackgroundGuard.killTargetBackground(context)
    }

    /**
     * Включить блокировку **без компьютера** — без статистики использования.
     * @return null — ок; иначе исключение
     */
    fun enableLocalBlocking(context: Context): Throwable? {
        return try {
            val controller = BlockController(context)
            if (!controller.isTargetInstalled()) {
                return IllegalStateException(
                    "Установите мессенджер ${AppConfig.TARGET_LABEL}, затем повторите."
                )
            }
            BlockPreferences.setDeviceOwnerMode(context, false)
            BlockPreferences.setBlockRequested(context, true)
            GuardService.start(context)
            BackgroundGuard.killTargetBackground(context)
            null
        } catch (t: Throwable) {
            t
        }
    }

    fun enableDeviceOwnerBlocking(context: Context): Throwable? {
        return try {
            val controller = BlockController(context)
            if (!controller.isDeviceOwner()) {
                return IllegalStateException(
                    "Сначала назначьте приложение владельцем устройства через ADB."
                )
            }
            BlockPreferences.setDeviceOwnerMode(context, true)
            BlockPreferences.setBlockRequested(context, true)
            if (controller.isTargetInstalled()) {
                controller.applyBlock(block = true)
            }
            GuardService.stop(context)
            null
        } catch (t: Throwable) {
            t
        }
    }

    fun disableBlocking(context: Context): Throwable? {
        return try {
            BlockPreferences.setBlockRequested(context, false)
            GuardService.stop(context)
            if (BlockPreferences.isDeviceOwnerMode(context)) {
                val controller = BlockController(context)
                if (controller.isDeviceOwner() && controller.isTargetInstalled()) {
                    controller.applyBlock(block = false)
                }
            }
            null
        } catch (t: Throwable) {
            t
        }
    }

    fun setBlock(context: Context, block: Boolean): Throwable? =
        if (block) {
            if (BlockController(context).isDeviceOwner()) {
                enableDeviceOwnerBlocking(context)
            } else {
                enableLocalBlocking(context)
            }
        } else {
            disableBlocking(context)
        }

    fun onDeviceOwnerGranted(context: Context) {
        enableDeviceOwnerBlocking(context)
    }

    fun tryResumeLocalAfterSettings(context: Context) {
        if (!BlockPreferences.isBlockRequested(context)) return
        if (BlockPreferences.isDeviceOwnerMode(context)) return
        GuardService.start(context)
    }
}
