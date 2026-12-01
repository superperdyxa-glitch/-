package app.quietmax.blocker.ui

/** Машина состояний главного экрана. */
sealed class ProtectionStatus {
    data object Idle : ProtectionStatus()

    /** Режим без компьютера работает (kill фона). */
    data object LocalActive : ProtectionStatus()

    data object Ready : ProtectionStatus()
    data object OwnerMissing : ProtectionStatus()
    data object WaitingForTarget : ProtectionStatus()
    data object Active : ProtectionStatus()

    companion object {
        fun evaluate(
            isDeviceOwner: Boolean,
            isDeviceOwnerMode: Boolean,
            isBlockRequested: Boolean,
            isTargetInstalled: Boolean,
            isTargetBlocked: Boolean,
            @Suppress("UNUSED_PARAMETER") hasUsageAccess: Boolean = true,
        ): ProtectionStatus = when {
            isBlockRequested && isDeviceOwnerMode && isDeviceOwner && isTargetBlocked -> Active
            isBlockRequested && isDeviceOwnerMode && isDeviceOwner && !isTargetInstalled ->
                WaitingForTarget
            isBlockRequested && isDeviceOwnerMode && !isDeviceOwner -> OwnerMissing
            isDeviceOwner && !isBlockRequested -> Ready

            isBlockRequested && !isDeviceOwnerMode -> LocalActive

            else -> Idle
        }
    }
}
