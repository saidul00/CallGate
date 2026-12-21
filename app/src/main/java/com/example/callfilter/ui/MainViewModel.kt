package com.example.callfilter.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.callfilter.data.preferences.CallFilterPreferencesRepository
import com.example.callfilter.data.system.PermissionStatusProvider
import com.example.callfilter.data.system.PermissionsSnapshot
import com.example.callfilter.domain.model.AllowUnknownMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val preferencesRepository: CallFilterPreferencesRepository,
    private val permissionStatusProvider: PermissionStatusProvider,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val permissionsState = MutableStateFlow(permissionStatusProvider.getSnapshot())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val tickerNowMs = preferencesRepository.settingsFlow
        .flatMapLatest { snapshot ->
            val now = clockMs()
            val bypass = snapshot.resolveBypassState(now)
            if (bypass.isAllowingUnknown && bypass.expiresAtEpochMs != null) {
                flow {
                    while (true) {
                        val current = clockMs()
                        emit(current)
                        if (current >= bypass.expiresAtEpochMs) {
                            preferencesRepository.clearExpiredBypassIfNeeded(current)
                            break
                        }
                        delay(1_000L)
                    }
                }
            } else {
                flowOf(now)
            }
        }
        .distinctUntilChanged()

    val uiState: StateFlow<MainUiState> = combine(
        preferencesRepository.settingsFlow,
        permissionsState,
        tickerNowMs,
    ) { settings, permissions, nowMs ->
        val policy = settings.resolvePolicy(nowMs)
        MainUiState(
            permissions = permissions,
            screeningMode = policy.mode,
            bypassState = policy.bypassState,
            selectedBypassDuration = settings.preferredTimedMode,
            remainingMillis = policy.bypassState.remainingMs(nowMs),
            blockedCallsCount = settings.blockedCallsCount,
            isLoaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(permissions = permissionsState.value),
    )

    fun refreshPermissions() {
        permissionsState.value = permissionStatusProvider.getSnapshot()
    }

    fun onToggleBlockAllCalls(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBlockAllCalls(enabled)
        }
    }

    fun onToggleOnlyAllowUnsaved(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setOnlyAllowUnsaved(enabled)
        }
    }

    fun onToggleAllowUnknown(enabled: Boolean) {
        viewModelScope.launch {
            val now = clockMs()
            if (enabled) {
                val durationMode = uiState.value.selectedBypassDuration
                    .takeIf { it != AllowUnknownMode.OFF }
                    ?: AllowUnknownMode.TIMED_30_MIN
                preferencesRepository.setAllowUnknownMode(durationMode, now)
            } else {
                preferencesRepository.setAllowUnknownMode(AllowUnknownMode.OFF, now)
            }
        }
    }

    fun onSelectBypassDuration(mode: AllowUnknownMode) {
        viewModelScope.launch {
            preferencesRepository.selectPreferredBypassMode(mode, clockMs())
        }
    }

    class Factory(
        private val preferencesRepository: CallFilterPreferencesRepository,
        private val permissionStatusProvider: PermissionStatusProvider,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                preferencesRepository = preferencesRepository,
                permissionStatusProvider = permissionStatusProvider,
            ) as T
        }
    }
}
