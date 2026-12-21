package com.example.callfilter.ui

import com.example.callfilter.data.system.PermissionsSnapshot
import com.example.callfilter.domain.model.AllowUnknownMode
import com.example.callfilter.domain.model.BypassState
import com.example.callfilter.domain.model.ScreeningMode

enum class ProtectionStatus {
    ACTIVE,
    PAUSED,
    BLOCK_ALL,
    UNSAVED_ONLY,
    SETUP_REQUIRED,
}

data class MainUiState(
    val permissions: PermissionsSnapshot = PermissionsSnapshot(
        hasContactsPermission = false,
        hasCallScreeningRole = false,
        isCallScreeningRoleAvailable = true,
    ),
    val screeningMode: ScreeningMode = ScreeningMode.CONTACTS_ONLY,
    val bypassState: BypassState = BypassState.INACTIVE,
    val selectedBypassDuration: AllowUnknownMode = AllowUnknownMode.TIMED_30_MIN,
    val remainingMillis: Long? = null,
    val blockedCallsCount: Int = 0,
    val isLoaded: Boolean = false,
) {
    val blockAllCalls: Boolean
        get() = screeningMode == ScreeningMode.BLOCK_ALL

    val onlyAllowUnsaved: Boolean
        get() = screeningMode == ScreeningMode.UNSAVED_ONLY

    val protectionStatus: ProtectionStatus
        get() = when {
            !permissions.allGranted -> ProtectionStatus.SETUP_REQUIRED
            else -> when (screeningMode) {
                ScreeningMode.BLOCK_ALL -> ProtectionStatus.BLOCK_ALL
                ScreeningMode.UNSAVED_ONLY -> ProtectionStatus.UNSAVED_ONLY
                ScreeningMode.ALLOW_ALL -> ProtectionStatus.PAUSED
                ScreeningMode.CONTACTS_ONLY -> ProtectionStatus.ACTIVE
            }
        }
}
