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
 * Экран «Тихий режим»:
 * - основная кнопка — включить/остановить MAX
 * - «Откл. блокировку» — снять всё
 * - «Откл. ограничение входа» — разрешить открывать MAX, но фон всё равно гасить
 */
class MainActivity : Activity() {

    private lateinit var statusEyebrow: TextView
    private lateinit var statusTitle: TextView
    private lateinit var statusDetail: TextView
    private lateinit var ownerValue: TextView
    private lateinit var packageValue: TextView
    private lateinit var processValue: TextView
    private lateinit var primaryButton: Button
    private lateinit var disableButton: Button
    private lateinit var entryBlockButton: Button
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
        disableButton = findViewById(R.id.disable_button)
        entryBlockButton = findViewById(R.id.entry_block_button)
        a11yStatus = findViewById(R.id.a11y_status)

        findViewById<TextView>(R.id.target_footer).text =
            getString(R.string.footer_local, AppConfig.TARGET_PACKAGE)
        findViewById<TextView>(R.id.header_title).text =
            getString(R.string.header_title, AppConfig.TARGET_LABEL)

        primaryButton.setOnClickListener { onPrimaryAction() }
        disableButton.setOnClickListener { confirmDisable() }
        entryBlockButton.setOnClickListener { onToggleEntryBlock() }
        findViewById<TextView>(R.id.instruction_link).setOnClickListener {
            showNoPcInstructionDialog()
        }

        playEnterAnimations()
        requestNotificationPermissionIfNeeded()
    }

    /** Плавное появление блоков интерфейса. */
    private fun playEnterAnimations() {
        val hero = findViewById<android.view.View>(R.id.hero_block)
        val card = findViewById<android.view.View>(R.id.status_card)
        val actions = findViewById<android.view.View>(R.id.actions_block)
        val features = findViewById<android.view.View>(R.id.features_block)

        hero.startAnimation(android.view.animation.AnimationUtils.loadAnimation(this, R.anim.fade_slide_up))
        card.postDelayed({
            card.startAnimation(
                android.view.animation.AnimationUtils.loadAnimation(this, R.anim.fade_scale_in)
            )
        }, 120)
        actions.postDelayed({
            actions.startAnimation(
                android.view.animation.AnimationUtils.loadAnimation(this, R.anim.fade_slide_up)
            )
        }, 240)
        features.postDelayed({
            features.startAnimation(
                android.view.animation.AnimationUtils.loadAnimation(this, R.anim.fade_slide_up)
            )
        }, 360)
        listOf(
            findViewById<android.view.View>(R.id.feature_1),
            findViewById<android.view.View>(R.id.feature_2),
            findViewById<android.view.View>(R.id.feature_3),
            findViewById<android.view.View>(R.id.feature_4),
        ).forEachIndexed { i, v ->
            v.postDelayed({
                v.startAnimation(
                    android.view.animation.AnimationUtils.loadAnimation(this, R.anim.pop_in)
                )
            }, 420L + i * 90L)
        }
    }

    /** Мягкая пульсация карточки статуса при «защите активна». */
    private fun pulseStatusIfActive(active: Boolean) {
        val card = findViewById<android.view.View>(R.id.status_card)
        card.clearAnimation()
        if (active) {
            card.startAnimation(
                android.view.animation.AnimationUtils.loadAnimation(this, R.anim.pulse_soft)
            )
        }
    }

    private fun animateButton(v: android.view.View) {
        v.startAnimation(
            android.view.animation.AnimationUtils.loadAnimation(this, R.anim.pop_in)
        )
    }

    override fun onResume() {
        super.onResume()
        BlockService.applyIfReady(this)
        BlockService.tryResumeLocalAfterSettings(this)
        refreshStatus()
    }

    private fun onPrimaryAction() {
        animateButton(primaryButton)
        if (!BlockPreferences.isBlockRequested(this)) {
            val err = BlockService.enableLocalBlocking(this)
            if (err != null) {
                showActionError(err)
                return
            }
            // по умолчанию включаем и ограничение входа
            BlockPreferences.setEntryBlockEnabled(this, true)
            toast(getString(R.string.toast_local_on))
        }

        if (BlockPreferences.isEntryBlockEnabled(this) &&
            !MaxBlockAccessibilityService.isEnabled(this)
        ) {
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

        // остановка + предупреждение про данные
        BlockPreferences.setForceStopPending(this, true)
        BackgroundGuard.powerKill(this) {
            BackgroundGuard.openTargetAppSettings(this)
            toast(getString(R.string.toast_force_stop_auto))
            refreshStatus()
        }
    }

    private fun onToggleEntryBlock() {
        if (!BlockPreferences.isBlockRequested(this)) {
            toast(getString(R.string.status_idle_title))
            return
        }
        val enable = !BlockPreferences.isEntryBlockEnabled(this)
        BlockPreferences.setEntryBlockEnabled(this, enable)

        if (enable && !MaxBlockAccessibilityService.isEnabled(this)) {
            toast(getString(R.string.toast_entry_on))
            openAccessibilitySettings()
        } else {
            toast(
                getString(
                    if (enable) R.string.toast_entry_on else R.string.toast_entry_off
                )
            )
        }
        refreshStatus()
    }

    private fun confirmDisable() {
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_disable_title)
            .setMessage(R.string.dialog_disable_message)
            .setPositiveButton(R.string.btn_ok) { _, _ ->
                val err = BlockService.disableBlocking(this)
                if (err == null) {
                    BlockPreferences.setEntryBlockEnabled(this, false)
                    toast(getString(R.string.toast_disabled))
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
        val entryOn = BlockPreferences.isEntryBlockEnabled(this)
        val a11yOn = MaxBlockAccessibilityService.isEnabled(this)

        val status = ProtectionStatus.evaluate(
            isDeviceOwner = isOwner,
            isDeviceOwnerMode = doMode,
            isBlockRequested = requested,
            isTargetInstalled = installed,
            isTargetBlocked = blocked,
        )

        when {
            requested && entryOn && a11yOn -> bindStatus(
                eyebrow = getString(R.string.status_local_active_eyebrow),
                title = getString(R.string.status_local_active_title, AppConfig.TARGET_LABEL),
                detail = getString(R.string.status_entry_blocked_detail),
                primary = getString(R.string.btn_stop_max),
                eyebrowColor = getColor(R.color.mint),
                titleColor = getColor(R.color.mint),
            )

            requested && entryOn && !a11yOn -> bindStatus(
                eyebrow = getString(R.string.status_a11y_needed_eyebrow),
                title = getString(R.string.status_a11y_needed_title),
                detail = getString(R.string.status_a11y_needed_detail),
                primary = getString(R.string.btn_enable_a11y),
                eyebrowColor = getColor(R.color.amber),
                titleColor = getColor(R.color.amber),
            )

            requested && !entryOn -> bindStatus(
                eyebrow = getString(R.string.status_local_active_eyebrow),
                title = getString(R.string.status_local_active_title, AppConfig.TARGET_LABEL),
                detail = getString(R.string.status_entry_off),
                primary = getString(R.string.btn_stop_max),
                eyebrowColor = getColor(R.color.cyan),
                titleColor = getColor(R.color.cyan),
            )

            status == ProtectionStatus.Active -> bindStatus(
                eyebrow = getString(R.string.status_active_eyebrow),
                title = getString(R.string.status_active_title, AppConfig.TARGET_LABEL),
                detail = getString(R.string.status_active_detail),
                primary = getString(R.string.btn_stop_max),
                eyebrowColor = getColor(R.color.mint),
                titleColor = getColor(R.color.mint),
            )

            status == ProtectionStatus.WaitingForTarget -> bindStatus(
                eyebrow = getString(R.string.status_waiting_eyebrow),
                title = getString(R.string.status_waiting_title, AppConfig.TARGET_LABEL),
                detail = getString(R.string.status_waiting_detail, AppConfig.TARGET_LABEL),
                primary = getString(R.string.btn_stop_max),
                eyebrowColor = getColor(R.color.cyan),
                titleColor = getColor(R.color.cyan),
            )

            status == ProtectionStatus.Ready -> bindStatus(
                eyebrow = getString(R.string.status_ready_eyebrow),
                title = getString(R.string.status_ready_title),
                detail = getString(R.string.status_ready_detail, AppConfig.TARGET_LABEL),
                primary = getString(R.string.btn_block_local),
                eyebrowColor = getColor(R.color.cyan),
                titleColor = getColor(R.color.text_primary),
            )

            status == ProtectionStatus.OwnerMissing -> bindStatus(
                eyebrow = getString(R.string.status_owner_missing_eyebrow),
                title = getString(R.string.status_owner_missing_title),
                detail = getString(R.string.status_owner_missing_detail),
                primary = getString(R.string.btn_block_local),
                eyebrowColor = getColor(R.color.amber),
                titleColor = getColor(R.color.amber),
            )

            else -> bindStatus(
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
            requested && a11yOn && entryOn -> getString(R.string.value_killed)
            requested && !installed -> getString(R.string.value_will_block)
            requested -> getString(R.string.value_killed)
            else -> getString(R.string.value_unrestricted)
        }
        processValue.setTextColor(
            getColor(
                when {
                    blocked -> R.color.mint
                    requested -> R.color.mint
                    else -> R.color.muted
                }
            )
        )

        // видимость / текст кнопок
        disableButton.visibility =
            if (requested) android.view.View.VISIBLE else android.view.View.GONE

        if (requested) {
            entryBlockButton.visibility = android.view.View.VISIBLE
            entryBlockButton.text = if (entryOn) {
                getString(R.string.btn_disable_entry_block)
            } else {
                getString(R.string.btn_enable_entry_block)
            }
        } else {
            entryBlockButton.visibility = android.view.View.GONE
        }

        when {
            requested && entryOn && a11yOn -> {
                a11yStatus.text = getString(R.string.status_entry_on)
                a11yStatus.setTextColor(getColor(R.color.mint))
                pulseStatusIfActive(true)
            }
            requested && entryOn -> {
                a11yStatus.text = getString(R.string.status_a11y_off)
                a11yStatus.setTextColor(getColor(R.color.amber))
                pulseStatusIfActive(false)
            }
            requested && !entryOn -> {
                a11yStatus.text = getString(R.string.status_entry_off)
                a11yStatus.setTextColor(getColor(R.color.cyan))
                pulseStatusIfActive(true)
            }
            else -> {
                a11yStatus.text = ""
                pulseStatusIfActive(false)
            }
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
            .setPositiveButton(R.string.dialog_data_title) { _, _ ->
                showDataDialog()
            }
            .setNeutralButton(R.string.btn_ok, null)
            .setNegativeButton(R.string.btn_copy_adb) { _, _ -> copyAdbCommand() }
            .show()
    }

    private fun showDataDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_data_title)
            .setMessage(R.string.dialog_data_message)
            .setPositiveButton(R.string.btn_restrict_data) { _, _ ->
                BackgroundGuard.openTargetDataUsage(this)
            }
            .setNegativeButton(R.string.btn_ok, null)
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
