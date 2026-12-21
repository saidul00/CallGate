package com.example.callfilter.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.callfilter.domain.model.AllowUnknownMode
import com.example.callfilter.domain.model.BypassState
import com.example.callfilter.domain.model.CallFilterPolicy
import com.example.callfilter.domain.model.ScreeningMode
import com.example.callfilter.domain.usecase.CallFilterConfigReader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private const val DATASTORE_NAME = "call_filter_settings"
private const val LEGACY_PREFS_NAME = "call_filter_prefs"

private val Context.callFilterDataStore: DataStore<Preferences> by preferencesDataStore(
    name = DATASTORE_NAME,
    produceMigrations = { context ->
        listOf(SharedPreferencesMigration(context, LEGACY_PREFS_NAME))
    },
)

data class CallFilterSettingsSnapshot(
    val blockAllCalls: Boolean = false,
    val onlyAllowUnsaved: Boolean = false,
    val storedMode: AllowUnknownMode,
    val expiresAtEpochMs: Long?,
    val preferredTimedMode: AllowUnknownMode,
    val blockedCallsCount: Int,
    val lastBlockedAtEpochMs: Long?,
) {
    fun resolveBypassState(nowEpochMs: Long): BypassState {
        if (blockAllCalls || onlyAllowUnsaved) return BypassState.INACTIVE
        return when (storedMode) {
            AllowUnknownMode.OFF -> BypassState.INACTIVE
            AllowUnknownMode.UNTIL_TURNED_OFF -> BypassState(
                mode = AllowUnknownMode.UNTIL_TURNED_OFF,
                expiresAtEpochMs = null,
                isAllowingUnknown = true,
            )
            AllowUnknownMode.TIMED_30_MIN,
            AllowUnknownMode.TIMED_1_HOUR,
            -> {
                val expiresAt = expiresAtEpochMs
                if (expiresAt != null && nowEpochMs < expiresAt) {
                    BypassState(
                        mode = storedMode,
                        expiresAtEpochMs = expiresAt,
                        isAllowingUnknown = true,
                    )
                } else {
                    BypassState.INACTIVE
                }
            }
        }
    }

    fun resolvePolicy(nowEpochMs: Long): CallFilterPolicy {
        if (blockAllCalls) {
            return CallFilterPolicy(
                mode = ScreeningMode.BLOCK_ALL,
                bypassState = BypassState.INACTIVE,
            )
        }
        if (onlyAllowUnsaved) {
            return CallFilterPolicy(
                mode = ScreeningMode.UNSAVED_ONLY,
                bypassState = BypassState.INACTIVE,
            )
        }
        val bypass = resolveBypassState(nowEpochMs)
        return CallFilterPolicy(
            mode = if (bypass.isAllowingUnknown) ScreeningMode.ALLOW_ALL else ScreeningMode.CONTACTS_ONLY,
            bypassState = bypass,
        )
    }
}

class CallFilterPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : CallFilterConfigReader {

    constructor(context: Context) : this(context.applicationContext.callFilterDataStore)

    val settingsFlow: Flow<CallFilterSettingsSnapshot> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs.toSnapshot() }

    override suspend fun getActivePolicy(nowEpochMs: Long): CallFilterPolicy {
        return settingsFlow.first().resolvePolicy(nowEpochMs)
    }

    suspend fun setBlockAllCalls(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_BLOCK_ALL_CALLS] = enabled
            if (enabled) {
                prefs[KEY_ONLY_ALLOW_UNSAVED] = false
                prefs[KEY_ALLOW_MODE] = AllowUnknownMode.OFF.storageKey
                prefs.remove(KEY_EXPIRES_AT_EPOCH_MS)
            }
        }
    }

    suspend fun setOnlyAllowUnsaved(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_ONLY_ALLOW_UNSAVED] = enabled
            if (enabled) {
                prefs[KEY_BLOCK_ALL_CALLS] = false
                prefs[KEY_ALLOW_MODE] = AllowUnknownMode.OFF.storageKey
                prefs.remove(KEY_EXPIRES_AT_EPOCH_MS)
            }
        }
    }

    suspend fun setAllowUnknownMode(mode: AllowUnknownMode, nowEpochMs: Long) {
        dataStore.edit { prefs ->
            prefs.remove(KEY_LEGACY_ALLOW_DELIVERY)
            prefs[KEY_ALLOW_MODE] = mode.storageKey

            when (mode) {
                AllowUnknownMode.OFF -> {
                    prefs.remove(KEY_EXPIRES_AT_EPOCH_MS)
                }
                AllowUnknownMode.UNTIL_TURNED_OFF -> {
                    prefs[KEY_BLOCK_ALL_CALLS] = false
                    prefs[KEY_ONLY_ALLOW_UNSAVED] = false
                    prefs.remove(KEY_EXPIRES_AT_EPOCH_MS)
                    prefs[KEY_PREFERRED_BYPASS_MODE] = mode.storageKey
                }
                AllowUnknownMode.TIMED_30_MIN,
                AllowUnknownMode.TIMED_1_HOUR,
                -> {
                    val durationMs = mode.duration?.inWholeMilliseconds ?: 0L
                    prefs[KEY_BLOCK_ALL_CALLS] = false
                    prefs[KEY_ONLY_ALLOW_UNSAVED] = false
                    prefs[KEY_EXPIRES_AT_EPOCH_MS] = nowEpochMs + durationMs
                    prefs[KEY_PREFERRED_BYPASS_MODE] = mode.storageKey
                }
            }
        }
    }

    suspend fun selectPreferredBypassMode(mode: AllowUnknownMode, nowEpochMs: Long) {
        if (mode == AllowUnknownMode.OFF) {
            setAllowUnknownMode(AllowUnknownMode.OFF, nowEpochMs)
            return
        }
        val current = settingsFlow.first().resolveBypassState(nowEpochMs)
        if (current.isAllowingUnknown) {
            setAllowUnknownMode(mode, nowEpochMs)
        } else {
            dataStore.edit { prefs ->
                prefs[KEY_PREFERRED_BYPASS_MODE] = mode.storageKey
            }
        }
    }

    suspend fun clearExpiredBypassIfNeeded(nowEpochMs: Long) {
        dataStore.edit { prefs ->
            val snapshot = prefs.toSnapshot()
            val isTimed = snapshot.storedMode == AllowUnknownMode.TIMED_30_MIN ||
                snapshot.storedMode == AllowUnknownMode.TIMED_1_HOUR
            val expiresAt = snapshot.expiresAtEpochMs
            if (isTimed && (expiresAt == null || nowEpochMs >= expiresAt)) {
                prefs[KEY_ALLOW_MODE] = AllowUnknownMode.OFF.storageKey
                prefs.remove(KEY_EXPIRES_AT_EPOCH_MS)
            }
        }
    }

    suspend fun recordBlockedCall(nowEpochMs: Long) {
        dataStore.edit { prefs ->
            val currentCount = prefs[KEY_BLOCKED_COUNT] ?: 0
            prefs[KEY_BLOCKED_COUNT] = currentCount + 1
            prefs[KEY_LAST_BLOCKED_EPOCH_MS] = nowEpochMs
        }
    }

    private fun Preferences.toSnapshot(): CallFilterSettingsSnapshot {
        val rawMode = this[KEY_ALLOW_MODE]
        val legacyAllow = this[KEY_LEGACY_ALLOW_DELIVERY] ?: false
        val resolvedMode = when {
            rawMode != null -> AllowUnknownMode.fromStorageKey(rawMode)
            legacyAllow -> AllowUnknownMode.UNTIL_TURNED_OFF
            else -> AllowUnknownMode.OFF
        }

        val preferredMode = AllowUnknownMode.fromStorageKey(this[KEY_PREFERRED_BYPASS_MODE])
            .takeIf { it != AllowUnknownMode.OFF }
            ?: AllowUnknownMode.TIMED_30_MIN

        return CallFilterSettingsSnapshot(
            blockAllCalls = this[KEY_BLOCK_ALL_CALLS] ?: false,
            onlyAllowUnsaved = this[KEY_ONLY_ALLOW_UNSAVED] ?: false,
            storedMode = resolvedMode,
            expiresAtEpochMs = this[KEY_EXPIRES_AT_EPOCH_MS],
            preferredTimedMode = preferredMode,
            blockedCallsCount = this[KEY_BLOCKED_COUNT] ?: 0,
            lastBlockedAtEpochMs = this[KEY_LAST_BLOCKED_EPOCH_MS],
        )
    }

    companion object {
        private val KEY_BLOCK_ALL_CALLS = booleanPreferencesKey("block_all_calls")
        private val KEY_ONLY_ALLOW_UNSAVED = booleanPreferencesKey("only_allow_unsaved")
        private val KEY_ALLOW_MODE = stringPreferencesKey("allow_unknown_mode")
        private val KEY_EXPIRES_AT_EPOCH_MS = longPreferencesKey("allow_unknown_expires_at_ms")
        private val KEY_PREFERRED_BYPASS_MODE = stringPreferencesKey("preferred_bypass_mode")
        private val KEY_BLOCKED_COUNT = intPreferencesKey("blocked_calls_count")
        private val KEY_LAST_BLOCKED_EPOCH_MS = longPreferencesKey("last_blocked_at_ms")
        private val KEY_LEGACY_ALLOW_DELIVERY = booleanPreferencesKey("allow_delivery_calls")
    }
}
