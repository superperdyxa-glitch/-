package app.quietmax.blocker

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import app.quietmax.blocker.config.AppConfig
import app.quietmax.blocker.core.BlockController
import app.quietmax.blocker.core.BlockPreferences
import app.quietmax.blocker.core.BlockService
import app.quietmax.blocker.ui.ProtectionStatus

/**
 * Главный экран «Тихий режим».
 * Статус защиты + кнопки блокировки / инструкции ADB.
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
    }

    override fun onResume() {
        super.onResume()
        // «В одиночку»: если DO есть и блок уже просили — держим фон MAX выключенным
        BlockService.applyIfReady(this)
        refreshStatus()
    }

    private fun onPrimaryClick() {
        val controller = BlockController(this)
        when {
            !controller.isDeviceOwner() -> showAdbInstructionDialog()
            BlockPreferences.isBlockRequested(this) -> {
                BlockService.applyIfReady(this)
                toast(getString(R.string.toast_status_checked))
                refreshStatus()
            }
            else -> {
                val error = BlockService.setBlock(this, block = true)
                if (error == null) {
                    toast(getString(R.string.toast_blocked, AppConfig.TARGET_LABEL))
                } else {
                    showActionError(error)
                }
                refreshStatus()
            }
        }
    }

    private fun onSecondaryClick() {
        val controller = BlockController(this)
        if (!controller.isDeviceOwner()) {
            showAdbInstructionDialog()
            return
        }
        val error = BlockService.setBlock(this, block = false)
        if (error == null) {
            toast(getString(R.string.toast_unblocked))
        } else {
            showActionError(error)
        }
        refreshStatus()
    }

    private fun refreshStatus() {
        val controller = BlockController(this)
        val isOwner = controller.isDeviceOwner()
        val requested = BlockPreferences.isBlockRequested(this)
        val installed = controller.isTargetInstalled()
        val blocked = controller.isTargetBlocked()

        val status = ProtectionStatus.evaluate(
            isDeviceOwner = isOwner,
            isBlockRequested = requested,
            isTargetInstalled = installed,
            isTargetBlocked = blocked,
        )

        when (status) {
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
                primary = getString(R.string.btn_continue_setup),
                eyebrowColor = getColor(R.color.amber),
                titleColor = getColor(R.color.amber),
            )

            ProtectionStatus.NeedsSetup -> bindStatus(
                eyebrow = getString(R.string.status_needs_setup_eyebrow),
                title = getString(R.string.status_needs_setup_title),
                detail = getString(R.string.status_needs_setup_detail),
                primary = getString(R.string.btn_setup_and_block),
                eyebrowColor = getColor(R.color.amber),
                titleColor = getColor(R.color.text_primary),
            )
        }

        ownerValue.text = if (isOwner) {
            getString(R.string.value_assigned)
        } else {
            getString(R.string.value_not_assigned)
        }
        ownerValue.setTextColor(
            getColor(if (isOwner) R.color.mint else R.color.amber)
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
            requested && !installed -> getString(R.string.value_will_block)
            !requested -> getString(R.string.value_unrestricted)
            else -> getString(R.string.value_unrestricted)
        }
        processValue.setTextColor(
            getColor(if (blocked) R.color.mint else R.color.muted)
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
            ClipData.newPlainText("ADB", ADB_SET_DEVICE_OWNER_COMMAND)
        )
        toast(getString(R.string.toast_command_copied))
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        val ADB_SET_DEVICE_OWNER_COMMAND: String = AppConfig.ADB_SET_DEVICE_OWNER
    }
}
