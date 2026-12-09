package com.example.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface CursorCommand {
    data object CenterArrow : CursorCommand
    data object TogglePadMinimized : CursorCommand
    data object ToggleTouchPaused : CursorCommand
    data object PulsePreviewClick : CursorCommand
}

/**
 * Shared in-memory runtime telemetry between [com.example.service.CursorForegroundService],
 * [com.example.service.CursorAccessibilityService], [com.example.service.CursorTileService],
 * and the Compose UI.
 */
object CursorRuntimeState {
    private val _isOverlayActive = MutableStateFlow(false)
    val isOverlayActive: StateFlow<Boolean> = _isOverlayActive.asStateFlow()

    private val _isAccessibilityConnected = MutableStateFlow(false)
    val isAccessibilityConnected: StateFlow<Boolean> = _isAccessibilityConnected.asStateFlow()

    private val _isUsingAccessibilityOverlay = MutableStateFlow(false)
    val isUsingAccessibilityOverlay: StateFlow<Boolean> = _isUsingAccessibilityOverlay.asStateFlow()

    private val _commands = MutableSharedFlow<CursorCommand>(extraBufferCapacity = 8)
    val commands: SharedFlow<CursorCommand> = _commands.asSharedFlow()

    fun setOverlayActive(active: Boolean) {
        _isOverlayActive.value = active
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _isAccessibilityConnected.value = connected
    }

    fun setUsingAccessibilityOverlay(using: Boolean) {
        _isUsingAccessibilityOverlay.value = using
    }

    fun sendCommand(command: CursorCommand) {
        _commands.tryEmit(command)
    }
}
