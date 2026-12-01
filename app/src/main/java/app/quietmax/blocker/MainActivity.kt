package app.quietmax.blocker

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockController
import app.quietmax.blocker.core.BlockPreferences
import app.quietmax.blocker.core.BlockService
import app.quietmax.blocker.guard.BackgroundGuard
import app.quietmax.blocker.guard.MaxBlockAccessibilityService
import app.quietmax.blocker.ui.ProtectionStatus

/**
 * Один экран — одна кнопка.
 * Жмёшь: включить защиту → включить службу → остановить MAX.
 */
class MainActivity : Activity() {

    private lateinit var statusEyebrow: TextView
    private lateinit var statusTitle: TextView
    private lateinit var statusDetail: TextView
    private lateinit var ownerValue: TextView
    private lateinit var packageValue: TextView
    private lateinit var processValue: TextView
    private lateinit var primaryButton: Button
    private lateinit var a11yStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusEyebrow = findViewById(R.id.status_eyebrow)
        statusTitle = findViewById(R.id.status_title)
        statusDetail = findViewById(R.id.status_detail)
        ownerValue = findViewById(R.id.owner_value)
        packageValue = findViewById(R.id.package_value)
        processValue = findViewById(R.id.process_value)
        primaryButton = findViewById(R.id.primary_button)
        a11yStatus = findViewById(R.id.a11y_status)

        findViewById<TextView>(R.id.target_footer).text =
            getString(R.string.footer_local, AppConfig.TARGET_PACKAGE)
        findViewById<TextView>(R.id.header_title).text =
            getString(R.string.header_title, AppConfig.TARGET_LABEL)

        primaryButton.setOnClickListener { onSingleAction() }
        findViewById<TextView>(R.id.instruction_link).setOnClickListener {
            showNoPcInstructionDialog()
        }
        // долгое нажатие — снять блокировку
        primaryButton.setOnLongClickListener {
            confirmDisable()
            true
        }

        requestNotificationPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        BlockService.applyIfReady(this)
        BlockService.tryResumeLocalAfterSettings(this)
        refreshStatus()
    }

    /**
     * ЕДИНСТВЕННАЯ кнопка — пошагово доводит до полной остановки MAX.
     * 1) Включить блок (если выключен)
     * 2) Включить службу доступности (если выключена) — иначе зайти в MAX нельзя
     * 3) Остановить MAX: kill + авто «Принудительно остановить»
     * Долгое нажатие — снять блокировку.
     */
    private fun onSingleAction() {
        // 1) блок включаем всегда
        if (!BlockPreferences.isBlockRequested(this)) {
            val err = BlockService.enableLocalBlocking(this)
            if (err != null) {
                showActionError(err)
                return
            }
            toast(getString(R.string.toast_local_on))
        }

        // 2) служба доступности обязана быть включена — иначе вход в MAX не блокируется
        if (!MaxBlockAccessibilityService.isEnabled(this)) {
            AlertDialog.Builder(this)
                .setTitle(R.string.dialog_a11y_title)
                .setMessage(R.string.dialog_a11y_need)
                .setPositiveButton(R.string.btn_open_accessibility) { _, _ ->
                    openAccessibilitySettings()
                }
                .setNegativeButton(R.string.btn_ok, null)
                .show()
            refreshStatus()
            return
        }

        // 3) остановка MAX одной кнопкой
        BlockPreferences.setForceStopPending(this, true)
        BackgroundGuard.powerKill(this) {
            BackgroundGuard.openTargetAppSettings(this)
            toast(getString(R.string.toast_force_stop_auto))
            refreshStatus()
        }
    }

    private fun confirmDisable() {
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_disable_title)
            .setMessage(R.string.dialog_disable_message)
            .setPositiveButton(R.string.btn_ok) { _, _ ->
                val err = BlockService.disableBlocking(this)
                if (err == null) {
                    toast(getString(R.string.toast_unblocked))
                } else {
                    showActionError(err)
                }
                refreshStatus()
            }
            .setNegativeButton(R.string.btn_close, null)
            .show()
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            toast(getString(R.string.toast_clipboard_unavailable))
        }
    }

    private fun refreshStatus() {
        val controller = BlockController(this)
        val isOwner = controller.isDeviceOwner()
        val doMode = BlockPreferences.isDeviceOwnerMode(this)
        val requested = BlockPreferences.isBlockRequested(this)
        val installed = controller.isTargetInstalled()
        val blocked = controller.isTargetBlocked()
        val a11yOn = MaxBlockAccessibilityService.isEnabled(this)

        val status = ProtectionStatus.evaluate(
            isDeviceOwner = isOwner,
            isDeviceOwnerMode = doMode,
            isBlockRequested = requested,
            isTargetInstalled = installed,
            isTargetBlocked = blocked,
        )

        when (status) {
            ProtectionStatus.LocalActive -> {
                if (a11yOn) {
                    bindStatus(
                        eyebrow = getString(R.string.status_local_active_eyebrow),
                        title = getString(R.string.status_local_active_title, AppConfig.TARGET_LABEL),
                        detail = getString(R.string.status_entry_blocked_detail),
                        primary = getString(R.string.btn_stop_max),
                        eyebrowColor = getColor(R.color.mint),
                        titleColor = getColor(R.color.mint),
                    )
                } else {
                    bindStatus(
                        eyebrow = getString(R.string.status_a11y_needed_eyebrow),
                        title = getString(R.string.status_a11y_needed_title),
                        detail = getString(R.string.status_a11y_needed_detail),
                        primary = getString(R.string.btn_enable_a11y),
                        eyebrowColor = getColor(R.color.amber),
                        titleColor = getColor(R.color.amber),
                    )
                }
            }

            ProtectionStatus.Active -> bindStatus(
                eyebrow = getString(R.string.status_active_eyebrow),
                title = getString(R.string.status_active_title, AppConfig.TARGET_LABEL),
                detail = getString(R.string.status_active_detail),
                primary = getString(R.string.btn_stop_max),
                eyebrowColor = getColor(R.color.mint),
                titleColor = getColor(R.color.mint),
            )

            ProtectionStatus.WaitingForTarget -> bindStatus(
                eyebrow = getString(R.string.status_waiting_eyebrow),
                title = getString(R.string.status_waiting_title, AppConfig.TARGET_LABEL),
                detail = getString(R.string.status_waiting_detail, AppConfig.TARGET_LABEL),
                primary = getString(R.string.btn_stop_max),
                eyebrowColor = getColor(R.color.cyan),
                titleColor = getColor(R.color.cyan),
            )

            ProtectionStatus.Ready -> bindStatus(
                eyebrow = getString(R.string.status_ready_eyebrow),
                title = getString(R.string.status_ready_title),
                detail = getString(R.string.status_ready_detail, AppConfig.TARGET_LABEL),
                primary = getString(R.string.btn_block_local),
                eyebrowColor = getColor(R.color.cyan),
                titleColor = getColor(R.color.text_primary),
            )

            ProtectionStatus.OwnerMissing -> bindStatus(
                eyebrow = getString(R.string.status_owner_missing_eyebrow),
                title = getString(R.string.status_owner_missing_title),
                detail = getString(R.string.status_owner_missing_detail),
                primary = getString(R.string.btn_block_local),
                eyebrowColor = getColor(R.color.amber),
                titleColor = getColor(R.color.amber),
            )

            ProtectionStatus.Idle -> bindStatus(
                eyebrow = getString(R.string.status_idle_eyebrow),
                title = getString(R.string.status_idle_title),
                detail = getString(R.string.status_idle_detail),
                primary = getString(R.string.btn_block_local),
                eyebrowColor = getColor(R.color.cyan),
                titleColor = getColor(R.color.text_primary),
            )
        }

        ownerValue.text = when {
            doMode && isOwner -> getString(R.string.value_adb)
            requested -> getString(R.string.value_local)
            else -> getString(R.string.value_not_assigned)
        }
        ownerValue.setTextColor(
            getColor(
                when {
                    (doMode && isOwner) || requested -> R.color.mint
                    doMode -> R.color.amber
                    else -> R.color.muted
                }
            )
        )

        packageValue.text = if (installed) {
            getString(R.string.value_installed)
        } else {
            getString(R.string.value_not_found)
        }
        packageValue.setTextColor(
            getColor(if (installed) R.color.text_primary else R.color.muted)
        )

        processValue.text = when {
            blocked -> getString(R.string.value_blocked)
            requested && a11yOn -> getString(R.string.value_killed)
            requested && !installed -> getString(R.string.value_will_block)
            else -> getString(R.string.value_unrestricted)
        }
        processValue.setTextColor(
            getColor(
                when {
                    blocked -> R.color.mint
                    requested && a11yOn -> R.color.mint
                    else -> R.color.muted
                }
            )
        )

        when {
            requested && a11yOn -> {
                a11yStatus.text = getString(R.string.status_a11y_on)
                a11yStatus.setTextColor(getColor(R.color.mint))
            }
            requested -> {
                a11yStatus.text = getString(R.string.status_a11y_off)
                a11yStatus.setTextColor(getColor(R.color.amber))
            }
            else -> a11yStatus.text = ""
        }
    }

    private fun bindStatus(
        eyebrow: String,
        title: String,
        detail: String,
        primary: String,
        eyebrowColor: Int,
        titleColor: Int,
    ) {
        statusEyebrow.text = eyebrow
        statusEyebrow.setTextColor(eyebrowColor)
        statusTitle.text = title
        statusTitle.setTextColor(titleColor)
        statusDetail.text = detail
        primaryButton.text = primary
    }

    private fun showNoPcInstructionDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_no_pc_title)
            .setMessage(R.string.dialog_no_pc_message)
            .setPositiveButton(R.string.btn_open_accessibility) { _, _ ->
                openAccessibilitySettings()
            }
            .setNeutralButton(R.string.btn_ok, null)
            .setNegativeButton(R.string.btn_copy_adb) { _, _ -> copyAdbCommand() }
            .show()
    }

    private fun showActionError(error: Throwable) {
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_error_title)
            .setMessage(error.message ?: getString(R.string.dialog_error_fallback))
            .setPositiveButton(R.string.btn_ok, null)
            .show()
    }

    private fun copyAdbCommand() {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(
            ClipData.newPlainText("ADB", AppConfig.ADB_SET_DEVICE_OWNER)
        )
        toast(getString(R.string.toast_command_copied))
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1001)
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
