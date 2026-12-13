package com.example.ui

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.HideSource
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignCenter
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DockPreferencesRepository
import com.example.model.AppsFilter
import com.example.model.DockAnimationPreset
import com.example.model.DockAppInfo
import com.example.model.DockPosition
import com.example.model.LandscapeDockMode
import com.example.ui.theme.AmberPending
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleBlueSoft
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.FrostedGlassCard
import com.example.ui.theme.FrostedGlassChip
import com.example.ui.theme.FrostedGlassElevated
import com.example.ui.theme.GlassHairlineStroke
import com.example.ui.theme.GlassShadowAmbient
import com.example.ui.theme.GlassSpecularRim
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun DockHubTab(
    uiState: DockUiState,
    bottomClearance: Dp,
    startClearance: Dp,
    endClearance: Dp,
    onToggleOverlay: () -> Unit,
    onSelectDockPosition: (DockPosition) -> Unit,
    onSelectSidebarFraction: (Float) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestUsagePermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRefreshRunning: () -> Unit,
    onMovePinnedApp: (String, Int) -> Unit,
    onRemovePinnedApp: (String) -> Unit,
    onTogglePinApp: (String) -> Unit,
    onHideApp: (String) -> Unit,
    onLaunchApp: (DockAppInfo) -> Unit,
    onOpenAppsTab: () -> Unit
) {
    val pinnedSet = remember(uiState.preferences.pinnedPackages) {
        uiState.preferences.pinnedPackages.toSet()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp + startClearance,
            end = 16.dp + endClearance,
            top = 8.dp,
            bottom = bottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Apple Glass Overlay, Placement & Sidebar Quick-Snap Card
        item(key = "hero_overlay_card") {
            OverlayControlCard(
                isOverlayActive = uiState.isOverlayActive,
                dockPosition = uiState.preferences.dockPosition,
                sidebarVerticalFraction = uiState.preferences.sidebarVerticalFraction,
                canDrawOverlays = uiState.permissions.canDrawOverlays,
                hasUsageAccess = uiState.permissions.hasUsageAccess,
                hasNotificationPermission = uiState.permissions.hasNotificationPermission,
                onToggleOverlay = onToggleOverlay,
                onSelectDockPosition = onSelectDockPosition,
                onSelectSidebarFraction = onSelectSidebarFraction,
                onRequestOverlayPermission = onRequestOverlayPermission,
                onRequestUsagePermission = onRequestUsagePermission,
                onRequestNotificationPermission = onRequestNotificationPermission
            )
        }

        // 2. Selected Dock Apps Header
        item(key = "pinned_header") {
            SectionHeaderRow(
                title = stringResource(R.string.section_pinned_title),
                badgeText = "${uiState.pinnedApps.size} / ${DockPreferencesRepository.MAX_PINNED_APPS}",
                actionIcon = Icons.Rounded.Add,
                actionContentDescription = stringResource(R.string.cd_pin_app),
                onActionClick = onOpenAppsTab
            )
        }

        if (uiState.isLoadingApps) {
            item(key = "pinned_loading") {
                AppleFrostedCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = AppleBlue,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        } else if (uiState.pinnedApps.isEmpty()) {
            item(key = "pinned_empty") {
                EmptyGlassHint(
                    icon = Icons.Rounded.Apps,
                    message = stringResource(R.string.section_pinned_empty),
                    actionLabel = stringResource(R.string.tab_apps),
                    onAction = onOpenAppsTab
                )
            }
        } else {
            itemsIndexed(
                items = uiState.pinnedApps,
                key = { _, app -> "pinned_row_${app.appKey}" }
            ) { index, app ->
                PinnedAppOrderRow(
                    app = app,
                    canMoveLeft = index > 0,
                    canMoveRight = index < uiState.pinnedApps.lastIndex,
                    onMoveLeft = { onMovePinnedApp(app.appKey, -1) },
                    onMoveRight = { onMovePinnedApp(app.appKey, 1) },
                    onRemove = { onRemovePinnedApp(app.appKey) },
                    onLaunch = { onLaunchApp(app) }
                )
            }
        }

        // 3. Running & Recent Apps Header
        item(key = "running_header") {
            Spacer(modifier = Modifier.height(2.dp))
            SectionHeaderRow(
                title = stringResource(R.string.section_running_title),
                badgeText = "${uiState.runningApps.size}",
                actionIcon = Icons.Rounded.Refresh,
                actionContentDescription = stringResource(R.string.cd_refresh_running),
                onActionClick = onRefreshRunning
            )
        }

        if (uiState.runningApps.isEmpty()) {
            item(key = "running_empty") {
                EmptyGlassHint(
                    icon = Icons.Rounded.History,
                    message = if (uiState.permissions.hasUsageAccess) {
                        stringResource(R.string.section_running_empty)
                    } else {
                        stringResource(R.string.section_running_empty_no_perm)
                    },
                    actionLabel = if (!uiState.permissions.hasUsageAccess) {
                        stringResource(R.string.action_grant_usage)
                    } else null,
                    onAction = if (!uiState.permissions.hasUsageAccess) {
                        onRequestUsagePermission
                    } else null
                )
            }
        } else {
            items(
                items = uiState.runningApps.take(8),
                key = { app -> "running_row_${app.appKey}" }
            ) { app ->
                RunningAppRow(
                    app = app,
                    isPinned = app.appKey in pinnedSet,
                    onSwitch = { onLaunchApp(app) },
                    onTogglePin = { onTogglePinApp(app.appKey) },
                    onHide = { onHideApp(app.appKey) }
                )
            }
        }
    }
}

@Composable
private fun OverlayControlCard(
    isOverlayActive: Boolean,
    dockPosition: DockPosition,
    sidebarVerticalFraction: Float,
    canDrawOverlays: Boolean,
    hasUsageAccess: Boolean,
    hasNotificationPermission: Boolean,
    onToggleOverlay: () -> Unit,
    onSelectDockPosition: (DockPosition) -> Unit,
    onSelectSidebarFraction: (Float) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestUsagePermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "status_dot_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    val cardShape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, cardShape, ambientColor = GlassShadowAmbient, spotColor = GlassShadowAmbient)
            .clip(cardShape)
            .background(
                Brush.verticalGradient(listOf(FrostedGlassElevated, FrostedGlassCard))
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White,
                        if (isOverlayActive) EmeraldReady.copy(alpha = 0.35f) else GlassHairlineStroke
                    )
                ),
                shape = cardShape
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (isOverlayActive) EmeraldReady.copy(alpha = 0.14f)
                        else AppleBlueSoft
                    )
                    .border(
                        1.dp,
                        if (isOverlayActive) EmeraldReady.copy(alpha = 0.35f) else AppleBlue.copy(alpha = 0.18f),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = if (isOverlayActive) EmeraldReady else AppleBlue,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (isOverlayActive) EmeraldReady.copy(alpha = pulseAlpha)
                                else AppleBlue.copy(alpha = 0.78f)
                            )
                    )
                    Text(
                        text = stringResource(
                            if (isOverlayActive) R.string.dock_status_active else R.string.dock_status_inactive
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        if (isOverlayActive) R.string.dock_status_active_desc else R.string.dock_status_inactive_desc
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }

        // Quick Edge Selector: Bottom · Right · Left
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x0B0F172A))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CompactPositionOption(
                label = "Bottom",
                icon = Icons.Rounded.Dock,
                selected = dockPosition == DockPosition.BOTTOM_HORIZONTAL,
                onClick = { onSelectDockPosition(DockPosition.BOTTOM_HORIZONTAL) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_position_bottom")
            )
            CompactPositionOption(
                label = "Right",
                icon = Icons.AutoMirrored.Rounded.ViewSidebar,
                selected = dockPosition == DockPosition.RIGHT_VERTICAL,
                onClick = { onSelectDockPosition(DockPosition.RIGHT_VERTICAL) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_position_right")
            )
            CompactPositionOption(
                label = "Left",
                icon = Icons.AutoMirrored.Rounded.ViewSidebar,
                selected = dockPosition == DockPosition.LEFT_VERTICAL,
                onClick = { onSelectDockPosition(DockPosition.LEFT_VERTICAL) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_position_left")
            )
        }

        // Instant Top / Middle / Bottom sidebar vertical anchor switcher
        AnimatedVisibility(visible = dockPosition.isVerticalSidebar) {
            SidebarAnchorStrip(
                currentFraction = sidebarVerticalFraction,
                onSelectFraction = onSelectSidebarFraction
            )
        }

        // Primary Permanent Dock Toggle CTA
        val buttonColor by animateColorAsState(
            targetValue = if (isOverlayActive) CoralAlert.copy(alpha = 0.13f) else AppleBlue,
            label = "cta_button_color"
        )
        val buttonTextColor = if (isOverlayActive) CoralAlert else Color.White

        Button(
            onClick = onToggleOverlay,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("toggle_permanent_dock_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = buttonColor,
                contentColor = buttonTextColor
            )
        ) {
            Icon(
                imageVector = when {
                    isOverlayActive -> Icons.Rounded.Stop
                    canDrawOverlays -> Icons.Rounded.PlayArrow
                    else -> Icons.Rounded.Layers
                },
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(
                    when {
                        isOverlayActive -> R.string.action_disable_dock
                        canDrawOverlays -> R.string.action_enable_dock
                        else -> R.string.action_grant_overlay
                    }
                ),
                style = MaterialTheme.typography.labelLarge
            )
        }

        // Compact Permission Readiness Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PermissionReadinessChip(
                label = stringResource(R.string.perm_overlay_label),
                granted = canDrawOverlays,
                icon = Icons.Rounded.Layers,
                onClick = onRequestOverlayPermission,
                modifier = Modifier
                    .weight(1f)
                    .testTag("perm_chip_overlay")
            )
            PermissionReadinessChip(
                label = stringResource(R.string.perm_usage_label),
                granted = hasUsageAccess,
                icon = Icons.Rounded.History,
                onClick = onRequestUsagePermission,
                modifier = Modifier
                    .weight(1f)
                    .testTag("perm_chip_usage")
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionReadinessChip(
                    label = stringResource(R.string.perm_notif_label),
                    granted = hasNotificationPermission,
                    icon = Icons.Rounded.NotificationsActive,
                    onClick = onRequestNotificationPermission,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("perm_chip_notifications")
                )
            }
        }
    }
}

@Composable
private fun SidebarAnchorStrip(
    currentFraction: Float,
    onSelectFraction: (Float) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AppleBlueSoft.copy(alpha = 0.65f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CompactPositionOption(
            label = stringResource(R.string.sidebar_anchor_top),
            icon = Icons.Rounded.VerticalAlignTop,
            selected = currentFraction <= 0.15f,
            onClick = { onSelectFraction(0f) },
            modifier = Modifier
                .weight(1f)
                .testTag("sidebar_snap_top")
        )
        CompactPositionOption(
            label = stringResource(R.string.sidebar_anchor_middle),
            icon = Icons.Rounded.VerticalAlignCenter,
            selected = abs(currentFraction - 0.5f) <= 0.15f,
            onClick = { onSelectFraction(0.5f) },
            modifier = Modifier
                .weight(1f)
                .testTag("sidebar_snap_middle")
        )
        CompactPositionOption(
            label = stringResource(R.string.sidebar_anchor_bottom),
            icon = Icons.Rounded.VerticalAlignBottom,
            selected = currentFraction >= 0.85f,
            onClick = { onSelectFraction(1f) },
            modifier = Modifier
                .weight(1f)
                .testTag("sidebar_snap_bottom")
        )
    }
}

@Composable
private fun CompactPositionOption(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) Color.White else Color.Transparent,
        label = "pos_option_bg"
    )
    Row(
        modifier = modifier
            .height(36.dp)
            .then(
                if (selected) Modifier.shadow(4.dp, RoundedCornerShape(12.dp), ambientColor = GlassShadowAmbient)
                else Modifier
            )
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) AppleBlue else InkSecondary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) InkPrimary else InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PermissionReadinessChip(
    label: String,
    granted: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (granted) EmeraldReady else AmberPending
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(FrostedGlassChip)
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(if (granted) R.string.perm_granted else R.string.perm_needed),
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PinnedAppOrderRow(
    app: DockAppInfo,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRemove: () -> Unit,
    onLaunch: () -> Unit
) {
    AppleFrostedCard(
        modifier = Modifier
            .clickable(onClick = onLaunch)
            .testTag("pinned_order_card_${app.appKey}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppIconBadge(app = app, sizeDp = 42)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.isWorkProfile) {
                        WorkProfilePill(isPaused = app.isProfilePaused)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (app.isProfilePaused) {
                        Text(
                            text = stringResource(R.string.work_profile_paused),
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary
                        )
                    } else if (app.isRunning) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(AppleBlue)
                        )
                        Text(
                            text = formatRecency(app.lastUsedTimeMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppleBlue
                        )
                    } else {
                        Text(
                            text = "Pinned",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary
                        )
                    }
                }
            }

            IconButton(
                onClick = onMoveLeft,
                enabled = canMoveLeft,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_move_left),
                    tint = if (canMoveLeft) InkPrimary else InkTertiary.copy(alpha = 0.35f)
                )
            }
            IconButton(
                onClick = onMoveRight,
                enabled = canMoveRight,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_move_right),
                    tint = if (canMoveRight) InkPrimary else InkTertiary.copy(alpha = 0.35f)
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_unpin_app),
                    tint = InkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun RunningAppRow(
    app: DockAppInfo,
    isPinned: Boolean,
    onSwitch: () -> Unit,
    onTogglePin: () -> Unit,
    onHide: () -> Unit
) {
    AppleFrostedCard(
        modifier = Modifier
            .clickable(onClick = onSwitch)
            .testTag("running_app_card_${app.appKey}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppIconBadge(app = app, sizeDp = 42)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.isWorkProfile) {
                        WorkProfilePill(isPaused = app.isProfilePaused)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(AppleBlue)
                    )
                    Text(
                        text = formatRecency(app.lastUsedTimeMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppleBlue
                    )
                }
            }

            IconButton(
                onClick = onHide,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = stringResource(R.string.cd_hide_app),
                    tint = InkTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onTogglePin,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = stringResource(if (isPinned) R.string.cd_unpin_app else R.string.cd_pin_app),
                    tint = if (isPinned) AppleBlue else InkTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onSwitch,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.cd_launch_app, app.label),
                    tint = InkPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun AppsPickerTab(
    uiState: DockUiState,
    bottomClearance: Dp,
    startClearance: Dp,
    endClearance: Dp,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (AppsFilter) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleHide: (String) -> Unit,
    onUnhideAll: () -> Unit,
    onLaunchApp: (DockAppInfo) -> Unit
) {
    val pinnedSet = remember(uiState.preferences.pinnedPackages) {
        uiState.preferences.pinnedPackages.toSet()
    }
    val hiddenSet = uiState.preferences.hiddenPackages

    val filteredApps = remember(
        uiState.visibleApps,
        uiState.workApps,
        uiState.hiddenApps,
        uiState.searchQuery,
        uiState.appsFilter,
        pinnedSet
    ) {
        val q = uiState.searchQuery.trim()
        val sourceList = when (uiState.appsFilter) {
            AppsFilter.ALL -> uiState.visibleApps
            AppsFilter.PINNED -> uiState.visibleApps.filter { it.appKey in pinnedSet }
            AppsFilter.RUNNING -> uiState.visibleApps.filter { it.isRunning }
            AppsFilter.WORK -> uiState.workApps
            AppsFilter.HIDDEN -> uiState.hiddenApps
        }
        if (q.isEmpty()) sourceList
        else sourceList.filter { app ->
            app.label.contains(q, ignoreCase = true) ||
                app.packageName.contains(q, ignoreCase = true) ||
                (app.isWorkProfile && "work".contains(q, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp + startClearance, end = 16.dp + endClearance)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Frosted Apple Search Bar
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("apps_search_input"),
            placeholder = {
                Text(
                    text = stringResource(R.string.search_apps_hint),
                    color = InkTertiary
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = InkSecondary
                )
            },
            trailingIcon = {
                AnimatedVisibility(visible = uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = InkSecondary
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = FrostedGlassElevated,
                unfocusedContainerColor = FrostedGlassCard,
                focusedBorderColor = AppleBlue.copy(alpha = 0.7f),
                unfocusedBorderColor = Color.White,
                focusedTextColor = InkPrimary,
                unfocusedTextColor = InkPrimary,
                cursorColor = AppleBlue
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Scrollable Filter Chips: All · Pinned · Running · Hidden
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterPill(
                label = "${stringResource(R.string.filter_all)} (${uiState.visibleApps.size})",
                selected = uiState.appsFilter == AppsFilter.ALL,
                onClick = { onSelectFilter(AppsFilter.ALL) },
                modifier = Modifier.testTag("filter_chip_all")
            )
            FilterPill(
                label = "${stringResource(R.string.filter_pinned)} (${uiState.pinnedApps.size})",
                selected = uiState.appsFilter == AppsFilter.PINNED,
                onClick = { onSelectFilter(AppsFilter.PINNED) },
                modifier = Modifier.testTag("filter_chip_pinned")
            )
            FilterPill(
                label = "${stringResource(R.string.filter_running)} (${uiState.runningApps.size})",
                selected = uiState.appsFilter == AppsFilter.RUNNING,
                onClick = { onSelectFilter(AppsFilter.RUNNING) },
                modifier = Modifier.testTag("filter_chip_running")
            )
            FilterPill(
                label = "${stringResource(R.string.filter_work)} (${uiState.workApps.size})",
                selected = uiState.appsFilter == AppsFilter.WORK,
                onClick = { onSelectFilter(AppsFilter.WORK) },
                modifier = Modifier.testTag("filter_chip_work")
            )
            FilterPill(
                label = "${stringResource(R.string.filter_hidden)} (${uiState.hiddenApps.size})",
                selected = uiState.appsFilter == AppsFilter.HIDDEN,
                onClick = { onSelectFilter(AppsFilter.HIDDEN) },
                modifier = Modifier.testTag("filter_chip_hidden")
            )
        }

        // Restore All banner when viewing Hidden apps
        AnimatedVisibility(visible = uiState.appsFilter == AppsFilter.HIDDEN && uiState.hiddenApps.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.hiddenApps.size} hidden from dock & recents",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                OutlinedButton(
                    onClick = onUnhideAll,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppleBlue),
                    modifier = Modifier.testTag("unhide_all_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_unhide_all),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (uiState.isLoadingApps) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = AppleBlue)
            }
        } else if (filteredApps.isEmpty()) {
            val isSearching = uiState.searchQuery.isNotBlank()
            EmptyGlassHint(
                icon = when {
                    isSearching -> Icons.Rounded.Search
                    uiState.appsFilter == AppsFilter.HIDDEN -> Icons.Rounded.VisibilityOff
                    uiState.appsFilter == AppsFilter.WORK -> Icons.Rounded.WorkOutline
                    else -> Icons.Rounded.Search
                },
                message = stringResource(
                    when {
                        isSearching -> R.string.apps_empty_search
                        uiState.appsFilter == AppsFilter.HIDDEN -> R.string.apps_empty_hidden
                        uiState.appsFilter == AppsFilter.WORK -> R.string.apps_empty_work
                        else -> R.string.apps_empty_search
                    }
                )
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomClearance),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = filteredApps,
                    key = { app -> "picker_${app.appKey}" }
                ) { app ->
                    val isHidden = app.appKey in hiddenSet
                    val isPinned = app.appKey in pinnedSet
                    val canPinMore = isPinned || uiState.pinnedApps.size < DockPreferencesRepository.MAX_PINNED_APPS

                    AppleFrostedCard(
                        modifier = Modifier
                            .clickable(enabled = !isHidden && canPinMore) { onTogglePin(app.appKey) }
                            .testTag("app_picker_row_${app.appKey}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppIconBadge(app = app, sizeDp = 42)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (app.isWorkProfile) {
                                        WorkProfilePill(isPaused = app.isProfilePaused)
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isHidden) {
                                        Text(
                                            text = "Hidden from dock",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CoralAlert
                                        )
                                    } else if (app.isProfilePaused) {
                                        Text(
                                            text = stringResource(R.string.work_profile_paused),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkTertiary
                                        )
                                    } else if (app.isRunning) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(AppleBlue)
                                        )
                                        Text(
                                            text = "Running",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AppleBlue
                                        )
                                    } else {
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkTertiary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (isHidden) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(AppleBlueSoft)
                                        .clickable { onToggleHide(app.appKey) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("unhide_app_${app.appKey}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = stringResource(R.string.cd_unhide_app),
                                        tint = AppleBlue,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.action_unhide),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppleBlue
                                    )
                                }
                            } else {
                                // Hide button
                                IconButton(
                                    onClick = { onToggleHide(app.appKey) },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("hide_app_${app.appKey}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = stringResource(R.string.cd_hide_app),
                                        tint = InkTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Launch button
                                IconButton(
                                    onClick = { onLaunchApp(app) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = stringResource(R.string.cd_launch_app, app.label),
                                        tint = InkSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                // Pin toggle pill
                                val pillBg by animateColorAsState(
                                    targetValue = if (isPinned) AppleBlue else Color(0x0D0F172A),
                                    label = "pin_pill_bg"
                                )
                                val pillFg = if (isPinned) Color.White else InkPrimary
                                Row(
                                    modifier = Modifier
                                        .alpha(if (canPinMore) 1f else 0.42f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(pillBg)
                                        .clickable(enabled = canPinMore) { onTogglePin(app.appKey) }
                                        .padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPinned) Icons.Rounded.Check else Icons.Rounded.Add,
                                        contentDescription = stringResource(
                                            if (isPinned) R.string.cd_unpin_app else R.string.cd_pin_app
                                        ),
                                        tint = pillFg,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (isPinned) "Pinned" else "Pin",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = pillFg
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MotionStyleTab(
    uiState: DockUiState,
    bottomClearance: Dp,
    startClearance: Dp,
    endClearance: Dp,
    onSelectDockPosition: (DockPosition) -> Unit,
    onSelectSidebarFraction: (Float) -> Unit,
    onToggleAllowSidebarDrag: (Boolean) -> Unit,
    onSelectLandscapeMode: (LandscapeDockMode) -> Unit,
    onSelectPreset: (DockAnimationPreset) -> Unit,
    onIconSizeChange: (Float) -> Unit,
    onGlassOpacityChange: (Float) -> Unit,
    onCornerRadiusChange: (Float) -> Unit,
    onBottomOffsetChange: (Float) -> Unit,
    onMaxRunningChange: (Int) -> Unit,
    onToggleShowRunning: (Boolean) -> Unit,
    onToggleShowDots: (Boolean) -> Unit,
    onToggleShowTooltip: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleAutoHideKeyboard: (Boolean) -> Unit,
    onToggleStartOnBoot: (Boolean) -> Unit
) {
    val prefs = uiState.preferences

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp + startClearance,
            end = 16.dp + endClearance,
            top = 8.dp,
            bottom = bottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Dock Placement Section (Bottom · Right Sidebar · Left Sidebar)
        item(key = "position_section") {
            Text(
                text = stringResource(R.string.position_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SelectableGlassOptionCard(
                    title = stringResource(R.string.position_bottom_title),
                    description = stringResource(R.string.position_bottom_desc),
                    icon = Icons.Rounded.Dock,
                    selected = prefs.dockPosition == DockPosition.BOTTOM_HORIZONTAL,
                    onClick = { onSelectDockPosition(DockPosition.BOTTOM_HORIZONTAL) },
                    modifier = Modifier.testTag("position_bottom_card")
                )
                SelectableGlassOptionCard(
                    title = stringResource(R.string.position_right_title),
                    description = stringResource(R.string.position_right_desc),
                    icon = Icons.AutoMirrored.Rounded.ViewSidebar,
                    selected = prefs.dockPosition == DockPosition.RIGHT_VERTICAL,
                    onClick = { onSelectDockPosition(DockPosition.RIGHT_VERTICAL) },
                    modifier = Modifier.testTag("position_right_card")
                )
                SelectableGlassOptionCard(
                    title = stringResource(R.string.position_left_title),
                    description = stringResource(R.string.position_left_desc),
                    icon = Icons.AutoMirrored.Rounded.ViewSidebar,
                    selected = prefs.dockPosition == DockPosition.LEFT_VERTICAL,
                    onClick = { onSelectDockPosition(DockPosition.LEFT_VERTICAL) },
                    modifier = Modifier.testTag("position_left_card")
                )
            }
        }

        // 2. Sidebar Vertical Position & Shift Controls (when Right or Left Sidebar is active)
        item(key = "sidebar_shift_section") {
            AnimatedVisibility(visible = prefs.dockPosition.isVerticalSidebar) {
                Column {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.sidebar_position_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    AppleFrostedCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SidebarAnchorStrip(
                                currentFraction = prefs.sidebarVerticalFraction,
                                onSelectFraction = onSelectSidebarFraction
                            )

                            val shiftLabel = when {
                                prefs.sidebarVerticalFraction <= 0.04f -> "Top"
                                abs(prefs.sidebarVerticalFraction - 0.5f) <= 0.04f -> "Middle"
                                prefs.sidebarVerticalFraction >= 0.96f -> "Bottom"
                                else -> "${(prefs.sidebarVerticalFraction * 100).roundToInt()}% down"
                            }

                            LabeledSlider(
                                label = stringResource(R.string.sidebar_shift_label),
                                valueText = shiftLabel,
                                value = prefs.sidebarVerticalFraction,
                                valueRange = 0f..1f,
                                onValueChange = onSelectSidebarFraction
                            )

                            BehaviorToggleRow(
                                label = stringResource(R.string.toggle_sidebar_drag),
                                checked = prefs.allowSidebarDrag,
                                onCheckedChange = onToggleAllowSidebarDrag
                            )

                            if (prefs.allowSidebarDrag) {
                                Text(
                                    text = stringResource(R.string.sidebar_drag_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Landscape Fullscreen Section
        item(key = "landscape_section") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.landscape_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SelectableGlassOptionCard(
                    title = stringResource(R.string.landscape_hide_title),
                    description = stringResource(R.string.landscape_hide_desc),
                    icon = Icons.Rounded.HideSource,
                    selected = prefs.landscapeMode == LandscapeDockMode.AUTO_HIDE,
                    onClick = { onSelectLandscapeMode(LandscapeDockMode.AUTO_HIDE) },
                    modifier = Modifier.testTag("landscape_auto_hide")
                )
                SelectableGlassOptionCard(
                    title = stringResource(R.string.landscape_dim_title),
                    description = stringResource(R.string.landscape_dim_desc),
                    icon = Icons.Rounded.ScreenRotation,
                    selected = prefs.landscapeMode == LandscapeDockMode.AUTO_DIM,
                    onClick = { onSelectLandscapeMode(LandscapeDockMode.AUTO_DIM) },
                    modifier = Modifier.testTag("landscape_auto_dim")
                )
                SelectableGlassOptionCard(
                    title = stringResource(R.string.landscape_tuck_title),
                    description = stringResource(R.string.landscape_tuck_desc),
                    icon = Icons.Rounded.VisibilityOff,
                    selected = prefs.landscapeMode == LandscapeDockMode.AUTO_TUCK,
                    onClick = { onSelectLandscapeMode(LandscapeDockMode.AUTO_TUCK) },
                    modifier = Modifier.testTag("landscape_auto_tuck")
                )
                SelectableGlassOptionCard(
                    title = stringResource(R.string.landscape_visible_title),
                    description = stringResource(R.string.landscape_visible_desc),
                    icon = Icons.Rounded.Visibility,
                    selected = prefs.landscapeMode == LandscapeDockMode.ALWAYS_VISIBLE,
                    onClick = { onSelectLandscapeMode(LandscapeDockMode.ALWAYS_VISIBLE) },
                    modifier = Modifier.testTag("landscape_always_visible")
                )
            }
        }

        // 4. Transition Animation Presets
        item(key = "preset_section") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.motion_preset_title),
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SelectableGlassOptionCard(
                    title = stringResource(R.string.motion_wave_title),
                    description = stringResource(R.string.motion_wave_desc),
                    icon = Icons.Rounded.Waves,
                    selected = prefs.animationPreset == DockAnimationPreset.FLUID_WAVE,
                    onClick = { onSelectPreset(DockAnimationPreset.FLUID_WAVE) },
                    modifier = Modifier.testTag("preset_fluid_wave")
                )
                SelectableGlassOptionCard(
                    title = stringResource(R.string.motion_bounce_title),
                    description = stringResource(R.string.motion_bounce_desc),
                    icon = Icons.Rounded.AutoAwesome,
                    selected = prefs.animationPreset == DockAnimationPreset.SPRING_BOUNCE,
                    onClick = { onSelectPreset(DockAnimationPreset.SPRING_BOUNCE) },
                    modifier = Modifier.testTag("preset_spring_bounce")
                )
                SelectableGlassOptionCard(
                    title = stringResource(R.string.motion_glide_title),
                    description = stringResource(R.string.motion_glide_desc),
                    icon = Icons.Rounded.Bolt,
                    selected = prefs.animationPreset == DockAnimationPreset.MINIMAL_GLIDE,
                    onClick = { onSelectPreset(DockAnimationPreset.MINIMAL_GLIDE) },
                    modifier = Modifier.testTag("preset_minimal_glide")
                )
            }
        }

        // 5. Apple Glass & Layout Sliders
        item(key = "appearance_card") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.style_appearance_title),
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            AppleFrostedCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabeledSlider(
                        label = stringResource(R.string.style_icon_size),
                        valueText = "${prefs.iconSizeDp.roundToInt()} dp",
                        value = prefs.iconSizeDp,
                        valueRange = 18f..54f,
                        onValueChange = onIconSizeChange
                    )
                    LabeledSlider(
                        label = stringResource(R.string.style_glass_opacity),
                        valueText = "${(prefs.glassOpacity * 100).roundToInt()}%",
                        value = prefs.glassOpacity,
                        valueRange = 0.35f..0.96f,
                        onValueChange = onGlassOpacityChange
                    )
                    LabeledSlider(
                        label = stringResource(R.string.style_corner_radius),
                        valueText = "${prefs.cornerRadiusDp.roundToInt()} dp",
                        value = prefs.cornerRadiusDp,
                        valueRange = 0f..34f,
                        onValueChange = onCornerRadiusChange
                    )
                    LabeledSlider(
                        label = stringResource(R.string.style_bottom_offset),
                        valueText = if (prefs.bottomOffsetDp <= 1f) "Flush (0 dp)" else "${prefs.bottomOffsetDp.roundToInt()} dp",
                        value = prefs.bottomOffsetDp,
                        valueRange = 0f..64f,
                        onValueChange = onBottomOffsetChange
                    )
                    LabeledSlider(
                        label = stringResource(R.string.style_max_running),
                        valueText = "${prefs.maxRunningApps}",
                        value = prefs.maxRunningApps.toFloat(),
                        valueRange = 0f..5f,
                        steps = 4,
                        onValueChange = { onMaxRunningChange(it.roundToInt()) }
                    )
                }
            }
        }

        // 6. Multitasking Toggles
        item(key = "behavior_card") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.style_behavior_title),
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            AppleFrostedCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BehaviorToggleRow(
                        label = stringResource(R.string.toggle_show_running),
                        checked = prefs.showRunningTray,
                        onCheckedChange = onToggleShowRunning
                    )
                    BehaviorToggleRow(
                        label = stringResource(R.string.toggle_show_dots),
                        checked = prefs.showRunningDots,
                        onCheckedChange = onToggleShowDots
                    )
                    BehaviorToggleRow(
                        label = stringResource(R.string.toggle_show_tooltip),
                        checked = prefs.showTouchTooltip,
                        onCheckedChange = onToggleShowTooltip
                    )
                    BehaviorToggleRow(
                        label = stringResource(R.string.toggle_haptics),
                        checked = prefs.hapticFeedback,
                        onCheckedChange = onToggleHaptics
                    )
                    BehaviorToggleRow(
                        label = stringResource(R.string.toggle_auto_hide_keyboard),
                        checked = prefs.autoHideOnKeyboard,
                        onCheckedChange = onToggleAutoHideKeyboard
                    )
                    BehaviorToggleRow(
                        label = stringResource(R.string.toggle_start_on_boot),
                        checked = prefs.startOnBoot,
                        onCheckedChange = onToggleStartOnBoot
                    )
                    if (prefs.startOnBoot) {
                        Text(
                            text = stringResource(R.string.boot_autostart_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableGlassOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) AppleBlue else Color.White,
        label = "option_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) FrostedGlassElevated else FrostedGlassCard,
        label = "option_bg"
    )
    val cardShape = RoundedCornerShape(20.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (selected) 8.dp else 4.dp,
                shape = cardShape,
                ambientColor = GlassShadowAmbient,
                spotColor = GlassShadowAmbient
            )
            .clip(cardShape)
            .background(bgColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, cardShape)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) AppleBlueSoft else Color(0x0B0F172A)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) AppleBlue else InkSecondary,
                modifier = Modifier.size(21.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = AppleBlue,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    steps: Int = 0
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = AppleBlue
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = AppleBlue,
                activeTrackColor = AppleBlue,
                inactiveTrackColor = Color(0x1F0F172A)
            )
        )
    }
}

@Composable
private fun BehaviorToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = InkPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AppleBlue,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0x2E0F172A),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    badgeText: String,
    actionIcon: ImageVector,
    actionContentDescription: String,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(FrostedGlassElevated)
                    .border(1.dp, Color.White, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppleBlue
                )
            }
        }
        IconButton(
            onClick = onActionClick,
            modifier = Modifier.size(38.dp)
        ) {
            Icon(
                imageVector = actionIcon,
                contentDescription = actionContentDescription,
                tint = AppleBlue,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) AppleBlue else FrostedGlassCard,
        label = "filter_pill_bg"
    )
    Box(
        modifier = modifier
            .shadow(if (selected) 6.dp else 2.dp, CircleShape, ambientColor = GlassShadowAmbient)
            .clip(CircleShape)
            .background(bg)
            .border(
                1.dp,
                if (selected) AppleBlue else Color.White,
                CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else InkSecondary
        )
    }
}

@Composable
private fun AppleFrostedCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val cardShape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, cardShape, ambientColor = GlassShadowAmbient, spotColor = GlassShadowAmbient)
            .clip(cardShape)
            .background(FrostedGlassCard)
            .border(1.dp, GlassSpecularRim, cardShape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        content()
    }
}

@Composable
private fun EmptyGlassHint(
    icon: ImageVector,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    AppleFrostedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AppleBlue,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
            if (actionLabel != null && onAction != null) {
                OutlinedButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppleBlue)
                ) {
                    Text(text = actionLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun WorkProfilePill(isPaused: Boolean) {
    val tint = if (isPaused) InkTertiary else AppleBlue
    val bg = if (isPaused) Color(0x120F172A) else AppleBlueSoft
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Work,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(10.dp)
        )
        Text(
            text = stringResource(R.string.badge_work),
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun AppIconBadge(app: DockAppInfo, sizeDp: Int) {
    val shape = RoundedCornerShape((sizeDp * 0.27f).dp)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .alpha(if (app.isProfilePaused) 0.45f else 1f)
            .shadow(3.dp, shape, ambientColor = GlassShadowAmbient, spotColor = GlassShadowAmbient)
            .clip(shape)
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        if (app.icon != null) {
            Image(
                bitmap = app.icon,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = app.label.take(1).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary
            )
        }
    }
}

private fun formatRecency(lastUsedMs: Long): String {
    if (lastUsedMs <= 0L) return "Running"
    val diffSec = ((System.currentTimeMillis() - lastUsedMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 45 -> "Active now"
        diffSec < 3600 -> "${diffSec / 60}m ago"
        else -> "${diffSec / 3600}h ago"
    }
}
