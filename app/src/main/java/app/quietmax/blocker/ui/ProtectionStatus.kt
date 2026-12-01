package app.quietmax.blocker.ui

/** Машина состояний главного экрана. */
sealed class ProtectionStatus {
    data object NeedsSetup : ProtectionStatus()
    data object OwnerMissing : ProtectionStatus()
    data object Ready : ProtectionStatus()
    data object WaitingForTarget : ProtectionStatus()
    data object Active : ProtectionStatus()

    companion object {
        fun evaluate(
            isDeviceOwner: Boolean,
            isBlockRequested: Boolean,
            isTargetInstalled: Boolean,
            isTargetBlocked: Boolean,
        ): ProtectionStatus = when {
            isBlockRequested && isDeviceOwner && isTargetBlocked -> Active
            isBlockRequested && isDeviceOwner && !isTargetInstalled -> WaitingForTarget
            isBlockRequested && !isDeviceOwner -> OwnerMissing
            isDeviceOwner && !isBlockRequested -> Ready
            else -> NeedsSetup
        }
    }
}
