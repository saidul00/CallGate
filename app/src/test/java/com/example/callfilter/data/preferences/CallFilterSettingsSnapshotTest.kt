package com.example.callfilter.data.preferences

import com.example.callfilter.domain.model.AllowUnknownMode
import com.example.callfilter.domain.model.ScreeningMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallFilterSettingsSnapshotTest {

    @Test
    fun `timed mode is active before expiry and inactive at or after expiry`() {
        val snapshot = CallFilterSettingsSnapshot(
            storedMode = AllowUnknownMode.TIMED_30_MIN,
            expiresAtEpochMs = 1_800_000L,
            preferredTimedMode = AllowUnknownMode.TIMED_30_MIN,
            blockedCallsCount = 3,
            lastBlockedAtEpochMs = 1_000L,
        )

        val active = snapshot.resolveBypassState(nowEpochMs = 1_000_000L)
        assertTrue(active.isAllowingUnknown)
        assertEquals(800_000L, active.remainingMs(1_000_000L))

        val expired = snapshot.resolveBypassState(nowEpochMs = 1_800_000L)
        assertFalse(expired.isAllowingUnknown)
        assertEquals(AllowUnknownMode.OFF, expired.mode)
        assertNull(expired.remainingMs(1_800_000L))
    }

    @Test
    fun `until turned off mode stays active without expiry`() {
        val snapshot = CallFilterSettingsSnapshot(
            storedMode = AllowUnknownMode.UNTIL_TURNED_OFF,
            expiresAtEpochMs = null,
            preferredTimedMode = AllowUnknownMode.UNTIL_TURNED_OFF,
            blockedCallsCount = 0,
            lastBlockedAtEpochMs = null,
        )

        val state = snapshot.resolveBypassState(nowEpochMs = 999_999_999L)
        assertTrue(state.isAllowingUnknown)
        assertEquals(AllowUnknownMode.UNTIL_TURNED_OFF, state.mode)
        assertNull(state.remainingMs(999_999_999L))
    }

    @Test
    fun `block all calls overrides other modes in resolved policy`() {
        val snapshot = CallFilterSettingsSnapshot(
            blockAllCalls = true,
            onlyAllowUnsaved = true,
            storedMode = AllowUnknownMode.UNTIL_TURNED_OFF,
            expiresAtEpochMs = null,
            preferredTimedMode = AllowUnknownMode.TIMED_30_MIN,
            blockedCallsCount = 5,
            lastBlockedAtEpochMs = 2_000L,
        )

        val policy = snapshot.resolvePolicy(nowEpochMs = 3_000L)
        assertEquals(ScreeningMode.BLOCK_ALL, policy.mode)
        assertFalse(policy.bypassState.isAllowingUnknown)
    }

    @Test
    fun `only allow unsaved mode overrides bypass state in resolved policy`() {
        val snapshot = CallFilterSettingsSnapshot(
            blockAllCalls = false,
            onlyAllowUnsaved = true,
            storedMode = AllowUnknownMode.UNTIL_TURNED_OFF,
            expiresAtEpochMs = null,
            preferredTimedMode = AllowUnknownMode.TIMED_30_MIN,
            blockedCallsCount = 1,
            lastBlockedAtEpochMs = 1_000L,
        )

        val policy = snapshot.resolvePolicy(nowEpochMs = 3_000L)
        assertEquals(ScreeningMode.UNSAVED_ONLY, policy.mode)
        assertFalse(policy.bypassState.isAllowingUnknown)
    }
}
