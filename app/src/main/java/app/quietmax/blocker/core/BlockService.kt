package app.quietmax.blocker.core

import android.content.Context
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.guard.BackgroundGuard
import app.quietmax.blocker.guard.GuardService

/**
 * Общий вход для кнопок и receiver'ов.
 *
 * Два режима:
 * 1) **Без компьютера** (по умолчанию) — фоновый страж + kill фона цели + гашение уведомлений.
 * 2) **Device Owner (ADB)** — системная блокировка suspend/hide (мощнее).
 */
object BlockService {

    /** Повторная проверка/применение (для boot / package / resume). */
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
        if (!BlockPreferences.isDeviceOwnerMode(context)) {
            if (BackgroundGuard.isUsageAccessGranted(context)) {
                GuardService.start(context)
            }
            BackgroundGuard.killTargetIfInBackground(context)
        }
    }

    /**
     * Включить блокировку **без компьютера**.
     * @return null — ок; иначе — исключение (например, нет Usage Access)
     */
    fun enableLocalBlocking(context: Context): Throwable? {
        return try {
            val controller = BlockController(context)
            if (!controller.isTargetInstalled()) {
                return IllegalStateException(
                    "Установите мессенджер ${AppConfig.TARGET_LABEL}, затем повторите."
                )
            }
            if (!BackgroundGuard.isUsageAccessGranted(context)) {
                return UsageAccessRequiredException()
            }
            BlockPreferences.setDeviceOwnerMode(context, false)
            BlockPreferences.setBlockRequested(context, true)
            GuardService.start(context)
            BackgroundGuard.killTargetIfInBackground(context)
            null
        } catch (t: Throwable) {
            t
        }
    }

    /** Включить **Device Owner**-режим (после ADB). */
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

    /** Пользователь открыл экран usage-access и вернулся. */
    fun tryResumeLocalAfterSettings(context: Context) {
        if (!BlockPreferences.isBlockRequested(context)) return
        if (BlockPreferences.isDeviceOwnerMode(context)) return
        if (BackgroundGuard.isUsageAccessGranted(context)) {
            GuardService.start(context)
        }
    }
}

/** Нужен доступ «Использование данных» — без компа, в настройках телефона. */
class UsageAccessRequiredException : RuntimeException(
    "Нужен доступ к статистике использования: Настройки → Доступ к использованию данных → Тихий режим."
)
