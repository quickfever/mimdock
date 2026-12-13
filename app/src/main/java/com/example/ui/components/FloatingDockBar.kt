package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DockAnimationPreset
import com.example.model.DockAppInfo
import com.example.model.DockPosition
import com.example.model.DockPreferences
import com.example.model.LandscapeDockMode
import com.example.ui.theme.AmberPending
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleBlueSoft
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.GlassHairlineStroke
import com.example.ui.theme.GlassShadowAmbient
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Apple Frosted White Glass permanent dock supporting:
 * - Flush bottom horizontal bar (BOTTOM_HORIZONTAL)
 * - Right-edge or Left-edge vertical sidebar (RIGHT_VERTICAL / LEFT_VERTICAL) movable between
 *   Top, Middle, and Bottom via quick presets, slider, or dedicated live drag grip handle
 * - Long-press quick actions (Pin/Unpin, Hide App, App Info)
 * - Landscape Auto-Dim / Auto-Tuck
 */
@Composable
fun FloatingDockBar(
    pinnedApps: List<DockAppInfo>,
    runningOnlyApps: List<DockAppInfo>,
    preferences: DockPreferences,
    onLaunchApp: (DockAppInfo) -> Unit,
    onTogglePin: (String) -> Unit,
    onHideApp: (String) -> Unit,
    onOpenAppInfo: (DockAppInfo) -> Unit,
    isLandscape: Boolean = false,
    onSidebarDragDelta: ((Float) -> Unit)? = null,
    onSidebarDragEnd: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val isVerticalSidebar = preferences.dockPosition.isVerticalSidebar
    val isRightSidebar = preferences.dockPosition == DockPosition.RIGHT_VERTICAL
    val pinnedSet = remember(preferences.pinnedPackages) { preferences.pinnedPackages.toSet() }

    val displayedRunningApps = if (preferences.showRunningTray) {
        runningOnlyApps.take(preferences.maxRunningApps)
    } else {
        emptyList()
    }

    val allVisibleApps = remember(pinnedApps, displayedRunningApps) {
        pinnedApps + displayedRunningApps
    }

    var focusedIndex by remember { mutableIntStateOf(-1) }
    var launchingAppKey by remember { mutableStateOf<String?>(null) }
    var menuApp by remember { mutableStateOf<DockAppInfo?>(null) }
    val itemCenterAxisMap = remember { mutableStateMapOf<Int, Float>() }

    // Landscape Auto-Dim wake state & Auto-Tuck state
    var landscapeWakeTick by remember { mutableIntStateOf(0) }
    var isAwakeInLandscape by remember { mutableStateOf(false) }
    var isManuallyExpandedInLandscape by remember { mutableStateOf(false) }

    LaunchedEffect(isLandscape, preferences.landscapeMode) {
        if (!isLandscape) {
            isAwakeInLandscape = false
            isManuallyExpandedInLandscape = false
        } else if (preferences.landscapeMode == LandscapeDockMode.AUTO_HIDE) {
            menuApp = null
            focusedIndex = -1
        }
    }

    LaunchedEffect(landscapeWakeTick) {
        if (landscapeWakeTick > 0 && isLandscape && preferences.landscapeMode == LandscapeDockMode.AUTO_DIM) {
            isAwakeInLandscape = true
            delay(4000L)
            isAwakeInLandscape = false
        }
    }

    LaunchedEffect(preferences.dockPosition) {
        itemCenterAxisMap.clear()
        focusedIndex = -1
        menuApp = null
    }

    LaunchedEffect(allVisibleApps) {
        itemCenterAxisMap.keys.removeAll { it >= allVisibleApps.size }
        if (focusedIndex >= allVisibleApps.size) {
            focusedIndex = -1
        }
        val activeMenuKey = menuApp?.appKey
        if (activeMenuKey != null && allVisibleApps.none { it.appKey == activeMenuKey }) {
            menuApp = null
        }
    }

    val shouldTuck = isLandscape &&
        preferences.landscapeMode == LandscapeDockMode.AUTO_TUCK &&
        !isManuallyExpandedInLandscape &&
        menuApp == null

    val targetDockAlpha = when {
        !isLandscape -> 1f
        preferences.landscapeMode == LandscapeDockMode.AUTO_DIM && !isAwakeInLandscape && menuApp == null -> 0.24f
        else -> 1f
    }

    val animatedDockAlpha by animateFloatAsState(
        targetValue = targetDockAlpha,
        animationSpec = tween(260),
        label = "landscape_dock_alpha"
    )

    val triggerWake: () -> Unit = {
        if (isLandscape && preferences.landscapeMode == LandscapeDockMode.AUTO_DIM) {
            landscapeWakeTick++
        }
    }

    val handleLaunch: (DockAppInfo) -> Unit = { app ->
        triggerWake()
        menuApp = null
        if (preferences.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        scope.launch {
            launchingAppKey = app.appKey
            onLaunchApp(app)
            delay(240)
            launchingAppKey = null
        }
    }

    val handleLongPress: (DockAppInfo) -> Unit = { app ->
        triggerWake()
        if (preferences.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        menuApp = if (menuApp?.appKey == app.appKey) null else app
    }

    AnimatedContent(
        targetState = shouldTuck,
        transitionSpec = {
            (fadeIn(tween(180)) + scaleIn(initialScale = 0.9f, animationSpec = spring(0.75f, 400f)))
                .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.9f))
        },
        modifier = modifier
            .alpha(animatedDockAlpha)
            .testTag("permanent_floating_dock"),
        label = "dock_landscape_tuck_morph"
    ) { tucked ->
        if (tucked) {
            TuckedEdgeHandle(
                dockPosition = preferences.dockPosition,
                glassOpacity = preferences.glassOpacity,
                onExpand = {
                    if (preferences.hapticFeedback) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    isManuallyExpandedInLandscape = true
                }
            )
        } else if (isVerticalSidebar) {
            val menuCard: @Composable () -> Unit = {
                AnimatedVisibility(
                    visible = menuApp != null,
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.92f, animationSpec = spring(0.72f, 460f)),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f)
                ) {
                    menuApp?.let { activeApp ->
                        LongPressQuickActionCard(
                            app = activeApp,
                            isPinned = activeApp.appKey in pinnedSet,
                            onTogglePin = {
                                onTogglePin(activeApp.appKey)
                                menuApp = null
                            },
                            onHideApp = {
                                onHideApp(activeApp.appKey)
                                menuApp = null
                            },
                            onOpenAppInfo = {
                                onOpenAppInfo(activeApp)
                                menuApp = null
                            },
                            onDismiss = { menuApp = null },
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }
            }

            val railContent: @Composable () -> Unit = {
                VerticalGlassSidebar(
                    isRightEdge = isRightSidebar,
                    pinnedApps = pinnedApps,
                    runningOnlyApps = displayedRunningApps,
                    allVisibleApps = allVisibleApps,
                    preferences = preferences,
                    focusedIndex = focusedIndex,
                    launchingAppKey = launchingAppKey,
                    itemCenterAxisMap = itemCenterAxisMap,
                    onFocusIndexChange = { idx ->
                        if (idx >= 0) triggerWake()
                        focusedIndex = idx
                    },
                    onLaunch = handleLaunch,
                    onLongPress = handleLongPress,
                    onDragDelta = onSidebarDragDelta?.let { cb ->
                        { delta ->
                            triggerWake()
                            menuApp = null
                            cb(delta)
                        }
                    },
                    onDragEnd = onSidebarDragEnd,
                    showLandscapeReTuck = isLandscape && preferences.landscapeMode == LandscapeDockMode.AUTO_TUCK,
                    onReTuck = { isManuallyExpandedInLandscape = false }
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isRightSidebar) {
                    menuCard()
                    railContent()
                } else {
                    railContent()
                    menuCard()
                }
            }
        } else {
            // BOTTOM FLUSH HORIZONTAL BAR + Quick Menu ABOVE
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(
                    visible = menuApp != null,
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.92f, animationSpec = spring(0.72f, 460f)),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f)
                ) {
                    menuApp?.let { activeApp ->
                        LongPressQuickActionCard(
                            app = activeApp,
                            isPinned = activeApp.appKey in pinnedSet,
                            onTogglePin = {
                                onTogglePin(activeApp.appKey)
                                menuApp = null
                            },
                            onHideApp = {
                                onHideApp(activeApp.appKey)
                                menuApp = null
                            },
                            onOpenAppInfo = {
                                onOpenAppInfo(activeApp)
                                menuApp = null
                            },
                            onDismiss = { menuApp = null },
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }

                HorizontalBottomGlassDock(
                    pinnedApps = pinnedApps,
                    runningOnlyApps = displayedRunningApps,
                    allVisibleApps = allVisibleApps,
                    preferences = preferences,
                    focusedIndex = focusedIndex,
                    launchingAppKey = launchingAppKey,
                    itemCenterAxisMap = itemCenterAxisMap,
                    onFocusIndexChange = { idx ->
                        if (idx >= 0) triggerWake()
                        focusedIndex = idx
                    },
                    onLaunch = handleLaunch,
                    onLongPress = handleLongPress,
                    showLandscapeReTuck = isLandscape && preferences.landscapeMode == LandscapeDockMode.AUTO_TUCK,
                    onReTuck = { isManuallyExpandedInLandscape = false }
                )
            }
        }
    }
}

@Composable
private fun HorizontalBottomGlassDock(
    pinnedApps: List<DockAppInfo>,
    runningOnlyApps: List<DockAppInfo>,
    allVisibleApps: List<DockAppInfo>,
    preferences: DockPreferences,
    focusedIndex: Int,
    launchingAppKey: String?,
    itemCenterAxisMap: MutableMap<Int, Float>,
    onFocusIndexChange: (Int) -> Unit,
    onLaunch: (DockAppInfo) -> Unit,
    onLongPress: (DockAppInfo) -> Unit,
    showLandscapeReTuck: Boolean,
    onReTuck: () -> Unit
) {
    val isFlushBottom = preferences.bottomOffsetDp <= 2f
    val compactScale = (preferences.iconSizeDp / 36f).coerceIn(0.5f, 1f)
    val scaledCorner = (preferences.cornerRadiusDp * compactScale).dp
    val topCorner = scaledCorner
    val bottomCorner = if (isFlushBottom) 0.dp else scaledCorner
    val dockShape = RoundedCornerShape(
        topStart = topCorner,
        topEnd = topCorner,
        bottomStart = bottomCorner,
        bottomEnd = bottomCorner
    )

    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val maxFocusDistancePx = with(density) { 56.dp.toPx() }
    val currentOnFocusIndexChange by rememberUpdatedState(onFocusIndexChange)
    val iconSize = preferences.iconSizeDp.dp
    val itemSpacing = (6f * compactScale).dp
    var rowRootLeftX by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isFlushBottom) Modifier else Modifier.padding(horizontal = (10f * compactScale).dp)),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = dockShape,
                    ambientColor = GlassShadowAmbient,
                    spotColor = GlassShadowAmbient
                )
                .clip(dockShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (preferences.glassOpacity + 0.08f).coerceAtMost(0.97f)),
                            Color(0xFFF1F5FD).copy(alpha = preferences.glassOpacity)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.95f),
                            if (isFlushBottom) Color.Transparent else GlassHairlineStroke
                        )
                    ),
                    shape = dockShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .onGloballyPositioned { coords ->
                        rowRootLeftX = coords.positionInRoot().x.toInt()
                    }
                    .horizontalScroll(scrollState)
                    .pointerInput(allVisibleApps.size, preferences.animationPreset, maxFocusDistancePx) {
                        awaitEachGesture {
                            var lastFocused = -1
                            try {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startX = down.position.x + rowRootLeftX
                                lastFocused = findNearestIndex(startX, itemCenterAxisMap, maxFocusDistancePx)
                                currentOnFocusIndexChange(lastFocused)

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val activeChange = event.changes.firstOrNull { it.pressed } ?: break
                                    val currentX = activeChange.position.x + rowRootLeftX
                                    val nearest = findNearestIndex(currentX, itemCenterAxisMap, maxFocusDistancePx)
                                    if (nearest != lastFocused) {
                                        lastFocused = nearest
                                        currentOnFocusIndexChange(nearest)
                                    }
                                }
                            } finally {
                                if (lastFocused != -1) {
                                    currentOnFocusIndexChange(-1)
                                }
                            }
                        }
                    }
                    .padding(
                        start = (12f * compactScale).dp,
                        end = (12f * compactScale).dp,
                        top = (8f * compactScale).dp,
                        bottom = (6f * compactScale).dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(itemSpacing)
            ) {
                if (allVisibleApps.isEmpty()) {
                    EmptyDockPlaceholder()
                } else {
                    pinnedApps.forEachIndexed { idx, app ->
                        key("h_pinned_${app.appKey}") {
                            FixedDockIconTile(
                                app = app,
                                index = idx,
                                focusedIndex = focusedIndex,
                                isLaunching = launchingAppKey == app.appKey,
                                iconSize = iconSize,
                                animationPreset = preferences.animationPreset,
                                showRunningDot = preferences.showRunningDots && app.isRunning,
                                showCompactLabel = preferences.showTouchTooltip,
                                isRunningSection = false,
                                isVerticalLayout = false,
                                onCenterMeasured = { center -> itemCenterAxisMap[idx] = center },
                                onClick = { onLaunch(app) },
                                onLongClick = { onLongPress(app) }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = runningOnlyApps.isNotEmpty(),
                        enter = fadeIn(tween(180)) + expandHorizontally(spring(0.78f, 380f)),
                        exit = fadeOut(tween(150)) + shrinkHorizontally(spring(0.82f, 420f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(itemSpacing)
                        ) {
                            if (pinnedApps.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = (4f * compactScale).dp)
                                        .width(1.dp)
                                        .height((iconSize.value * 0.62f).dp)
                                        .clip(CircleShape)
                                        .background(Color(0x240F172A))
                                )
                            }

                            runningOnlyApps.forEachIndexed { runIdx, app ->
                                val globalIndex = pinnedApps.size + runIdx
                                key("h_running_${app.appKey}") {
                                    FixedDockIconTile(
                                        app = app,
                                        index = globalIndex,
                                        focusedIndex = focusedIndex,
                                        isLaunching = launchingAppKey == app.appKey,
                                        iconSize = iconSize,
                                        animationPreset = preferences.animationPreset,
                                        showRunningDot = preferences.showRunningDots,
                                        showCompactLabel = preferences.showTouchTooltip,
                                        isRunningSection = true,
                                        isVerticalLayout = false,
                                        onCenterMeasured = { center ->
                                            itemCenterAxisMap[globalIndex] = center
                                        },
                                        onClick = { onLaunch(app) },
                                        onLongClick = { onLongPress(app) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (showLandscapeReTuck) {
                    LandscapeReTuckPill(onClick = onReTuck)
                }
            }
        }
    }
}

@Composable
private fun VerticalGlassSidebar(
    isRightEdge: Boolean,
    pinnedApps: List<DockAppInfo>,
    runningOnlyApps: List<DockAppInfo>,
    allVisibleApps: List<DockAppInfo>,
    preferences: DockPreferences,
    focusedIndex: Int,
    launchingAppKey: String?,
    itemCenterAxisMap: MutableMap<Int, Float>,
    onFocusIndexChange: (Int) -> Unit,
    onLaunch: (DockAppInfo) -> Unit,
    onLongPress: (DockAppInfo) -> Unit,
    onDragDelta: ((Float) -> Unit)?,
    onDragEnd: (() -> Unit)?,
    showLandscapeReTuck: Boolean,
    onReTuck: () -> Unit
) {
    val isFlushAtBottom = preferences.sidebarVerticalFraction >= 0.98f && preferences.bottomOffsetDp <= 2f
    val compactScale = (preferences.iconSizeDp / 36f).coerceIn(0.5f, 1f)
    val corner = (preferences.cornerRadiusDp * compactScale).dp
    val bottomInnerCorner = if (isFlushAtBottom) 0.dp else corner

    val railShape = if (isRightEdge) {
        RoundedCornerShape(
            topStart = corner,
            topEnd = 0.dp,
            bottomStart = bottomInnerCorner,
            bottomEnd = 0.dp
        )
    } else {
        RoundedCornerShape(
            topStart = 0.dp,
            topEnd = corner,
            bottomStart = 0.dp,
            bottomEnd = bottomInnerCorner
        )
    }

    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val maxFocusDistancePx = with(density) { 56.dp.toPx() }
    val currentOnFocusIndexChange by rememberUpdatedState(onFocusIndexChange)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val iconSize = preferences.iconSizeDp.dp
    val itemSpacing = (6f * compactScale).dp
    var colRootTopY by remember { mutableIntStateOf(0) }

    // Compact 5 to 6 icon viewport height with smooth vertical scrolling for overflow
    val perSlotHeightDp = iconSize.value + (if (preferences.showTouchTooltip) 24f * compactScale else 13f * compactScale)
    val maxIconsViewportHeight = (perSlotHeightDp * 5.65f + (12f * compactScale)).dp

    Box(
        modifier = Modifier
            .shadow(
                elevation = 14.dp,
                shape = railShape,
                ambientColor = GlassShadowAmbient,
                spotColor = GlassShadowAmbient
            )
            .clip(railShape)
            .background(
                Brush.horizontalGradient(
                    colors = if (isRightEdge) {
                        listOf(
                            Color.White.copy(alpha = (preferences.glassOpacity + 0.08f).coerceAtMost(0.97f)),
                            Color(0xFFF1F5FD).copy(alpha = preferences.glassOpacity)
                        )
                    } else {
                        listOf(
                            Color(0xFFF1F5FD).copy(alpha = preferences.glassOpacity),
                            Color.White.copy(alpha = (preferences.glassOpacity + 0.08f).coerceAtMost(0.97f))
                        )
                    }
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = if (isRightEdge) {
                        listOf(Color.White.copy(alpha = 0.95f), GlassHairlineStroke)
                    } else {
                        listOf(GlassHairlineStroke, Color.White.copy(alpha = 0.95f))
                    }
                ),
                shape = railShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(
                start = (if (isRightEdge) 8f else 6f).times(compactScale).dp,
                end = (if (isRightEdge) 6f else 8f).times(compactScale).dp,
                top = (4f * compactScale).dp,
                bottom = (8f * compactScale).dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Dedicated top drag-to-shift grip handle (strictly separate from icons so clicks never shift the dock)
            if (preferences.allowSidebarDrag && onDragDelta != null) {
                val dragCd = stringResource(R.string.cd_drag_sidebar)
                Box(
                    modifier = Modifier
                        .width(iconSize + (4f * compactScale).dp)
                        .height((22f * compactScale).coerceAtLeast(13f).dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    currentOnDragDelta?.invoke(dragAmount)
                                },
                                onDragEnd = { currentOnDragEnd?.invoke() },
                                onDragCancel = { currentOnDragEnd?.invoke() }
                            )
                        }
                        .semantics { contentDescription = dragCd }
                        .testTag("sidebar_drag_handle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = null,
                        tint = InkTertiary.copy(alpha = 0.72f),
                        modifier = Modifier.size((18f * compactScale).coerceAtLeast(11f).dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height((6f * compactScale).dp))
            }

            if (showLandscapeReTuck) {
                LandscapeReTuckPill(onClick = onReTuck)
                Spacer(modifier = Modifier.height(4.dp))
            }

            Column(
                modifier = Modifier
                    .heightIn(max = maxIconsViewportHeight)
                    .onGloballyPositioned { coords ->
                        colRootTopY = coords.positionInRoot().y.toInt()
                    }
                    .verticalScroll(scrollState)
                    .pointerInput(allVisibleApps.size, preferences.animationPreset, maxFocusDistancePx) {
                        awaitEachGesture {
                            var lastFocused = -1
                            try {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startY = down.position.y + colRootTopY
                                lastFocused = findNearestIndex(startY, itemCenterAxisMap, maxFocusDistancePx)
                                currentOnFocusIndexChange(lastFocused)

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val activeChange = event.changes.firstOrNull { it.pressed } ?: break
                                    val currentY = activeChange.position.y + colRootTopY
                                    val nearest = findNearestIndex(currentY, itemCenterAxisMap, maxFocusDistancePx)
                                    if (nearest != lastFocused) {
                                        lastFocused = nearest
                                        currentOnFocusIndexChange(nearest)
                                    }
                                }
                            } finally {
                                if (lastFocused != -1) {
                                    currentOnFocusIndexChange(-1)
                                }
                            }
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(itemSpacing)
            ) {
                if (allVisibleApps.isEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = AppleBlue,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(22.dp)
                    )
                } else {
                    pinnedApps.forEachIndexed { idx, app ->
                        key("v_pinned_${app.appKey}") {
                            FixedDockIconTile(
                                app = app,
                                index = idx,
                                focusedIndex = focusedIndex,
                                isLaunching = launchingAppKey == app.appKey,
                                iconSize = iconSize,
                                animationPreset = preferences.animationPreset,
                                showRunningDot = preferences.showRunningDots && app.isRunning,
                                showCompactLabel = preferences.showTouchTooltip,
                                isRunningSection = false,
                                isVerticalLayout = true,
                                onCenterMeasured = { center -> itemCenterAxisMap[idx] = center },
                                onClick = { onLaunch(app) },
                                onLongClick = { onLongPress(app) }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = runningOnlyApps.isNotEmpty(),
                        enter = fadeIn(tween(180)) + expandVertically(spring(0.78f, 380f)),
                        exit = fadeOut(tween(150)) + shrinkVertically(spring(0.82f, 420f))
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(itemSpacing)
                        ) {
                            if (pinnedApps.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .padding(vertical = (3f * compactScale).dp)
                                        .width((iconSize.value * 0.62f).dp)
                                        .height(1.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x240F172A))
                                )
                            }

                            runningOnlyApps.forEachIndexed { runIdx, app ->
                                val globalIndex = pinnedApps.size + runIdx
                                key("v_running_${app.appKey}") {
                                    FixedDockIconTile(
                                        app = app,
                                        index = globalIndex,
                                        focusedIndex = focusedIndex,
                                        isLaunching = launchingAppKey == app.appKey,
                                        iconSize = iconSize,
                                        animationPreset = preferences.animationPreset,
                                        showRunningDot = preferences.showRunningDots,
                                        showCompactLabel = preferences.showTouchTooltip,
                                        isRunningSection = true,
                                        isVerticalLayout = true,
                                        onCenterMeasured = { center ->
                                            itemCenterAxisMap[globalIndex] = center
                                        },
                                        onClick = { onLaunch(app) },
                                        onLongClick = { onLongPress(app) }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FixedDockIconTile(
    app: DockAppInfo,
    index: Int,
    focusedIndex: Int,
    isLaunching: Boolean,
    iconSize: Dp,
    animationPreset: DockAnimationPreset,
    showRunningDot: Boolean,
    showCompactLabel: Boolean,
    isRunningSection: Boolean,
    isVerticalLayout: Boolean,
    onCenterMeasured: (Float) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val distance = if (focusedIndex >= 0) abs(index - focusedIndex) else Int.MAX_VALUE

    val targetScale = when (animationPreset) {
        DockAnimationPreset.FLUID_WAVE -> when (distance) {
            0 -> 1.14f
            1 -> 1.06f
            else -> 1f
        }
        DockAnimationPreset.SPRING_BOUNCE -> if (distance == 0) 1.10f else 1f
        DockAnimationPreset.MINIMAL_GLIDE -> if (distance == 0) 1.06f else 1f
    }

    val stiffness = when (animationPreset) {
        DockAnimationPreset.FLUID_WAVE -> 460f
        DockAnimationPreset.SPRING_BOUNCE -> 390f
        DockAnimationPreset.MINIMAL_GLIDE -> 680f
    }

    val damping = when (animationPreset) {
        DockAnimationPreset.FLUID_WAVE -> 0.65f
        DockAnimationPreset.SPRING_BOUNCE -> 0.50f
        DockAnimationPreset.MINIMAL_GLIDE -> 0.85f
    }

    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = damping, stiffness = stiffness),
        label = "fixed_dock_icon_scale"
    )

    val launchPulse = remember { Animatable(1f) }
    val glowAlpha = remember { Animatable(0f) }

    LaunchedEffect(isLaunching) {
        if (isLaunching) {
            launch {
                glowAlpha.snapTo(0.85f)
                glowAlpha.animateTo(0f, tween(280))
            }
            launchPulse.animateTo(0.88f, tween(55))
            launchPulse.animateTo(
                targetValue = 1.09f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            launchPulse.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 460f))
        }
    }

    val compactScale = (iconSize.value / 36f).coerceIn(0.5f, 1f)
    val slotWidth = iconSize + (10f * compactScale).dp
    val tileShape = RoundedCornerShape((iconSize.value * 0.27f).dp)
    val workBadgeLabel = stringResource(R.string.badge_work)
    val accessibleName = if (app.isWorkProfile) "${app.label} ($workBadgeLabel)" else app.label
    val launchCd = stringResource(R.string.cd_launch_app, accessibleName)
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .width(slotWidth)
            .onGloballyPositioned { coords ->
                val center = if (isVerticalLayout) {
                    coords.positionInRoot().y + coords.size.height / 2f
                } else {
                    coords.positionInRoot().x + coords.size.width / 2f
                }
                onCenterMeasured(center)
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics { contentDescription = launchCd }
            .testTag("dock_tile_${app.appKey}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .alpha(if (app.isProfilePaused) 0.45f else 1f)
                .graphicsLayer {
                    val combined = animatedScale * launchPulse.value
                    scaleX = combined
                    scaleY = combined
                }
                .drawBehind {
                    val alpha = glowAlpha.value
                    if (alpha > 0.01f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    AppleBlue.copy(alpha = alpha * 0.48f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.maxDimension * 0.85f
                            )
                        )
                    }
                }
                .shadow(
                    elevation = if (distance == 0) 6.dp else 2.dp,
                    shape = tileShape,
                    ambientColor = GlassShadowAmbient,
                    spotColor = GlassShadowAmbient
                )
                .clip(tileShape)
                .background(Color.White.copy(alpha = 0.82f))
                .then(
                    if (isRunningSection) {
                        Modifier.border(
                            width = 1.dp,
                            color = AppleBlue.copy(alpha = 0.42f),
                            shape = tileShape
                        )
                    } else {
                        Modifier.border(
                            width = 0.5.dp,
                            color = Color.White.copy(alpha = 0.8f),
                            shape = tileShape
                        )
                    }
                ),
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
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = (iconSize.value * 0.42f).coerceAtLeast(9f).sp
                    ),
                    color = InkPrimary
                )
            }
        }

        if (showCompactLabel) {
            Spacer(modifier = Modifier.height((2f * compactScale).dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = (10f * compactScale).coerceAtLeast(7f).sp,
                    lineHeight = (12f * compactScale).coerceAtLeast(8.5f).sp
                ),
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height((3f * compactScale).dp))

        Box(
            modifier = Modifier.height((4f * compactScale).dp),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = showRunningDot,
                enter = fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.6f, stiffness = 460f)),
                exit = fadeOut(tween(130)) + scaleOut()
            ) {
                Box(
                    modifier = Modifier
                        .width(((if (isRunningSection) 14f else 6f) * compactScale).dp)
                        .height((3.5f * compactScale).dp)
                        .clip(CircleShape)
                        .background(if (isRunningSection) AppleBlue else AppleBlue.copy(alpha = 0.78f))
                )
            }
        }
    }
}

@Composable
private fun LongPressQuickActionCard(
    app: DockAppInfo,
    isPinned: Boolean,
    onTogglePin: () -> Unit,
    onHideApp: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .widthIn(min = 216.dp, max = 260.dp)
            .shadow(16.dp, cardShape, ambientColor = GlassShadowAmbient, spotColor = GlassShadowAmbient)
            .clip(cardShape)
            .background(Color.White.copy(alpha = 0.95f))
            .border(1.dp, Color.White, cardShape)
            .padding(12.dp)
            .testTag("dock_long_press_menu"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppleBlueSoft),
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
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (app.isWorkProfile) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Work,
                            contentDescription = null,
                            tint = if (app.isProfilePaused) InkTertiary else AppleBlue,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = stringResource(
                                if (app.isProfilePaused) R.string.work_profile_paused else R.string.badge_work
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (app.isProfilePaused) InkTertiary else AppleBlue,
                            maxLines = 1
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0x120F172A))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_dismiss_menu),
                    tint = InkSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickMenuActionButton(
                label = stringResource(if (isPinned) R.string.quick_action_unpin else R.string.quick_action_pin),
                icon = Icons.Rounded.PushPin,
                tint = if (isPinned) AmberPending else AppleBlue,
                bgColor = if (isPinned) AmberPending.copy(alpha = 0.13f) else AppleBlueSoft,
                onClick = onTogglePin,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_action_pin_toggle")
            )
            QuickMenuActionButton(
                label = stringResource(R.string.quick_action_hide),
                icon = Icons.Rounded.VisibilityOff,
                tint = CoralAlert,
                bgColor = CoralAlert.copy(alpha = 0.12f),
                onClick = onHideApp,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_action_hide_app")
            )
            QuickMenuActionButton(
                label = stringResource(R.string.quick_action_info),
                icon = Icons.Rounded.Info,
                tint = InkPrimary,
                bgColor = Color(0x0D0F172A),
                onClick = onOpenAppInfo,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_action_app_info")
            )
        }
    }
}

@Composable
private fun QuickMenuActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bgColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TuckedEdgeHandle(
    dockPosition: DockPosition,
    glassOpacity: Float,
    onExpand: () -> Unit
) {
    val isVertical = dockPosition.isVerticalSidebar
    val isRight = dockPosition == DockPosition.RIGHT_VERTICAL
    val expandCd = stringResource(R.string.cd_expand_tucked_dock)
    val handleShape = when {
        isRight -> RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp, topEnd = 0.dp, bottomEnd = 0.dp)
        isVertical -> RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 14.dp, bottomEnd = 14.dp)
        else -> RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
    }

    Box(
        modifier = Modifier
            .shadow(8.dp, handleShape, ambientColor = GlassShadowAmbient, spotColor = GlassShadowAmbient)
            .clip(handleShape)
            .background(Color.White.copy(alpha = (glassOpacity * 0.88f).coerceIn(0.45f, 0.90f)))
            .border(1.dp, Color.White.copy(alpha = 0.92f), handleShape)
            .clickable(onClick = onExpand)
            .semantics { contentDescription = expandCd }
            .padding(
                horizontal = if (isVertical) 6.dp else 18.dp,
                vertical = if (isVertical) 18.dp else 6.dp
            )
            .testTag("landscape_tucked_handle"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(if (isVertical) 4.dp else 36.dp)
                .height(if (isVertical) 36.dp else 4.dp)
                .clip(CircleShape)
                .background(AppleBlue.copy(alpha = 0.8f))
        )
    }
}

@Composable
private fun LandscapeReTuckPill(onClick: () -> Unit) {
    val tuckCd = stringResource(R.string.cd_tuck_dock)
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(0x120F172A))
            .clickable(onClick = onClick)
            .semantics { contentDescription = tuckCd },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = null,
            tint = InkTertiary,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun EmptyDockPlaceholder() {
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Apps,
            contentDescription = null,
            tint = AppleBlue,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = stringResource(R.string.section_pinned_title),
            style = MaterialTheme.typography.labelLarge,
            color = InkPrimary
        )
    }
}

private fun findNearestIndex(
    pos: Float,
    centers: Map<Int, Float>,
    maxDistancePx: Float
): Int {
    if (centers.isEmpty()) return -1
    var nearestIndex = -1
    var bestDist = Float.MAX_VALUE
    for ((idx, c) in centers) {
        val d = abs(pos - c)
        if (d < bestDist) {
            bestDist = d
            nearestIndex = idx
        }
    }
    return if (bestDist < maxDistancePx) nearestIndex else -1
}
