package com.example.callfilter.domain.model

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Defines how temporary unknown-call allowance is configured by the user.
 */
enum class AllowUnknownMode(
    val storageKey: String,
    val duration: Duration?,
) {
    OFF(storageKey = "off", duration = null),
    TIMED_30_MIN(storageKey = "timed_30_min", duration = 30.minutes),
    TIMED_1_HOUR(storageKey = "timed_1_hour", duration = 1.hours),
    UNTIL_TURNED_OFF(storageKey = "until_turned_off", duration = null),
    ;

    companion object {
        fun fromStorageKey(key: String?): AllowUnknownMode =
            entries.firstOrNull { it.storageKey == key } ?: OFF
    }
}

/**
 * Resolved snapshot of the temporary bypass state at a specific point in time.
 */
data class BypassState(
    val mode: AllowUnknownMode,
    val expiresAtEpochMs: Long?,
    val isAllowingUnknown: Boolean,
) {
    fun remainingMs(nowEpochMs: Long): Long? {
        if (!isAllowingUnknown || mode == AllowUnknownMode.UNTIL_TURNED_OFF) return null
        val expiresAt = expiresAtEpochMs ?: return null
        return (expiresAt - nowEpochMs).coerceAtLeast(0L)
    }

    companion object {
        val INACTIVE = BypassState(
            mode = AllowUnknownMode.OFF,
            expiresAtEpochMs = null,
            isAllowingUnknown = false,
        )
    }
}

/**
 * Mutually exclusive active screening mode for incoming calls.
 */
enum class ScreeningMode {
    CONTACTS_ONLY,
    ALLOW_ALL,
    BLOCK_ALL,
    UNSAVED_ONLY,
}

/**
 * Effective call-screening policy resolved at a specific point in time.
 */
data class CallFilterPolicy(
    val mode: ScreeningMode,
    val bypassState: BypassState,
) {
    companion object {
        val DEFAULT = CallFilterPolicy(
            mode = ScreeningMode.CONTACTS_ONLY,
            bypassState = BypassState.INACTIVE,
        )
    }
}
