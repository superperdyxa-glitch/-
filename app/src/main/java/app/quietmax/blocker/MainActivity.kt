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
import app.quietmax.blocker.core.UsageAccessRequiredException
import app.quietmax.blocker.guard.BackgroundGuard
import app.quietmax.blocker.ui.ProtectionStatus

/**
 * Главный экран. По умолчанию — режим **без компьютера**.
 * Device Owner (ADB) — опционально, мощнее.
 */
class MainActivity : Activity() {

    private lateinit var statusEyebrow: TextView
    private lateinit var statusTitle: TextView
    private lateinit var statusDetail: TextView
    private lateinit var ownerValue: TextView
    private lateinit var packageValue: TextView
    private lateinit var processValue: TextView
    private lateinit var primaryButton: Button
    private lateinit var secondaryButton: Button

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
        secondaryButton = findViewById(R.id.secondary_button)

        findViewById<TextView>(R.id.target_footer).text =
            getString(R.string.footer_local, AppConfig.TARGET_PACKAGE)
        findViewById<TextView>(R.id.header_title).text =
            getString(R.string.header_title, AppConfig.TARGET_LABEL)

        primaryButton.setOnClickListener { onPrimaryClick() }
        secondaryButton.setOnClickListener { onSecondaryClick() }
        findViewById<Button>(R.id.copy_adb_button).setOnClickListener { copyAdbCommand() }

        requestNotificationPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        BlockService.applyIfReady(this)
        BlockService.tryResumeLocalAfterSettings(this)
        refreshStatus()
    }

    private fun onPrimaryClick() {
        val controller = BlockController(this)
        val status = currentStatus()

        when (status) {
            ProtectionStatus.LocalNeedsUsage -> {
                AlertDialog.Builder(this)
                    .setTitle(R.string.dialog_usage_title)
                    .setMessage(R.string.dialog_usage_message)
                    .setPositiveButton(R.string.btn_open_usage) { _, _ ->
                        BackgroundGuard.openUsageAccessSettings(this)
                    }
                    .setNegativeButton(R.string.btn_close, null)
                    .show()
            }

            ProtectionStatus.Idle -> {
                when (val err = BlockService.setBlock(this, block = true)) {
                    null -> {
                        if (BlockPreferences.isDeviceOwnerMode(this)) {
                            toast(getString(R.string.toast_blocked, AppConfig.TARGET_LABEL))
                        } else {
                            toast(getString(R.string.toast_local_on))
                        }
                    }
                    is UsageAccessRequiredException -> {
                        BackgroundGuard.openUsageAccessSettings(this)
                        toast(getString(R.string.toast_open_usage))
                    }
                    else -> showActionError(err)
                }
                refreshStatus()
            }

            ProtectionStatus.Ready -> {
                // есть Device Owner — можно полный режим или локальный
                val err = BlockService.enableDeviceOwnerBlocking(this)
                if (err == null) {
                    toast(getString(R.string.toast_blocked, AppConfig.TARGET_LABEL))
                } else {
                    showActionError(err)
                }
                refreshStatus()
            }

            ProtectionStatus.OwnerMissing -> {
                // пользователь в DO-режиме, но DO пропал — предложить локальный
                val err = BlockService.enableLocalBlocking(this)
                if (err == null) {
                    toast(getString(R.string.toast_local_on))
                } else if (err is UsageAccessRequiredException) {
                    BackgroundGuard.openUsageAccessSettings(this)
                } else {
                    showActionError(err)
                }
                refreshStatus()
            }

            ProtectionStatus.LocalActive,
            ProtectionStatus.Active,
            ProtectionStatus.WaitingForTarget,
            -> {
                BlockService.applyIfReady(this)
                toast(getString(R.string.toast_status_checked))
                refreshStatus()
            }
        }

        // неиспользуемая переменная — предупреждение
        @Suppress("UNUSED_EXPRESSION")
        controller
    }

    private fun onSecondaryClick() {
        if (!BlockPreferences.isBlockRequested(this)) {
            showAdbInstructionDialog()
            return
        }
        val err = BlockService.disableBlocking(this)
        if (err == null) {
            toast(getString(R.string.toast_unblocked))
        } else {
            showActionError(err)
        }
        refreshStatus()
    }

    private fun currentStatus(): ProtectionStatus {
        val controller = BlockController(this)
        return ProtectionStatus.evaluate(
            isDeviceOwner = controller.isDeviceOwner(),
            isDeviceOwnerMode = BlockPreferences.isDeviceOwnerMode(this),
            isBlockRequested = BlockPreferences.isBlockRequested(this),
            isTargetInstalled = controller.isTargetInstalled(),
            isTargetBlocked = controller.isTargetBlocked(),
            hasUsageAccess = BackgroundGuard.isUsageAccessGranted(this),
        )
    }

    private fun refreshStatus() {
        val controller = BlockController(this)
        val isOwner = controller.isDeviceOwner()
        val doMode = BlockPreferences.isDeviceOwnerMode(this)
        val requested = BlockPreferences.isBlockRequested(this)
        val installed = controller.isTargetInstalled()
        val blocked = controller.isTargetBlocked()
        val usage = BackgroundGuard.isUsageAccessGranted(this)

        val status = ProtectionStatus.evaluate(
            isDeviceOwner = isOwner,
            isDeviceOwnerMode = doMode,
            isBlockRequested = requested,
            isTargetInstalled = installed,
            isTargetBlocked = blocked,
            hasUsageAccess = usage,
        )

        when (status) {
            ProtectionStatus.LocalActive -> bindStatus(
                eyebrow = getString(R.string.status_local_active_eyebrow),
                title = getString(R.string.status_local_active_title, AppConfig.TARGET_LABEL),
                detail = getString(R.string.status_local_active_detail),
                primary = getString(R.string.btn_check_protection),
                eyebrowColor = getColor(R.color.mint),
                titleColor = getColor(R.color.mint),
            )

            ProtectionStatus.LocalNeedsUsage -> bindStatus(
                eyebrow = getString(R.string.status_local_usage_eyebrow),
                title = getString(R.string.status_local_usage_title),
                detail = getString(R.string.status_local_usage_detail),
                primary = getString(R.string.btn_open_usage),
                eyebrowColor = getColor(R.color.amber),
                titleColor = getColor(R.color.amber),
            )

            ProtectionStatus.Active -> bindStatus(
                eyebrow = getString(R.string.status_active_eyebrow),
                title = getString(R.string.status_active_title, AppConfig.TARGET_LABEL),
                detail = getString(R.string.status_active_detail),
                primary = getString(R.string.btn_check_protection),
                eyebrowColor = getColor(R.color.mint),
                titleColor = getColor(R.color.mint),
            )

            ProtectionStatus.WaitingForTarget -> bindStatus(
                eyebrow = getString(R.string.status_waiting_eyebrow),
                title = getString(R.string.status_waiting_title, AppConfig.TARGET_LABEL),
                detail = getString(R.string.status_waiting_detail, AppConfig.TARGET_LABEL),
                primary = getString(R.string.btn_check_protection),
                eyebrowColor = getColor(R.color.cyan),
                titleColor = getColor(R.color.cyan),
            )

            ProtectionStatus.Ready -> bindStatus(
                eyebrow = getString(R.string.status_ready_eyebrow),
                title = getString(R.string.status_ready_title),
                detail = getString(R.string.status_ready_detail, AppConfig.TARGET_LABEL),
                primary = getString(R.string.btn_block, AppConfig.TARGET_LABEL),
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
            doMode -> getString(R.string.value_not_assigned)
            requested -> getString(R.string.value_local)
            isOwner -> getString(R.string.value_adb)
            else -> getString(R.string.value_not_assigned)
        }
        ownerValue.setTextColor(
            getColor(
                when {
                    doMode && isOwner -> R.color.mint
                    requested && usage -> R.color.mint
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
            requested && usage && !doMode -> getString(R.string.value_killed)
            requested && !installed -> getString(R.string.value_will_block)
            !requested -> getString(R.string.value_unrestricted)
            else -> getString(R.string.value_unrestricted)
        }
        processValue.setTextColor(
            getColor(
                when {
                    blocked -> R.color.mint
                    requested && usage && !doMode -> R.color.mint
                    else -> R.color.muted
                }
            )
        )

        secondaryButton.text = if (requested) {
            getString(R.string.btn_unblock)
        } else {
            getString(R.string.btn_open_instruction)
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

    private fun showAdbInstructionDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_adb_title)
            .setMessage(R.string.dialog_adb_message)
            .setPositiveButton(R.string.btn_copy_command) { _, _ -> copyAdbCommand() }
            .setNegativeButton(R.string.btn_close, null)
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
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard == null) {
            toast(getString(R.string.toast_clipboard_unavailable))
            return
        }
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

    /** Открывает экран слушателя уведомлений (опционально, для гашения пушей). */
    @Suppress("unused")
    private fun openNotificationListenerSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
