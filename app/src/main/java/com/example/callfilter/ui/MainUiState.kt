package com.example.callfilter.ui

import com.example.callfilter.data.system.PermissionsSnapshot
import com.example.callfilter.domain.model.AllowUnknownMode
import com.example.callfilter.domain.model.BypassState

enum class ProtectionStatus {
    ACTIVE,
    PAUSED,
    BLOCK_ALL,
    SETUP_REQUIRED,
}

data class MainUiState(
    val permissions: PermissionsSnapshot = PermissionsSnapshot(
        hasContactsPermission = false,
        hasCallScreeningRole = false,
        isCallScreeningRoleAvailable = true,
    ),
    val blockAllCalls: Boolean = false,
    val bypassState: BypassState = BypassState.INACTIVE,
    val selectedBypassDuration: AllowUnknownMode = AllowUnknownMode.TIMED_30_MIN,
    val remainingMillis: Long? = null,
    val blockedCallsCount: Int = 0,
    val isLoaded: Boolean = false,
) {
    val protectionStatus: ProtectionStatus
        get() = when {
            !permissions.allGranted -> ProtectionStatus.SETUP_REQUIRED
            blockAllCalls -> ProtectionStatus.BLOCK_ALL
            bypassState.isAllowingUnknown -> ProtectionStatus.PAUSED
            else -> ProtectionStatus.ACTIVE
        }
}
