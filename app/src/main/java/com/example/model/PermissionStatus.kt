package com.example.model

import android.os.Build

data class PermissionStatus(
    val canDrawOverlays: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val isNotificationGranted: Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU,
    val isBatteryUnrestricted: Boolean = false
) {
    val needsNotificationPermission: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val requiredTotalCount: Int
        get() = if (needsNotificationPermission) 3 else 2

    val requiredGrantedCount: Int
        get() {
            var count = 0
            if (canDrawOverlays) count++
            if (isAccessibilityEnabled) count++
            if (needsNotificationPermission && isNotificationGranted) count++
            return count
        }

    val allRequiredGranted: Boolean
        get() = canDrawOverlays && isAccessibilityEnabled && isNotificationGranted

    /** Overlay can be displayed if either SYSTEM_ALERT_WINDOW or AccessibilityService is enabled. */
    val canShowOverlay: Boolean
        get() = canDrawOverlays || isAccessibilityEnabled
}
