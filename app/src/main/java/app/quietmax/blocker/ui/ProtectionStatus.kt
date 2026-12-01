package app.quietmax.blocker.ui

/** Машина состояний главного экрана. */
sealed class ProtectionStatus {
    /** Ничего не включено. */
    data object Idle : ProtectionStatus()

    /** Режим без компьютера: нужен Usage Access. */
    data object LocalNeedsUsage : ProtectionStatus()

    /** Режим без компьютера: страж работает. */
    data object LocalActive : ProtectionStatus()

    /** DO есть, блокировка ещё не включена. */
    data object Ready : ProtectionStatus()

    /** Пользователь просил DO-блок, но DO нет. */
    data object OwnerMissing : ProtectionStatus()

    /** DO + блок + цель установлена, ждём/применяем. */
    data object WaitingForTarget : ProtectionStatus()

    /** DO + блок + цель скрыта/заморожена. */
    data object Active : ProtectionStatus()

    companion object {
        fun evaluate(
            isDeviceOwner: Boolean,
            isDeviceOwnerMode: Boolean,
            isBlockRequested: Boolean,
            isTargetInstalled: Boolean,
            isTargetBlocked: Boolean,
            hasUsageAccess: Boolean,
        ): ProtectionStatus = when {
            // — Device Owner (полный) —
            isBlockRequested && isDeviceOwnerMode && isDeviceOwner && isTargetBlocked -> Active
            isBlockRequested && isDeviceOwnerMode && isDeviceOwner && !isTargetInstalled ->
                WaitingForTarget
            isBlockRequested && isDeviceOwnerMode && !isDeviceOwner -> OwnerMissing
            isDeviceOwner && !isBlockRequested -> Ready

            // — Без компьютера —
            isBlockRequested && !isDeviceOwnerMode && hasUsageAccess -> LocalActive
            isBlockRequested && !isDeviceOwnerMode && !hasUsageAccess -> LocalNeedsUsage

            // — старт —
            isDeviceOwner && !isBlockRequested -> Ready
            else -> Idle
        }
    }
}
