package app.quietmax.blocker.config

/**
 * Конфигурация «Тихий режим».
 *
 * Блокируется ТОЛЬКО указанный пакет — больше ничего.
 * Фон мессенджера MAX гасится системой (suspend + hide),
 * приложение не трогает другие приложения.
 */
object AppConfig {
    /** Мессенджер MAX на этом устройстве. */
    const val TARGET_PACKAGE: String = "ru.oneme.app"

    /** Имя в UI. */
    const val TARGET_LABEL: String = "MAX"

    const val PREFS_NAME: String = "quiet_max_state"
    const val KEY_BLOCK_REQUESTED: String = "block_requested"

    /** ADB: назначить этот app Device Owner (один раз). */
    val ADB_SET_DEVICE_OWNER: String =
        "adb shell dpm set-device-owner app.quietmax.blocker/.admin.MaxBlockAdminReceiver"
}
