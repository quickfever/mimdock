package com.example.ui

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.DockPosition
import com.example.model.DockTab
import com.example.model.LandscapeDockMode
import com.example.ui.components.AppleGlassBackground
import com.example.ui.components.FloatingDockBar
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleIndigo
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.FrostedGlassCard
import com.example.ui.theme.FrostedGlassElevated
import com.example.ui.theme.GlassShadowAmbient
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary

@Composable
fun DockStudioScreen(
    viewModel: DockViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = uiState.selectedTab != DockTab.DOCK) {
        viewModel.selectTab(DockTab.DOCK)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    val requestNotificationsIfNeeded = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !uiState.permissions.hasNotificationPermission
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val dockPosition = uiState.preferences.dockPosition
    val isVerticalSidebar = dockPosition.isVerticalSidebar
    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val statusBarTopPx = WindowInsets.statusBars.getTop(density)
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
    val hidePreviewForKeyboard = uiState.preferences.autoHideOnKeyboard && isKeyboardOpen
    val hideForLandscape = uiState.preferences.landscapeMode == LandscapeDockMode.AUTO_HIDE && isLandscape
    val compactScale = (uiState.preferences.iconSizeDp / 36f).coerceIn(0.5f, 1f)
    val sidebarWidthClearance = (uiState.preferences.iconSizeDp + 24f * compactScale + 10f).dp
    val bottomClearance = navBarBottomDp + if (isVerticalSidebar || hideForLandscape) {
        28.dp
    } else {
        (uiState.preferences.iconSizeDp + 74f * compactScale).dp + uiState.preferences.bottomOffsetDp.dp
    }
    val startClearance = if (!hideForLandscape && dockPosition == DockPosition.LEFT_VERTICAL) sidebarWidthClearance else 0.dp
    val endClearance = if (!hideForLandscape && dockPosition == DockPosition.RIGHT_VERTICAL) sidebarWidthClearance else 0.dp

    // Live drag-to-shift state for the in-app sidebar preview
    var liveFraction by remember { mutableFloatStateOf(uiState.preferences.sidebarVerticalFraction) }
    var isDraggingPreview by remember { mutableStateOf(false) }
    var measuredPreviewHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(dockPosition) {
        isDraggingPreview = false
        measuredPreviewHeightPx = 0
    }

    LaunchedEffect(uiState.preferences.sidebarVerticalFraction, isDraggingPreview) {
        if (!isDraggingPreview) {
            liveFraction = uiState.preferences.sidebarVerticalFraction
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val statusBarReservePx = statusBarTopPx.takeIf { it > 0 }?.toFloat() ?: with(density) { 44.dp.toPx() }
        val bottomBaseOffsetPx = with(density) { (navBarBottomDp + uiState.preferences.bottomOffsetDp.dp).toPx() }
        val dockHeightPx = if (measuredPreviewHeightPx > 0) measuredPreviewHeightPx.toFloat() else with(density) { 320.dp.toPx() }
        val maxShiftPx = (containerHeightPx - dockHeightPx - statusBarReservePx - bottomBaseOffsetPx).coerceAtLeast(1f)

        val targetBottomPaddingDp = if (isVerticalSidebar) {
            val shiftPx = bottomBaseOffsetPx + ((1f - liveFraction.coerceIn(0f, 1f)) * maxShiftPx)
            with(density) { shiftPx.toDp() }
        } else {
            navBarBottomDp + uiState.preferences.bottomOffsetDp.dp
        }

        val animatedBottomPadding by animateDpAsState(
            targetValue = targetBottomPaddingDp,
            animationSpec = if (isDraggingPreview) tween(0) else spring(dampingRatio = 0.78f, stiffness = 420f),
            label = "preview_sidebar_shift_dp"
        )

        // Luminous Apple frosted white glass atmospheric backdrop
        AppleGlassBackground(modifier = Modifier.fillMaxSize())

        // Main studio column
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
        ) {
            FlowDockTopHeader(
                isOverlayActive = uiState.isOverlayActive,
                runningCount = uiState.runningApps.size
            )

            ModeSegmentBar(
                selectedTab = uiState.selectedTab,
                onSelectTab = viewModel::selectTab,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            AnimatedContent(
                targetState = uiState.selectedTab,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(130))
                },
                modifier = Modifier.weight(1f),
                label = "studio_tab_content"
            ) { tab ->
                when (tab) {
                    DockTab.DOCK -> DockHubTab(
                        uiState = uiState,
                        bottomClearance = bottomClearance,
                        startClearance = startClearance,
                        endClearance = endClearance,
                        onToggleOverlay = {
                            if (!uiState.isOverlayActive &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !uiState.permissions.hasNotificationPermission
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            viewModel.togglePermanentOverlay()
                        },
                        onSelectDockPosition = viewModel::updateDockPosition,
                        onSelectSidebarFraction = viewModel::updateSidebarVerticalFraction,
                        onRequestOverlayPermission = viewModel::openOverlayPermissionSettings,
                        onRequestUsagePermission = viewModel::openUsageAccessSettings,
                        onRequestNotificationPermission = requestNotificationsIfNeeded,
                        onRefreshRunning = viewModel::refreshRunningAppsManual,
                        onMovePinnedApp = viewModel::movePinnedApp,
                        onRemovePinnedApp = viewModel::removePinnedApp,
                        onTogglePinApp = viewModel::togglePinnedApp,
                        onHideApp = viewModel::hideApp,
                        onLaunchApp = viewModel::launchApp,
                        onOpenAppsTab = { viewModel.selectTab(DockTab.APPS) }
                    )

                    DockTab.APPS -> AppsPickerTab(
                        uiState = uiState,
                        bottomClearance = bottomClearance,
                        startClearance = startClearance,
                        endClearance = endClearance,
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onSelectFilter = viewModel::selectAppsFilter,
                        onTogglePin = viewModel::togglePinnedApp,
                        onToggleHide = viewModel::toggleHiddenApp,
                        onUnhideAll = viewModel::unhideAllApps,
                        onLaunchApp = viewModel::launchApp
                    )

                    DockTab.MOTION -> MotionStyleTab(
                        uiState = uiState,
                        bottomClearance = bottomClearance,
                        startClearance = startClearance,
                        endClearance = endClearance,
                        onSelectDockPosition = viewModel::updateDockPosition,
                        onSelectSidebarFraction = viewModel::updateSidebarVerticalFraction,
                        onToggleAllowSidebarDrag = viewModel::updateAllowSidebarDrag,
                        onSelectLandscapeMode = viewModel::updateLandscapeMode,
                        onSelectPreset = viewModel::updateAnimationPreset,
                        onIconSizeChange = viewModel::updateIconSize,
                        onGlassOpacityChange = viewModel::updateGlassOpacity,
                        onCornerRadiusChange = viewModel::updateCornerRadius,
                        onBottomOffsetChange = viewModel::updateBottomOffset,
                        onMaxRunningChange = viewModel::updateMaxRunningApps,
                        onToggleShowRunning = viewModel::updateShowRunningTray,
                        onToggleShowDots = viewModel::updateShowRunningDots,
                        onToggleShowTooltip = viewModel::updateShowTouchTooltip,
                        onToggleHaptics = viewModel::updateHapticFeedback,
                        onToggleAutoHideKeyboard = viewModel::updateAutoHideOnKeyboard,
                        onToggleStartOnBoot = viewModel::updateStartOnBoot
                    )
                }
            }
        }

        // Live Permanent Dock Anchor (Bottom Bar OR Right/Left Shiftable Vertical Sidebar)
        val previewAlignment = when (dockPosition) {
            DockPosition.RIGHT_VERTICAL -> Alignment.BottomEnd
            DockPosition.LEFT_VERTICAL -> Alignment.BottomStart
            DockPosition.BOTTOM_HORIZONTAL -> Alignment.BottomCenter
        }

        AnimatedVisibility(
            visible = !uiState.isOverlayActive && !hidePreviewForKeyboard && !hideForLandscape,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(previewAlignment)
                .padding(bottom = animatedBottomPadding)
                .onSizeChanged { size ->
                    if (size.height > 0) {
                        measuredPreviewHeightPx = size.height
                    }
                }
        ) {
            FloatingDockBar(
                pinnedApps = uiState.pinnedApps,
                runningOnlyApps = uiState.runningOnlyApps,
                preferences = uiState.preferences.copy(sidebarVerticalFraction = liveFraction),
                onLaunchApp = viewModel::launchApp,
                onTogglePin = viewModel::togglePinnedApp,
                onHideApp = viewModel::hideApp,
                onOpenAppInfo = viewModel::openAppInfo,
                isLandscape = isLandscape,
                onSidebarDragDelta = { dragAmountPx ->
                    isDraggingPreview = true
                    liveFraction = (liveFraction + (dragAmountPx / maxShiftPx)).coerceIn(0f, 1f)
                },
                onSidebarDragEnd = {
                    isDraggingPreview = false
                    viewModel.updateSidebarVerticalFraction(liveFraction)
                }
            )
        }
    }
}

@Composable
private fun FlowDockTopHeader(
    isOverlayActive: Boolean,
    runningCount: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .shadow(6.dp, RoundedCornerShape(12.dp), ambientColor = AppleBlue.copy(alpha = 0.35f))
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(listOf(AppleBlue, AppleIndigo))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ViewCarousel,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
            }
        }

        Row(
            modifier = Modifier
                .shadow(5.dp, CircleShape, ambientColor = GlassShadowAmbient)
                .clip(CircleShape)
                .background(FrostedGlassElevated)
                .border(
                    1.dp,
                    if (isOverlayActive) EmeraldReady.copy(alpha = 0.4f) else Color.White,
                    CircleShape
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isOverlayActive) EmeraldReady else AppleBlue)
            )
            Text(
                text = if (isOverlayActive) "Live Overlay" else "$runningCount Active",
                style = MaterialTheme.typography.labelSmall,
                color = if (isOverlayActive) EmeraldReady else InkPrimary
            )
        }
    }
}

@Composable
private fun ModeSegmentBar(
    selectedTab: DockTab,
    onSelectTab: (DockTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(18.dp), ambientColor = GlassShadowAmbient)
            .clip(RoundedCornerShape(18.dp))
            .background(FrostedGlassCard)
            .border(1.dp, Color.White, RoundedCornerShape(18.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SegmentItem(
            label = stringResource(R.string.tab_dock),
            icon = Icons.Rounded.Layers,
            selected = selectedTab == DockTab.DOCK,
            onClick = { onSelectTab(DockTab.DOCK) },
            modifier = Modifier
                .weight(1f)
                .testTag("tab_dock")
        )
        SegmentItem(
            label = stringResource(R.string.tab_apps),
            icon = Icons.Rounded.Apps,
            selected = selectedTab == DockTab.APPS,
            onClick = { onSelectTab(DockTab.APPS) },
            modifier = Modifier
                .weight(1f)
                .testTag("tab_apps")
        )
        SegmentItem(
            label = stringResource(R.string.tab_motion),
            icon = Icons.Rounded.Tune,
            selected = selectedTab == DockTab.MOTION,
            onClick = { onSelectTab(DockTab.MOTION) },
            modifier = Modifier
                .weight(1f)
                .testTag("tab_motion")
        )
    }
}

@Composable
private fun SegmentItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) Color.White else Color.Transparent,
        label = "segment_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) AppleBlue else InkSecondary,
        label = "segment_fg"
    )

    Row(
        modifier = modifier
            .height(42.dp)
            .then(
                if (selected) Modifier.shadow(4.dp, RoundedCornerShape(14.dp), ambientColor = GlassShadowAmbient)
                else Modifier
            )
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor
        )
    }
}
