package com.example.ui

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.CursorCommand
import com.example.data.CursorPreferencesRepository
import com.example.data.CursorRuntimeState
import com.example.data.PermissionChecker
import com.example.model.CursorMode
import com.example.model.CursorSettings
import com.example.model.CursorStyle
import com.example.model.EdgeSide
import com.example.model.PermissionStatus
import com.example.service.CursorForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AppDestination {
    HOME,
    CUSTOMIZE,
    TEST_PAD
}

class CursorViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = CursorPreferencesRepository.getInstance(appContext)

    val settings: StateFlow<CursorSettings> = repository.settingsFlow
    val isOverlayLive: StateFlow<Boolean> = CursorRuntimeState.isOverlayActive
    val isUsingAccessibilityOverlay: StateFlow<Boolean> = CursorRuntimeState.isUsingAccessibilityOverlay

    private val _permissions = MutableStateFlow(PermissionChecker.checkAll(appContext))
    val permissions: StateFlow<PermissionStatus> = _permissions.asStateFlow()

    private val _currentTab = MutableStateFlow(AppDestination.HOME)
    val currentTab: StateFlow<AppDestination> = _currentTab.asStateFlow()

    private val _showSetupWizard = MutableStateFlow(
        !_permissions.value.allRequiredGranted && !repository.settingsFlow.value.onboardingDismissed
    )
    val showSetupWizard: StateFlow<Boolean> = _showSetupWizard.asStateFlow()

    private val _showAccessibilityDisclosure = MutableStateFlow(false)
    val showAccessibilityDisclosure: StateFlow<Boolean> = _showAccessibilityDisclosure.asStateFlow()

    init {
        viewModelScope.launch {
            CursorRuntimeState.isAccessibilityConnected.collect {
                refreshPermissions()
            }
        }
        // If settings already indicate cursor should be enabled and permissions exist, ensure service runs.
        if (repository.settingsFlow.value.isCursorEnabled && _permissions.value.canShowOverlay) {
            CursorForegroundService.start(appContext)
        }
    }

    fun refreshPermissions() {
        val updated = PermissionChecker.checkAll(appContext)
        _permissions.value = updated
        if (repository.settingsFlow.value.isCursorEnabled && updated.canShowOverlay && !CursorRuntimeState.isOverlayActive.value) {
            CursorForegroundService.start(appContext)
        }
    }

    fun selectTab(tab: AppDestination) {
        _currentTab.value = tab
    }

    fun openSetupWizard() {
        refreshPermissions()
        _showSetupWizard.value = true
    }

    fun dismissSetupWizard(goToTestPad: Boolean = false) {
        repository.update { it.copy(onboardingDismissed = true) }
        _showSetupWizard.value = false
        if (goToTestPad) {
            _currentTab.value = AppDestination.TEST_PAD
        }
    }

    fun startCursorAndDismissSetup() {
        refreshPermissions()
        repository.update { it.copy(onboardingDismissed = true) }
        if (_permissions.value.canShowOverlay) {
            CursorForegroundService.start(appContext)
            _showSetupWizard.value = false
            _currentTab.value = AppDestination.HOME
        } else {
            Toast.makeText(
                appContext,
                appContext.getString(R.string.overlay_missing_toast),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun toggleCursorEnabled() {
        refreshPermissions()
        val currentlyOn = settings.value.isCursorEnabled
        if (currentlyOn) {
            CursorForegroundService.stop(appContext)
        } else {
            if (_permissions.value.canShowOverlay) {
                CursorForegroundService.start(appContext)
            } else {
                _showSetupWizard.value = true
            }
        }
    }

    fun togglePadMinimized() {
        if (settings.value.mode == CursorMode.FULL_SCREEN) {
            toggleTouchPaused()
            return
        }
        CursorRuntimeState.sendCommand(CursorCommand.TogglePadMinimized)
        if (!CursorRuntimeState.isOverlayActive.value) {
            repository.update { it.copy(isPadMinimized = !it.isPadMinimized) }
        }
    }

    fun toggleTouchPaused() {
        CursorRuntimeState.sendCommand(CursorCommand.ToggleTouchPaused)
        if (!CursorRuntimeState.isOverlayActive.value) {
            repository.update { it.copy(isTouchPaused = !it.isTouchPaused) }
        }
    }

    fun centerArrow() {
        CursorRuntimeState.sendCommand(CursorCommand.CenterArrow)
    }

    fun requestAccessibilityDisclosure() {
        _showAccessibilityDisclosure.value = true
    }

    fun dismissAccessibilityDisclosure() {
        _showAccessibilityDisclosure.value = false
    }

    fun openOverlaySettings() {
        PermissionChecker.openOverlaySettings(appContext)
    }

    fun openAccessibilitySettingsConfirmed() {
        _showAccessibilityDisclosure.value = false
        PermissionChecker.openAccessibilitySettings(appContext)
    }

    fun openBatterySettings() {
        PermissionChecker.openBatteryOptimizationSettings(appContext)
    }

    // --- Settings mutations ---

    fun setMode(mode: CursorMode) {
        repository.update { cur ->
            cur.copy(
                mode = mode,
                isTouchPaused = false,
                isPadMinimized = mode == CursorMode.EDGE_HANDLE
            )
        }
    }

    fun setFollowAboveFinger(enabled: Boolean) {
        repository.update { it.copy(followAboveFinger = enabled) }
    }

    fun setStyle(style: CursorStyle) {
        repository.update { it.copy(style = style) }
    }

    fun setCursorSizeDp(value: Float) {
        repository.update { it.copy(cursorSizeDp = value) }
    }

    fun setVerticalOffsetDp(value: Float) {
        repository.update { it.copy(verticalOffsetDp = value) }
    }

    fun setHorizontalOffsetDp(value: Float) {
        repository.update { it.copy(horizontalOffsetDp = value) }
    }

    fun setSpeedMultiplier(value: Float) {
        repository.update { it.copy(speedMultiplier = value) }
    }

    fun setAccelerationEnabled(enabled: Boolean) {
        repository.update { it.copy(accelerationEnabled = enabled) }
    }

    fun setShowGuideLine(enabled: Boolean) {
        repository.update { it.copy(showGuideLine = enabled) }
    }

    fun setClickRippleEnabled(enabled: Boolean) {
        repository.update { it.copy(clickRippleEnabled = enabled) }
    }

    fun setHapticEnabled(enabled: Boolean) {
        repository.update { it.copy(hapticEnabled = enabled) }
    }

    fun setPadScale(value: Float) {
        repository.update { it.copy(padScale = value) }
    }

    fun setPadOpacity(value: Float) {
        repository.update { it.copy(padOpacity = value) }
    }

    fun setShowScrollStrip(enabled: Boolean) {
        repository.update { it.copy(showScrollStrip = enabled) }
    }

    fun setShowActionBar(enabled: Boolean) {
        repository.update { it.copy(showActionBar = enabled) }
    }

    fun setKeepAlwaysVisible(enabled: Boolean) {
        repository.update { it.copy(keepAlwaysVisible = enabled) }
    }

    fun setLockPadPosition(enabled: Boolean) {
        repository.update { it.copy(lockPadPosition = enabled) }
    }

    fun setEdgeSide(side: EdgeSide) {
        repository.update { it.copy(edgeSide = side) }
    }

    fun toggleDarkTheme() {
        repository.update { it.copy(darkTheme = !it.darkTheme) }
    }

    fun resetDefaults() {
        repository.resetAppearanceToDefaults()
    }
}
