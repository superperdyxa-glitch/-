# Документация проекта QuietMax («Тихий режим»)

> **Правило:** вести этот файл при каждом значимом изменении проекта.

## Что это

Android-приложение, которое **без компьютера** гасит мессенджер **MAX** (`ru.oneme.app`):
- фоновые процессы и службы
- уведомления (через слушатель)
- повтор после перезагрузки

Другие приложения не трогает.

## Режимы

| Режим | Компьютер | Что делает |
|---|---|---|
| **Без компьютера** (основной) | не нужен | Периодический `killBackgroundProcesses` + гашение уведомлений |
| **Device Owner (ADB)** | нужен 1 раз | Системные suspend / hide / block uninstall |

## Режим без компьютера — как включить

1. Установи APK (`QuietMax-debug.apk` из корня репозитория).
2. Открой **«Тихий режим»**.
3. Нажми **«Включить без компьютера»**.
4. (Опционально) **Настройки → Уведомления → Доступ к уведомлениям → Тихий режим → вкл** — чтобы гасить пуши MAX.
5. Разреши уведомления самого приложения (Android 13+), если система спросит.
6. Не вычищай приложение из «недавних» и не ограничивай батарею — иначе страж умрёт.

**Доступ к статистике использования НЕ нужен.**

## Структура

```
app/src/main/java/app/quietmax/blocker/
├── MainActivity.kt                 # UI
├── config/AppConfig.kt             # TARGET_PACKAGE = ru.oneme.app
├── core/
│   ├── BlockController.kt          # Device Owner API
│   ├── BlockPreferences.kt         # block_requested, device_owner_mode
│   └── BlockService.kt             # вход для кнопок и receiver'ов
├── guard/
│   ├── BackgroundGuard.kt          # kill фона цели (без Usage Stats)
│   ├── GuardService.kt             # foreground-страж, цикл 5 c
│   └── MaxNotificationListener.kt  # отмена уведомлений MAX
├── ui/ProtectionStatus.kt
├── admin/MaxBlockAdminReceiver.kt
└── receivers/{Boot,Package}Receiver.kt
```

## ADB (опционально, полный режим)

```text
adb shell dpm set-device-owner app.quietmax.blocker/.admin.MaxBlockAdminReceiver
```

## Сборка

Локально (SDK + JDK 17 + Gradle):

```bash
./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Сборка в этом окружении (без установки в систему)

- JDK/SDK/Gradle — только в `%TEMP%` (portable)
- `local.properties` → `sdk.dir` указывает на temp SDK
- `gradle.properties` → `android.builder.sdkDownload=false`

## Git

- Репозиторий: https://github.com/superperdyxa-glitch/-
- APK коммитится в корень: `QuietMax-debug.apk`
- Токен не хранить в файлах репозитория

## Ограничения Android

- Полный suspend/hide без Device Owner невозможен — поэтому «kill фона» это лучший режим без ADB.
- OEM (Transsion и др.) может убивать foreground-сервис — нужно исключение из оптимизации батареи.
- Слушатель уведомлений включается вручную в настройках системы.

## История версий

| Версия | Коммит | Что |
|---|---|---|
| 2.0-kotlin | `c8eda4b` | APK в репо |
| 2.0-kotlin | `50315f6` | Режим без компа (с Usage Stats) |
| 2.1-kotlin | `a0fc8a3` | Kill всего фона без Usage Stats + инструкция без компа |
| 2.2-kotlin | — | Кнопки «Отменить фон MAX» (залп kill) и «Открыть MAX (force stop)» |
| 1.0 (оригинал) | — | R8 APK, только Device Owner |

## ����������� (01.12.2026)

- ����� ��������: `block_requested=true`, GuardService foreground, kill ������ 3 �.
- ��������� ����������� �������.
- MAX: ��� suspend/hide (��� DO); ����� kill ������� �������, �� job WorkManager ����� ������� ������.
- ������� ���������� **�� �����** �������� ����� job'�/push � ����� Device Owner.

## ���������� ����� � MAX (2.3)

������ ����������� `MaxBlockAccessibilityService` ������� ������ `ru.oneme.app`.
��� �������� ���� MAX: **HOME + kill ��������** � ������ �� ���������.

�������� (�� ��������, ���� ���):
**��������� > ����������� ����������� > ����� ����� > ���.**

������ � ����������: **���������� �� �������� � MAX�**.
