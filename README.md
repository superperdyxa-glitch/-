# QuietMax («Тихий режим») — чистый Kotlin

Переписанный исходник приложения-блокировщика.  
Оригинал был на Kotlin, свёрнут R8 → восстановлен jadx и переписан с читаемыми именами.

## Структура

```
app/src/main/java/app/quietmax/blocker/
├── MainActivity.kt              # UI (XML-layout, статусы, кнопки)
├── config/AppConfig.kt          # цель блокировки и настройки
├── core/
│   ├── BlockController.kt       # Device Owner + suspend/hide/uninstall-block
│   ├── BlockPreferences.kt      # флаг block_requested
│   └── BlockService.kt          # общий вход для кнопок и receiver'ов
├── ui/ProtectionStatus.kt       # машина состояний экрана
├── admin/MaxBlockAdminReceiver.kt
└── receivers/
    ├── BootReceiver.kt
    └── PackageReceiver.kt
```

## Как менять цель

В `config/AppConfig.kt`:

```kotlin
const val TARGET_PACKAGE: String = "ru.oneme.app"
const val TARGET_LABEL: String = "MAX"
```

Также обновите `<queries><package .../></queries>` в `AndroidManifest.xml`.

## ADB (однократная настройка Device Owner)

```text
adb shell dpm set-device-owner app.quietmax.blocker/.admin.MaxBlockAdminReceiver
```

Ограничения Android:
- не должно быть аккаунтов (на части моделей — только после сброса);
- снять Device Owner обычно можно только `dpm clear-device-owner` (пока назначен) или сбросом.

## Сборка

Нужен Android SDK + Gradle (или Android Studio):

```bash
./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Поведение («в одиночку»)

1. **Цель только одна** — мессенджер MAX (`ru.oneme.app`), другие приложения не трогаются.
2. Один раз через ADB назначается Device Owner.
3. Сразу после `onEnabled` приложение **само** ставит `block_requested=true` и блокирует фон MAX.
4. Блокировка: `setUninstallBlocked` → `setPackagesSuspended` → `setApplicationHidden` — Android держит фон выключенным.
5. `BOOT_COMPLETED` / `PACKAGE_*` / `onResume` → повтор, если MAX снова «вылез» в фон.
6. Без интернета; разрешение только `RECEIVE_BOOT_COMPLETED`.

## Отличия от оригинала

- XML-layout вместо UI «в коде»
- Понятные имена классов/методов
- Центральный `AppConfig`
- Состояния вынесены в `ProtectionStatus`
- `versionCode=2`, `versionName=2.0-kotlin`
- ADB-команда указывает на `.admin.MaxBlockAdminReceiver` (новый путь класса)
