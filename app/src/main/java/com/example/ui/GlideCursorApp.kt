package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.screens.CustomizeScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.PermissionSetupScreen
import com.example.ui.screens.TestPadScreen
import com.example.ui.theme.GlideCursorTheme

private data class NavTabItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navItems = listOf(
    NavTabItem(
        destination = AppDestination.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Mouse,
        unselectedIcon = Icons.Outlined.Mouse,
        testTag = "nav_home"
    ),
    NavTabItem(
        destination = AppDestination.CUSTOMIZE,
        labelRes = R.string.nav_customize,
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_customize"
    ),
    NavTabItem(
        destination = AppDestination.TEST_PAD,
        labelRes = R.string.nav_test_pad,
        selectedIcon = Icons.Filled.TouchApp,
        unselectedIcon = Icons.Outlined.TouchApp,
        testTag = "nav_test_pad"
    )
)

@Composable
fun GlideCursorApp(
    viewModel: CursorViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val isOverlayLive by viewModel.isOverlayLive.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val showSetupWizard by viewModel.showSetupWizard.collectAsStateWithLifecycle()
    val showDisclosure by viewModel.showAccessibilityDisclosure.collectAsStateWithLifecycle()

    // Automatically refresh permission statuses whenever returning from Android Settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    GlideCursorTheme(darkTheme = settings.darkTheme) {
        if (showSetupWizard) {
            PermissionSetupScreen(
                permissions = permissions,
                canDismissWithBack = settings.onboardingDismissed,
                showDisclosureDialog = showDisclosure,
                onRequestOverlay = viewModel::openOverlaySettings,
                onRequestAccessibility = viewModel::requestAccessibilityDisclosure,
                onConfirmAccessibilityDisclosure = viewModel::openAccessibilitySettingsConfirmed,
                onDismissAccessibilityDisclosure = viewModel::dismissAccessibilityDisclosure,
                onNotificationResult = viewModel::refreshPermissions,
                onRequestBattery = viewModel::openBatterySettings,
                onStartCursorAndContinue = viewModel::startCursorAndDismissSetup,
                onDismissToDashboard = { viewModel.dismissSetupWizard(goToTestPad = false) },
                onTryTestPad = { viewModel.dismissSetupWizard(goToTestPad = true) }
            )
        } else {
            // Return to Home tab on back press from secondary tabs
            BackHandler(enabled = currentTab != AppDestination.HOME) {
                viewModel.selectTab(AppDestination.HOME)
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                val useNavigationRail = maxWidth >= 680.dp

                if (useNavigationRail) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))
                            navItems.forEach { item ->
                                val selected = currentTab == item.destination
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            MainTabContent(
                                currentTab = currentTab,
                                viewModel = viewModel,
                                settings = settings,
                                permissions = permissions,
                                isOverlayLive = isOverlayLive,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 720.dp)
                            )
                        }
                    }
                } else {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                windowInsets = WindowInsets.navigationBars,
                                tonalElevation = 2.dp
                            ) {
                                navItems.forEach { item ->
                                    val selected = currentTab == item.destination
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(item.destination) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = stringResource(item.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(item.labelRes),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        MainTabContent(
                            currentTab = currentTab,
                            viewModel = viewModel,
                            settings = settings,
                            permissions = permissions,
                            isOverlayLive = isOverlayLive,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainTabContent(
    currentTab: AppDestination,
    viewModel: CursorViewModel,
    settings: com.example.model.CursorSettings,
    permissions: com.example.model.PermissionStatus,
    isOverlayLive: Boolean,
    modifier: Modifier = Modifier
) {
    Crossfade(
        targetState = currentTab,
        animationSpec = tween(durationMillis = 180),
        label = "tabCrossfade",
        modifier = modifier
    ) { tab ->
        when (tab) {
            AppDestination.HOME -> HomeDashboardScreen(
                settings = settings,
                permissions = permissions,
                isOverlayLive = isOverlayLive,
                onToggleCursor = viewModel::toggleCursorEnabled,
                onTogglePadMinimized = viewModel::togglePadMinimized,
                onCenterArrow = viewModel::centerArrow,
                onOpenPermissions = viewModel::openSetupWizard,
                onSelectMode = viewModel::setMode,
                onCursorSizeChange = viewModel::setCursorSizeDp,
                onVerticalOffsetChange = viewModel::setVerticalOffsetDp,
                onSpeedChange = viewModel::setSpeedMultiplier,
                onToggleTheme = viewModel::toggleDarkTheme
            )

            AppDestination.CUSTOMIZE -> CustomizeScreen(
                settings = settings,
                onSelectStyle = viewModel::setStyle,
                onCursorSizeChange = viewModel::setCursorSizeDp,
                onVerticalOffsetChange = viewModel::setVerticalOffsetDp,
                onHorizontalOffsetChange = viewModel::setHorizontalOffsetDp,
                onSpeedChange = viewModel::setSpeedMultiplier,
                onFollowAboveFingerChange = viewModel::setFollowAboveFinger,
                onAccelerationChange = viewModel::setAccelerationEnabled,
                onGuideLineChange = viewModel::setShowGuideLine,
                onClickRippleChange = viewModel::setClickRippleEnabled,
                onHapticChange = viewModel::setHapticEnabled,
                onPadScaleChange = viewModel::setPadScale,
                onPadOpacityChange = viewModel::setPadOpacity,
                onScrollStripChange = viewModel::setShowScrollStrip,
                onActionBarChange = viewModel::setShowActionBar,
                onKeepAlwaysVisibleChange = viewModel::setKeepAlwaysVisible,
                onLockPadPositionChange = viewModel::setLockPadPosition,
                onEdgeSideChange = viewModel::setEdgeSide,
                onResetDefaults = viewModel::resetDefaults
            )

            AppDestination.TEST_PAD -> TestPadScreen(
                settings = settings,
                onAdjustVerticalOffset = viewModel::setVerticalOffsetDp,
                onAdjustCursorSize = viewModel::setCursorSizeDp
            )
        }
    }
}
