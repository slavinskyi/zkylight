package com.example.zkylight.ui

import android.graphics.Bitmap
import android.os.SystemClock
import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.zkylight.data.DetectedTelegramChat
import com.example.zkylight.data.SampleDataFactory
import com.example.zkylight.model.BrandLogoIcon
import com.example.zkylight.model.CalendarEvent
import com.example.zkylight.model.CalendarViewMode
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.FlipClockStyle
import com.example.zkylight.model.KidDrawing
import com.example.zkylight.model.LockUnlockMethod
import com.example.zkylight.model.NavDestination
import com.example.zkylight.model.PhotoMemory
import com.example.zkylight.model.PhotoSourceType
import com.example.zkylight.model.RewardType
import com.example.zkylight.model.ScreensaverMode
import com.example.zkylight.model.SlideshowFitMode
import com.example.zkylight.model.SlideshowWidgetStyle
import com.example.zkylight.model.WeatherCityMatch
import com.example.zkylight.model.ZkylightState
import com.example.zkylight.ui.components.FlipClockScreensaverOverlay
import com.example.zkylight.ui.components.LocalImmichApiKey
import com.example.zkylight.ui.components.SectionUnlockDialog
import com.example.zkylight.ui.screens.CalendarScreen
import com.example.zkylight.ui.screens.ChoresRewardsScreen
import com.example.zkylight.ui.screens.DashboardScreen
import com.example.zkylight.ui.screens.DrawingScreen
import com.example.zkylight.ui.screens.KeepListsScreen
import com.example.zkylight.ui.screens.NightModeOverlay
import com.example.zkylight.ui.screens.PhotosScreen
import com.example.zkylight.ui.screens.ScreensaverSlideshowOverlay
import com.example.zkylight.ui.screens.ServicesScreen
import com.example.zkylight.ui.screens.SettingsScreen
import com.example.zkylight.ui.screens.SkiCamsScreen
import com.example.zkylight.ui.screens.WeatherScreen
import com.example.zkylight.ui.theme.ZkylightColors
import com.example.zkylight.ui.theme.ZkylightTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalTime

@Composable
fun ZkylightApp(
    viewModel: ZkylightViewModel = viewModel(),
    lastUserInteractionFlow: StateFlow<Long>? = null,
    onKeepScreenOnChanged: (Boolean) -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val banner by viewModel.bannerMessage.collectAsState()
    val fallbackInteractionFlow = remember { MutableStateFlow(SystemClock.elapsedRealtime()) }
    val activityInteractionElapsed by (lastUserInteractionFlow ?: fallbackInteractionFlow).collectAsState()

    val lockedDestination = state.settings.lockedDestination
    var currentDestination by remember { mutableStateOf(lockedDestination ?: NavDestination.DASHBOARD) }
    var isSlideshowActive by remember { mutableStateOf(false) }

    // Keep active screen pinned to lockedDestination whenever Lock Mode is active, and exit disabled modules
    LaunchedEffect(
        lockedDestination,
        state.settings.showListsModule,
        state.settings.showDrawingModule,
        state.settings.showWeatherModule,
        state.settings.showSkiCamsModule
    ) {
        if (!state.settings.showListsModule && currentDestination == NavDestination.LISTS) {
            currentDestination = NavDestination.DASHBOARD
        } else if (!state.settings.showDrawingModule && currentDestination == NavDestination.DRAW) {
            currentDestination = NavDestination.DASHBOARD
        } else if (!state.settings.showWeatherModule && currentDestination == NavDestination.WEATHER) {
            currentDestination = NavDestination.DASHBOARD
        } else if (!state.settings.showSkiCamsModule && currentDestination == NavDestination.SKI_CAMS) {
            currentDestination = NavDestination.DASHBOARD
        } else if (lockedDestination != null && currentDestination != lockedDestination) {
            currentDestination = lockedDestination
        }
    }
    var slideshowSessionId by remember { mutableIntStateOf(0) }
    var slideshowStartPhotoId by remember { mutableStateOf<String?>(null) }
    var slideshowPhotos by remember { mutableStateOf<List<PhotoMemory>>(emptyList()) }
    var manualNightPreview by remember { mutableStateOf(false) }
    var lastInteractionElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var tempNightWakeUntilElapsedMs by remember { mutableLongStateOf(0L) }
    var isNightScheduleActive by remember { mutableStateOf(false) }
    var lastKeepScreenOn by remember { mutableStateOf<Boolean?>(null) }
    var cachedServicesWebView by remember { mutableStateOf<WebView?>(null) }

    // Mirror Activity.dispatchTouchEvent(ACTION_DOWN) into monotonic elapsedRealtime so EVERY screen (including locked Draw) starts slideshow reliably
    LaunchedEffect(activityInteractionElapsed) {
        if (activityInteractionElapsed > lastInteractionElapsedMs) {
            lastInteractionElapsedMs = activityInteractionElapsed
        }
    }

    // Shared 3-minute Parent PIN session across Settings & Services
    var parentUnlockedUntilMillis by remember { mutableLongStateOf(0L) }
    var isParentUnlocked by remember { mutableStateOf(false) }

    fun unlockParentFor3Minutes() {
        parentUnlockedUntilMillis = System.currentTimeMillis() + 3 * 60_000L
        isParentUnlocked = true
    }

    fun lockParentNow() {
        parentUnlockedUntilMillis = 0L
        isParentUnlocked = false
    }

    val appContext = LocalContext.current

    DisposableEffect(Unit) {
        onDispose {
            cachedServicesWebView?.destroy()
            cachedServicesWebView = null
        }
    }

    // Reclaim WebView & bitmap cache RAM during fullscreen slideshow / night mode on 2 GB RAM tablets
    LaunchedEffect(isSlideshowActive, isNightScheduleActive, manualNightPreview, currentDestination) {
        val inOverlay = isSlideshowActive || isNightScheduleActive || manualNightPreview
        if (inOverlay) {
            cachedServicesWebView?.let { wv ->
                runCatching {
                    wv.onPause()
                    wv.pauseTimers()
                    if (currentDestination != NavDestination.SERVICES) {
                        wv.destroy()
                        cachedServicesWebView = null
                    }
                }
            }
            runCatching { appContext.imageLoader.memoryCache?.clear() }
        } else if (currentDestination == NavDestination.SERVICES) {
            cachedServicesWebView?.let { wv ->
                runCatching {
                    wv.onResume()
                    wv.resumeTimers()
                }
            }
        } else {
            cachedServicesWebView?.let { wv ->
                runCatching { wv.onPause() }
            }
        }
    }

    var activeScreensaverModeOverride by remember { mutableStateOf<ScreensaverMode?>(null) }

    fun launchScreensaver(startId: String?, forceMode: ScreensaverMode? = null) {
        val resolvedMode = when {
            forceMode != null -> forceMode
            startId != null -> ScreensaverMode.PHOTO_SLIDESHOW
            else -> state.settings.screensaverMode
        }
        activeScreensaverModeOverride = resolvedMode
        if (resolvedMode == ScreensaverMode.PHOTO_SLIDESHOW) {
            slideshowPhotos = viewModel.getSlideshowPhotos(startPhotoId = startId)
            slideshowStartPhotoId = startId
            slideshowSessionId++
        }
        isSlideshowActive = true
        // Auto-lock parent controls whenever tablet enters screensaver
        lockParentNow()
    }

    // Auto-dismiss feedback banner after 3.5s
    LaunchedEffect(banner) {
        if (banner != null) {
            delay(3_500L)
            viewModel.dismissBanner()
        }
    }

    // If slideshow started before Immich finished syncing, populate slides as soon as photos/drawings arrive
    LaunchedEffect(isSlideshowActive, state.photos, state.drawings) {
        if (isSlideshowActive && slideshowPhotos.isEmpty() && (state.photos.isNotEmpty() || state.drawings.isNotEmpty())) {
            slideshowPhotos = viewModel.getSlideshowPhotos(startPhotoId = slideshowStartPhotoId)
        }
    }

    val latestSettings by rememberUpdatedState(state.settings)

    // Uninterrupted monotonic timer for active hours + inactivity auto-screensaver across ALL screens (including locked Draw!)
    LaunchedEffect(Unit) {
        while (true) {
            val cfg = latestSettings
            val nowElapsed = SystemClock.elapsedRealtime()
            val nowWall = System.currentTimeMillis()
            val hour = LocalTime.now().hour
            val startH = cfg.activeStartHour
            val endH = cfg.activeEndHour
            val inActiveWindow = if (startH <= endH) {
                hour in startH until endH
            } else {
                hour >= startH || hour < endH
            }
            val shouldKeepOn = inActiveWindow || isSlideshowActive || nowElapsed < tempNightWakeUntilElapsedMs
            if (lastKeepScreenOn != shouldKeepOn) {
                lastKeepScreenOn = shouldKeepOn
                onKeepScreenOnChanged(shouldKeepOn)
            }

            isNightScheduleActive = !inActiveWindow && nowElapsed > tempNightWakeUntilElapsedMs
            if (isParentUnlocked && nowWall > parentUnlockedUntilMillis) {
                isParentUnlocked = false
            }

            val timeoutMillis = cfg.screensaverTimeoutMinutes.coerceAtLeast(1) * 60_000L
            if (!isNightScheduleActive && !manualNightPreview && !isSlideshowActive) {
                val idleMs = nowElapsed - lastInteractionElapsedMs
                if (idleMs >= timeoutMillis) {
                    launchScreensaver(startId = null, forceMode = null)
                }
            }
            delay(1_500L)
        }
    }

    ZkylightTheme(preset = state.settings.themePreset) {
        CompositionLocalProvider(LocalImmichApiKey provides state.settings.immichApiKey) {
            ZkylightAppContent(
                state = state,
                bannerMessage = banner,
                currentDestination = currentDestination,
                isParentUnlocked = isParentUnlocked,
                onParentUnlocked = ::unlockParentFor3Minutes,
                onParentLocked = ::lockParentNow,
                isSlideshowActive = isSlideshowActive,
                activeScreensaverMode = activeScreensaverModeOverride ?: state.settings.screensaverMode,
                slideshowSessionId = slideshowSessionId,
                slideshowPhotos = slideshowPhotos,
                slideshowStartPhotoId = slideshowStartPhotoId,
                onSlideshowBatchExhausted = {
                    viewModel.reshuffleSlideshowBatch { newBatch ->
                        slideshowPhotos = newBatch
                        slideshowStartPhotoId = null
                    }
                },
                cachedServicesWebView = cachedServicesWebView,
                onCacheServicesWebView = { cachedServicesWebView = it },
                isNightModeVisible = manualNightPreview || isNightScheduleActive,
                lockedDestination = lockedDestination,
                onToggleLockMode = {
                    lastInteractionElapsedMs = SystemClock.elapsedRealtime()
                    if (lockedDestination != null) {
                        viewModel.setLockedDestination(null)
                    } else {
                        viewModel.setLockedDestination(currentDestination)
                    }
                },
                onSelectBrandLogo = viewModel::setBrandLogoIcon,
                onShowHint = viewModel::showBanner,
                onAnyInteraction = {
                    // Only used when running without Activity flow (e.g. Preview)
                    if (lastUserInteractionFlow == null) {
                        lastInteractionElapsedMs = SystemClock.elapsedRealtime()
                    }
                },
                onSelectDestination = { dest ->
                    if (lockedDestination == null || dest == lockedDestination) {
                        currentDestination = dest
                    }
                },
                onStartSlideshow = { startId -> launchScreensaver(startId = startId, forceMode = if (startId != null) ScreensaverMode.PHOTO_SLIDESHOW else null) },
                onStartPhotoSlideshowDirect = { launchScreensaver(startId = null, forceMode = ScreensaverMode.PHOTO_SLIDESHOW) },
                onStartFlipClock = { launchScreensaver(startId = null, forceMode = ScreensaverMode.FLIP_CLOCK) },
                onStopSlideshow = {
                    isSlideshowActive = false
                    activeScreensaverModeOverride = null
                    lastInteractionElapsedMs = SystemClock.elapsedRealtime()
                },
                onWakeFromNight = {
                    manualNightPreview = false
                    tempNightWakeUntilElapsedMs = SystemClock.elapsedRealtime() + 30 * 60_000L
                    lastInteractionElapsedMs = SystemClock.elapsedRealtime()
                },
                onTestNightMode = { manualNightPreview = true },
                onRefreshWeather = viewModel::refreshWeather,
                onToggleWeatherUnit = viewModel::setWeatherUnit,
                onSearchWeatherCities = viewModel::searchWeatherCities,
                onRefreshSkiCams = viewModel::refreshSkiResorts,
                onSelectSkiCamsRefreshMinutes = viewModel::setSkiCamsRefreshMinutes,
                onCalendarViewModeChange = viewModel::setCalendarViewMode,
                onUpsertEvent = viewModel::upsertEvent,
                onDeleteEvent = viewModel::deleteEvent,
                onGrabChore = viewModel::grabChore,
                onReleaseChore = viewModel::releaseChore,
                onCompleteChore = viewModel::completeChore,
                onAddChore = viewModel::addChore,
                onDeleteChore = viewModel::deleteChore,
                onResetCompletedChores = viewModel::resetCompletedChores,
                onAdjustStars = viewModel::adjustKidStars,
                onRedeemStars = viewModel::redeemStars,
                onToggleKeepItem = viewModel::toggleKeepItem,
                onAddKeepItem = viewModel::addKeepItem,
                onDeleteKeepItem = viewModel::deleteKeepItem,
                onCreateKeepList = viewModel::createKeepList,
                onTogglePinKeepList = viewModel::togglePinKeepList,
                onDeleteKeepList = viewModel::deleteKeepList,
                onSyncKeepNow = { viewModel.syncKeepLists(forceSync = true, silent = false) },
                onSelectAlbum = viewModel::selectSlideshowAlbum,
                onToggleIncludeSelectedAlbum = viewModel::setIncludeSelectedAlbum,
                onToggleIncludeOnThisDay = viewModel::setIncludeOnThisDay,
                onToggleIncludeVideos = viewModel::setIncludeImmichVideos,
                onToggleMuteVideos = viewModel::setMuteSlideshowVideos,
                onToggleRandomLibrary = viewModel::setUseRandomLibraryPhotos,
                onToggleOnlyIdentifiedFaces = viewModel::setOnlyIdentifiedFaces,
                onTogglePersonSelected = viewModel::toggleSelectedPerson,
                onClearSelectedPeople = viewModel::clearSelectedPeople,
                onSelectRandomCount = viewModel::setRandomPhotoCount,
                onSelectFitMode = viewModel::setSlideshowFitMode,
                onSelectWidgetStyle = viewModel::setSlideshowWidgetStyle,
                onSelectScreensaverMode = viewModel::setScreensaverMode,
                onSelectFlipClockStyle = viewModel::setFlipClockStyle,
                onToggleFlipClock24Hour = { enabled ->
                    viewModel.updateSettings(state.settings.copy(flipClock24Hour = enabled))
                },
                onToggleFlipClockSeconds = { enabled ->
                    viewModel.updateSettings(state.settings.copy(flipClockShowSeconds = enabled))
                },
                onSyncImmichNow = { viewModel.syncImmichPhotos(silent = false) },
                onSaveDrawing = viewModel::saveKidDrawing,
                onDeleteDrawing = viewModel::deleteKidDrawing,
                onSaveSettings = viewModel::updateSettings,
                onUpsertMember = viewModel::upsertMember,
                onDeleteMember = viewModel::deleteMember,
                onConnectGoogleBrowser = viewModel::connectGoogleAccountViaBrowser,
                onConnectGoogleRefreshToken = viewModel::connectGoogleAccountWithRefreshToken,
                onRemoveGoogleAccount = viewModel::removeGoogleAccount,
                onRefreshGoogleCalendars = viewModel::refreshAccountCalendars,
                onSyncCalendarsNow = { viewModel.syncAllCalendars(silent = false) },
                onClearSampleEvents = viewModel::clearLocalSampleEvents,
                onDetectTelegramChatId = viewModel::detectTelegramChatId,
                onSendTestTelegram = viewModel::sendTestTelegramMessage,
                onPollTelegramNow = viewModel::pollTelegramNow,
                onClearTelegramWebhook = viewModel::clearTelegramWebhook,
                onTestAndSyncKeepBridge = viewModel::testAndSyncKeepBridge,
                onTestAndSyncImmich = viewModel::testAndSyncImmich,
                onAddExternalPhotoAlbum = viewModel::addExternalPhotoAlbum,
                onTestAndSyncExternalPhotoSource = viewModel::testAndSyncExternalPhotoSource,
                onTestAndSyncMedia = viewModel::testAndSyncMedia,
                onRefreshServices = viewModel::refreshServiceStatuses,
                onRefreshMedia = { viewModel.syncMediaUpdates(silent = false) },
                onResetDemoData = viewModel::resetDemoData
            )
        }
    }
}

@Composable
private fun ZkylightAppContent(
    state: ZkylightState,
    bannerMessage: String?,
    currentDestination: NavDestination,
    isParentUnlocked: Boolean,
    onParentUnlocked: () -> Unit,
    onParentLocked: () -> Unit,
    isSlideshowActive: Boolean,
    activeScreensaverMode: ScreensaverMode,
    slideshowSessionId: Int,
    slideshowPhotos: List<PhotoMemory>,
    slideshowStartPhotoId: String?,
    onSlideshowBatchExhausted: () -> Unit,
    cachedServicesWebView: WebView?,
    onCacheServicesWebView: (WebView) -> Unit,
    isNightModeVisible: Boolean,
    lockedDestination: NavDestination?,
    onToggleLockMode: () -> Unit,
    onSelectBrandLogo: (BrandLogoIcon) -> Unit,
    onShowHint: (String) -> Unit,
    onAnyInteraction: () -> Unit,
    onSelectDestination: (NavDestination) -> Unit,
    onStartSlideshow: (String?) -> Unit,
    onStartPhotoSlideshowDirect: () -> Unit,
    onStartFlipClock: () -> Unit,
    onStopSlideshow: () -> Unit,
    onWakeFromNight: () -> Unit,
    onTestNightMode: () -> Unit,
    onRefreshWeather: () -> Unit,
    onToggleWeatherUnit: (Boolean) -> Unit,
    onSearchWeatherCities: (String, (List<WeatherCityMatch>) -> Unit) -> Unit,
    onRefreshSkiCams: () -> Unit,
    onSelectSkiCamsRefreshMinutes: (Int) -> Unit,
    onCalendarViewModeChange: (CalendarViewMode) -> Unit,
    onUpsertEvent: (CalendarEvent) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onGrabChore: (String, String) -> Unit,
    onReleaseChore: (String) -> Unit,
    onCompleteChore: (String, String?) -> Unit,
    onAddChore: (String, String, Int, String) -> Unit,
    onDeleteChore: (String) -> Unit,
    onResetCompletedChores: () -> Unit,
    onAdjustStars: (String, Int) -> Unit,
    onRedeemStars: (String, Int, RewardType) -> Unit,
    onToggleKeepItem: (String, String) -> Unit,
    onAddKeepItem: (String, String) -> Unit,
    onDeleteKeepItem: (String, String) -> Unit,
    onCreateKeepList: (String, Long) -> Unit,
    onTogglePinKeepList: (String) -> Unit,
    onDeleteKeepList: (String) -> Unit,
    onSyncKeepNow: () -> Unit,
    onSelectAlbum: (String) -> Unit,
    onToggleIncludeSelectedAlbum: (Boolean) -> Unit,
    onToggleIncludeOnThisDay: (Boolean) -> Unit,
    onToggleIncludeVideos: (Boolean) -> Unit,
    onToggleMuteVideos: (Boolean) -> Unit,
    onToggleRandomLibrary: (Boolean) -> Unit,
    onToggleOnlyIdentifiedFaces: (Boolean) -> Unit,
    onTogglePersonSelected: (String) -> Unit,
    onClearSelectedPeople: () -> Unit,
    onSelectRandomCount: (Int) -> Unit,
    onSelectFitMode: (SlideshowFitMode) -> Unit,
    onSelectWidgetStyle: (SlideshowWidgetStyle) -> Unit,
    onSelectScreensaverMode: (ScreensaverMode) -> Unit,
    onSelectFlipClockStyle: (FlipClockStyle) -> Unit,
    onToggleFlipClock24Hour: (Boolean) -> Unit,
    onToggleFlipClockSeconds: (Boolean) -> Unit,
    onSyncImmichNow: () -> Unit,
    onSaveDrawing: (Bitmap, String, String?, (KidDrawing) -> Unit) -> Unit,
    onDeleteDrawing: (String) -> Unit,
    onSaveSettings: (com.example.zkylight.model.AppSettings) -> Unit,
    onUpsertMember: (FamilyMember) -> Unit,
    onDeleteMember: (String) -> Unit,
    onConnectGoogleBrowser: (String, String, (String) -> Unit, (Boolean, String) -> Unit) -> Unit,
    onConnectGoogleRefreshToken: (String, String, String, (Boolean, String) -> Unit) -> Unit,
    onRemoveGoogleAccount: (String) -> Unit,
    onRefreshGoogleCalendars: (String) -> Unit,
    onSyncCalendarsNow: () -> Unit,
    onClearSampleEvents: () -> Unit,
    onDetectTelegramChatId: (String, (Result<DetectedTelegramChat>) -> Unit) -> Unit,
    onSendTestTelegram: (String, String, (Boolean, String) -> Unit) -> Unit,
    onPollTelegramNow: (String, String, (Boolean, String) -> Unit) -> Unit,
    onClearTelegramWebhook: (String, (Boolean, String) -> Unit) -> Unit,
    onTestAndSyncKeepBridge: (String, String, (Boolean, String) -> Unit) -> Unit,
    onTestAndSyncImmich: (String, String, (Boolean, String) -> Unit) -> Unit,
    onAddExternalPhotoAlbum: (PhotoSourceType, String, String, (Boolean, String) -> Unit) -> Unit,
    onTestAndSyncExternalPhotoSource: (PhotoSourceType, (Boolean, String) -> Unit) -> Unit,
    onTestAndSyncMedia: (String, String, String, String, (String) -> Unit) -> Unit,
    onRefreshServices: () -> Unit,
    onRefreshMedia: () -> Unit,
    onResetDemoData: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZkylightColors.Canvas)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) {
                            onAnyInteraction()
                        }
                    }
                }
            }
    ) {
        // Zero-Teardown KeepAliveTabHost state: every tab you visit stays warm in Compose's slot table
        var visitedTabs by remember { mutableStateOf(setOf(currentDestination)) }
        var openWhatsNewNonce by remember { mutableIntStateOf(0) }
        var isHoldingLock by remember { mutableStateOf(false) }
        var lockHoldProgress by remember { mutableFloatStateOf(0f) }
        var showUnlockDialog by remember { mutableStateOf(false) }
        var showLogoPicker by remember { mutableStateOf(false) }

        LaunchedEffect(lockedDestination, isSlideshowActive) {
            if (lockedDestination == null || isSlideshowActive) {
                showUnlockDialog = false
            }
            if (lockedDestination != null || isSlideshowActive) {
                showLogoPicker = false
            }
        }

        val effectiveVisited = remember(visitedTabs, currentDestination) {
            if (currentDestination in visitedTabs) visitedTabs else visitedTabs + currentDestination
        }
        val mountedTabs = remember(effectiveVisited) {
            NavDestination.entries.filter { it in effectiveVisited }
        }
        val activeIndex = mountedTabs.indexOf(currentDestination).coerceAtLeast(0)
        val selectTab: (NavDestination) -> Unit = remember(onSelectDestination, lockedDestination) {
            { dest ->
                if (lockedDestination == null || dest == lockedDestination) {
                    if (dest !in visitedTabs) visitedTabs = visitedTabs + dest
                    onSelectDestination(dest)
                }
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            // Classic Left Navigation Rail
            ZkylightNavRail(
                brandLogoIcon = state.settings.brandLogoIcon,
                showListsModule = state.settings.showListsModule,
                showDrawingModule = state.settings.showDrawingModule,
                showWeatherModule = state.settings.showWeatherModule,
                showSkiCamsModule = state.settings.showSkiCamsModule,
                currentDestination = currentDestination,
                lockedDestination = lockedDestination,
                lockHoldProgress = lockHoldProgress,
                isHoldingLock = isHoldingLock,
                onSelect = selectTab,
                onTriggerSlideshow = { onStartSlideshow(null) },
                onLogoLongPress = { if (lockedDestination == null) showLogoPicker = true },
                onLockHoldChanged = { holding, progress ->
                    isHoldingLock = holding
                    lockHoldProgress = progress
                },
                onLockHoldCompleted = onToggleLockMode,
                onUnlockTap = { showUnlockDialog = true },
                onLockShortTapHint = {
                    val label = currentDestination.displayLabel()
                    onShowHint("Hold Lock for 5 seconds to lock to $label")
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // Visible Lock Mode Bar (tells older kids when Lock Mode is active & how to unlock visually)
                if (lockedDestination != null || isHoldingLock) {
                    LockModeStatusBar(
                        lockedDestination = lockedDestination,
                        currentDestination = currentDestination,
                        unlockMethod = state.settings.lockUnlockMethod,
                        isHoldingLock = isHoldingLock,
                        holdProgress = lockHoldProgress,
                        onOpenUnlock = { if (lockedDestination != null) showUnlockDialog = true }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Layout(
                    modifier = Modifier.fillMaxSize(),
                    content = {
                        mountedTabs.forEach { dest ->
                            key(dest) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    when (dest) {
                                        NavDestination.DASHBOARD -> DashboardScreen(
                                            state = state,
                                            isActive = currentDestination == NavDestination.DASHBOARD && !isSlideshowActive && !isNightModeVisible,
                                            onNavigate = selectTab,
                                            onOpenWhatsNew = {
                                                openWhatsNewNonce++
                                                selectTab(NavDestination.SERVICES)
                                            },
                                            onRefreshMedia = onRefreshMedia,
                                            onStartSlideshow = onStartSlideshow,
                                            onRefreshWeather = {
                                                onRefreshWeather()
                                                if (state.settings.showWeatherModule && lockedDestination == null) {
                                                    selectTab(NavDestination.WEATHER)
                                                }
                                            },
                                            onToggleKeepItem = onToggleKeepItem
                                        )

                                        NavDestination.CALENDAR -> CalendarScreen(
                                            members = state.members,
                                            events = state.events,
                                            viewMode = state.settings.calendarViewMode,
                                            onViewModeChange = onCalendarViewModeChange,
                                            isSyncing = state.isSyncingCalendar,
                                            calendarAuthWarning = state.calendarAuthWarning,
                                            onOpenSettings = { selectTab(NavDestination.SETTINGS) },
                                            onSyncNow = onSyncCalendarsNow,
                                            onUpsertEvent = onUpsertEvent,
                                            onDeleteEvent = onDeleteEvent
                                        )

                                        NavDestination.CHORES -> ChoresRewardsScreen(
                                            members = state.members,
                                            chores = state.chores,
                                            redemptions = state.redemptions,
                                            telegramAlerts = state.telegramAlerts,
                                            settings = state.settings,
                                            onGrabChore = onGrabChore,
                                            onReleaseChore = onReleaseChore,
                                            onCompleteChore = onCompleteChore,
                                            onAddChore = onAddChore,
                                            onDeleteChore = onDeleteChore,
                                            onResetCompletedChores = onResetCompletedChores,
                                            onAdjustStars = onAdjustStars,
                                            onRedeemStars = onRedeemStars
                                        )

                                        NavDestination.LISTS -> KeepListsScreen(
                                            keepLists = state.keepLists,
                                            isSyncing = state.isSyncingKeep,
                                            syncStatusText = state.keepSyncStatusText,
                                            onSyncNow = onSyncKeepNow,
                                            onToggleItem = onToggleKeepItem,
                                            onAddItem = onAddKeepItem,
                                            onDeleteItem = onDeleteKeepItem,
                                            onCreateList = onCreateKeepList,
                                            onTogglePin = onTogglePinKeepList,
                                            onDeleteList = onDeleteKeepList
                                        )

                                        NavDestination.PHOTOS -> PhotosScreen(
                                            albums = state.albums,
                                            people = state.immichPeople,
                                            photos = state.photos,
                                            weather = state.weather,
                                            settings = state.settings,
                                            isSectionLocked = lockedDestination == NavDestination.PHOTOS,
                                            isSyncingImmich = state.isSyncingImmich,
                                            immichSyncStatusText = state.immichSyncStatusText,
                                            onSyncImmich = onSyncImmichNow,
                                            onSelectAlbum = onSelectAlbum,
                                            onToggleIncludeSelectedAlbum = onToggleIncludeSelectedAlbum,
                                            onToggleIncludeOnThisDay = onToggleIncludeOnThisDay,
                                            onToggleIncludeVideos = onToggleIncludeVideos,
                                            onToggleMuteVideos = onToggleMuteVideos,
                                            onToggleRandomLibrary = onToggleRandomLibrary,
                                            onToggleOnlyIdentifiedFaces = onToggleOnlyIdentifiedFaces,
                                            onTogglePersonSelected = onTogglePersonSelected,
                                            onClearSelectedPeople = onClearSelectedPeople,
                                            onSelectRandomCount = onSelectRandomCount,
                                            onSelectFitMode = onSelectFitMode,
                                            onSelectWidgetStyle = onSelectWidgetStyle,
                                            onSelectScreensaverMode = onSelectScreensaverMode,
                                            onSelectFlipClockStyle = onSelectFlipClockStyle,
                                            onToggleFlipClock24Hour = onToggleFlipClock24Hour,
                                            onToggleFlipClockSeconds = onToggleFlipClockSeconds,
                                            onStartSlideshow = { startId ->
                                                if (startId != null) onStartSlideshow(startId) else onStartPhotoSlideshowDirect()
                                            },
                                            onStartFlipClock = onStartFlipClock
                                        )

                                        NavDestination.DRAW -> DrawingScreen(
                                            drawings = state.drawings,
                                            members = state.members,
                                            isSectionLocked = lockedDestination == NavDestination.DRAW,
                                            onSaveDrawing = onSaveDrawing,
                                            onDeleteDrawing = onDeleteDrawing
                                        )

                                        NavDestination.WEATHER -> WeatherScreen(
                                            weather = state.weather,
                                            useFahrenheit = state.settings.useFahrenheit,
                                            onToggleUnit = onToggleWeatherUnit,
                                            onRefresh = onRefreshWeather
                                        )

                                        NavDestination.SKI_CAMS -> SkiCamsScreen(
                                            resorts = state.skiResorts,
                                            isActive = currentDestination == NavDestination.SKI_CAMS && !isSlideshowActive && !isNightModeVisible,
                                            isSyncing = state.isSyncingSkiCams,
                                            refreshNonce = state.skiCamsRefreshNonce,
                                            refreshMinutes = state.settings.skiCamsRefreshMinutes,
                                            useFahrenheit = state.settings.useFahrenheit,
                                            onSelectRefreshMinutes = onSelectSkiCamsRefreshMinutes,
                                            onRefreshNow = onRefreshSkiCams
                                        )

                                        NavDestination.SERVICES -> ServicesScreen(
                                            dashboardUrl = state.settings.serverDashboardUrl,
                                            parentPin = state.settings.parentPin,
                                            isParentUnlocked = isParentUnlocked,
                                            onParentUnlocked = onParentUnlocked,
                                            onParentLocked = onParentLocked,
                                            serviceStatuses = state.serviceStatuses,
                                            isCheckingServices = state.isCheckingServices,
                                            embyLatest = state.embyLatest,
                                            bookOrbitLatest = state.bookOrbitLatest,
                                            bookOrbitApiKey = state.settings.bookOrbitApiKey,
                                            isSyncingMedia = state.isSyncingMedia,
                                            mediaSyncStatusText = state.mediaSyncStatusText,
                                            openWhatsNewNonce = openWhatsNewNonce,
                                            cachedWebView = cachedServicesWebView,
                                            onCacheWebView = onCacheServicesWebView,
                                            onRefreshServices = onRefreshServices,
                                            onRefreshMedia = onRefreshMedia
                                        )

                                        NavDestination.SETTINGS -> SettingsScreen(
                                            members = state.members,
                                            settings = state.settings,
                                            weather = state.weather,
                                            samplePhoto = state.photos.firstOrNull { !it.remoteUrl.isNullOrBlank() },
                                            isParentUnlocked = isParentUnlocked,
                                            onParentUnlocked = onParentUnlocked,
                                            onParentLocked = onParentLocked,
                                            isSyncingCalendar = state.isSyncingCalendar,
                                            calendarSyncStatusText = state.calendarSyncStatusText,
                                            isSyncingPhotos = state.isSyncingImmich,
                                            photoSyncStatusText = state.immichSyncStatusText,
                                            onSaveSettings = onSaveSettings,
                                            onUpsertMember = onUpsertMember,
                                            onDeleteMember = onDeleteMember,
                                            onConnectGoogleBrowser = onConnectGoogleBrowser,
                                            onConnectGoogleRefreshToken = onConnectGoogleRefreshToken,
                                            onRemoveGoogleAccount = onRemoveGoogleAccount,
                                            onRefreshGoogleCalendars = onRefreshGoogleCalendars,
                                            onSyncCalendarsNow = onSyncCalendarsNow,
                                            onClearSampleEvents = onClearSampleEvents,
                                            onDetectTelegramChatId = onDetectTelegramChatId,
                                            onSendTestTelegram = onSendTestTelegram,
                                            onPollTelegramNow = onPollTelegramNow,
                                            onClearTelegramWebhook = onClearTelegramWebhook,
                                            onTestAndSyncKeepBridge = onTestAndSyncKeepBridge,
                                            onTestAndSyncImmich = onTestAndSyncImmich,
                                            onAddExternalPhotoAlbum = onAddExternalPhotoAlbum,
                                            onTestAndSyncExternalPhotoSource = onTestAndSyncExternalPhotoSource,
                                            onSyncAllPhotosNow = onSyncImmichNow,
                                            onTestAndSyncMedia = onTestAndSyncMedia,
                                            onSearchWeatherCities = onSearchWeatherCities,
                                            onPreviewFlipClock = onStartFlipClock,
                                            onTestNightMode = onTestNightMode,
                                            onResetDemoData = onResetDemoData
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { measurables, constraints ->
                    // Measure & place ONLY the active tab; inactive tabs remain warm in memory with 0 layout/draw cost!
                    val activeMeasurable = measurables.getOrNull(activeIndex)
                    val placeable = activeMeasurable?.measure(constraints)
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable?.placeRelative(0, 0)
                    }
                }

                // Floating Toast Banner
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = bannerMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ZkylightColors.NavRail,
                            shadowElevation = 6.dp
                        ) {
                            Text(
                                text = bannerMessage.orEmpty(),
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
            }
        }

        // Fullscreen Screensaver Overlay: Photo Slideshow OR Theme-Synced Fullscreen Flip Clock
        if (isSlideshowActive && !isNightModeVisible) {
            if (activeScreensaverMode == ScreensaverMode.FLIP_CLOCK) {
                FlipClockScreensaverOverlay(
                    style = state.settings.flipClockStyle,
                    use24Hour = state.settings.flipClock24Hour,
                    showSeconds = state.settings.flipClockShowSeconds,
                    weather = state.weather,
                    useFahrenheit = state.settings.useFahrenheit,
                    events = state.events,
                    members = state.members,
                    onSwitchToPhotoSlideshow = onStartPhotoSlideshowDirect,
                    onDismiss = onStopSlideshow
                )
            } else {
                key(slideshowSessionId) {
                    ScreensaverSlideshowOverlay(
                        photos = slideshowPhotos,
                        initialPhotoId = slideshowStartPhotoId,
                        events = state.events,
                        members = state.members,
                        weather = state.weather,
                        useFahrenheit = state.settings.useFahrenheit,
                        widgetStyle = state.settings.slideshowWidgetStyle,
                        fitMode = state.settings.slideshowFitMode,
                        muteVideos = state.settings.muteSlideshowVideos,
                        onToggleMuteVideos = onToggleMuteVideos,
                        onBatchExhausted = onSlideshowBatchExhausted,
                        onDismiss = onStopSlideshow
                    )
                }
            }
        }

        // Night Sleep Schedule Overlay (outside 7 AM - 10 PM)
        if (isNightModeVisible) {
            NightModeOverlay(
                activeStartHour = state.settings.activeStartHour,
                activeEndHour = state.settings.activeEndHour,
                onWakeTemporarily = onWakeFromNight
            )
        }

        // Visual Kid-Safe Unlock Popover anchored bottom-left next to Lock/Unlock button
        if (showUnlockDialog && lockedDestination != null) {
            SectionUnlockDialog(
                method = state.settings.lockUnlockMethod,
                lockedSectionName = lockedDestination.displayLabel(),
                parentPin = state.settings.parentPin,
                onDismiss = { showUnlockDialog = false },
                onUnlocked = {
                    showUnlockDialog = false
                    onToggleLockMode()
                }
            )
        }

        // Cute Family Logo Picker Popover (triggered by long-pressing the top-left icon)
        if (showLogoPicker && lockedDestination == null) {
            BrandLogoPickerPopover(
                selected = state.settings.brandLogoIcon,
                onSelect = { chosen ->
                    onSelectBrandLogo(chosen)
                    showLogoPicker = false
                },
                onDismiss = { showLogoPicker = false }
            )
        }
    }
}

private fun NavDestination.displayLabel(): String = when (this) {
    NavDestination.DASHBOARD -> "Home"
    NavDestination.CALENDAR -> "Calendar"
    NavDestination.CHORES -> "Chores"
    NavDestination.LISTS -> "Lists"
    NavDestination.PHOTOS -> "Photos"
    NavDestination.DRAW -> "Draw"
    NavDestination.WEATHER -> "Weather"
    NavDestination.SKI_CAMS -> "Ski Cams"
    NavDestination.SERVICES -> "Services"
    NavDestination.SETTINGS -> "Settings"
}

@Composable
private fun BrandLogoPickerPopover(
    selected: BrandLogoIcon,
    onSelect: (BrandLogoIcon) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.2f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            )
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 78.dp, top = 12.dp)
                .width(310.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {}
                ),
            shape = RoundedCornerShape(20.dp),
            color = ZkylightColors.Surface,
            border = BorderStroke(1.dp, ZkylightColors.Border),
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pick Our Family Icon",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ZkylightColors.TextPrimary
                )
                BrandLogoIcon.entries.chunked(4).forEach { rowIcons ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowIcons.forEach { icon ->
                            val isSelected = icon == selected
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelect(icon) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) ZkylightColors.Primary.copy(alpha = 0.16f) else ZkylightColors.SurfaceMuted,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) ZkylightColors.Primary else ZkylightColors.Border
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(text = icon.emoji, fontSize = 24.sp)
                                    Text(
                                        text = icon.displayName,
                                        fontSize = 10.sp,
                                        color = ZkylightColors.TextSecondary,
                                        maxLines = 1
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
private fun LockModeStatusBar(
    lockedDestination: NavDestination?,
    currentDestination: NavDestination,
    unlockMethod: LockUnlockMethod,
    isHoldingLock: Boolean,
    holdProgress: Float,
    onOpenUnlock: () -> Unit
) {
    val isLocked = lockedDestination != null
    val remainingSec = ((1f - holdProgress) * 5f).toInt().coerceIn(0, 4) + 1
    // Subtle dark slate bar so it informs older kids cleanly without brightly drawing a toddler's eye
    val accentBg = Color(0xFF1E293B)
    val accentBar = if (isLocked) Color(0xFF94A3B8) else Color(0xFF38BDF8)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(accentBg)
            .then(if (isLocked) Modifier.clickable(onClick = onOpenUnlock) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = null,
                    tint = accentBar,
                    modifier = Modifier.size(14.dp)
                )
                val statusText = when {
                    isHoldingLock && !isLocked ->
                        "Hold Lock to lock ${currentDestination.displayLabel()}… ${remainingSec}s"
                    isLocked ->
                        "Locked (${lockedDestination.displayLabel()}) • ${unlockMethod.shortHint}"
                    else -> ""
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1
                )
            }
        }
        if (isHoldingLock && !isLocked) {
            LinearProgressIndicator(
                progress = { holdProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = accentBar,
                trackColor = Color.White.copy(alpha = 0.16f)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ZkylightNavRail(
    brandLogoIcon: BrandLogoIcon,
    showListsModule: Boolean,
    showDrawingModule: Boolean,
    showWeatherModule: Boolean,
    showSkiCamsModule: Boolean,
    currentDestination: NavDestination,
    lockedDestination: NavDestination?,
    lockHoldProgress: Float,
    isHoldingLock: Boolean,
    onSelect: (NavDestination) -> Unit,
    onTriggerSlideshow: () -> Unit,
    onLogoLongPress: () -> Unit,
    onLockHoldChanged: (holding: Boolean, progress: Float) -> Unit,
    onLockHoldCompleted: () -> Unit,
    onUnlockTap: () -> Unit,
    onLockShortTapHint: () -> Unit
) {
    val isLocked = lockedDestination != null
    fun tabEnabled(dest: NavDestination) = !isLocked || lockedDestination == dest

    Column(
        modifier = Modifier
            .width(72.dp)
            .fillMaxHeight()
            .background(ZkylightColors.NavRail)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Cute configurable Family Icon (long-press to change!)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ZkylightColors.Primary.copy(alpha = if (isLocked) 0.45f else 0.92f),
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .combinedClickable(
                        onClick = {},
                        onLongClick = onLogoLongPress
                    )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = brandLogoIcon.emoji,
                        fontSize = 23.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            NavRailButton(
                icon = Icons.Default.Dashboard,
                label = "Home",
                selected = currentDestination == NavDestination.DASHBOARD,
                enabled = tabEnabled(NavDestination.DASHBOARD),
                onClick = { onSelect(NavDestination.DASHBOARD) }
            )
            NavRailButton(
                icon = Icons.Default.CalendarMonth,
                label = "Calendar",
                selected = currentDestination == NavDestination.CALENDAR,
                enabled = tabEnabled(NavDestination.CALENDAR),
                onClick = { onSelect(NavDestination.CALENDAR) }
            )
            NavRailButton(
                icon = Icons.Default.EmojiEvents,
                label = "Chores",
                selected = currentDestination == NavDestination.CHORES,
                enabled = tabEnabled(NavDestination.CHORES),
                onClick = { onSelect(NavDestination.CHORES) }
            )
            if (showListsModule) {
                NavRailButton(
                    icon = Icons.Default.Checklist,
                    label = "Lists",
                    selected = currentDestination == NavDestination.LISTS,
                    enabled = tabEnabled(NavDestination.LISTS),
                    onClick = { onSelect(NavDestination.LISTS) }
                )
            }
            NavRailButton(
                icon = Icons.Default.PhotoLibrary,
                label = "Photos",
                selected = currentDestination == NavDestination.PHOTOS,
                enabled = tabEnabled(NavDestination.PHOTOS),
                onClick = { onSelect(NavDestination.PHOTOS) }
            )
            if (showDrawingModule) {
                NavRailButton(
                    icon = Icons.Default.Brush,
                    label = "Draw",
                    selected = currentDestination == NavDestination.DRAW,
                    enabled = tabEnabled(NavDestination.DRAW),
                    onClick = { onSelect(NavDestination.DRAW) }
                )
            }
            if (showWeatherModule) {
                NavRailButton(
                    icon = Icons.Default.WbSunny,
                    label = "Weather",
                    selected = currentDestination == NavDestination.WEATHER,
                    enabled = tabEnabled(NavDestination.WEATHER),
                    onClick = { onSelect(NavDestination.WEATHER) }
                )
            }
            if (showSkiCamsModule) {
                NavRailButton(
                    icon = Icons.Default.AcUnit,
                    label = "Ski Cams",
                    selected = currentDestination == NavDestination.SKI_CAMS,
                    enabled = tabEnabled(NavDestination.SKI_CAMS),
                    onClick = { onSelect(NavDestination.SKI_CAMS) }
                )
            }
            NavRailButton(
                icon = Icons.Default.Dns,
                label = "Services",
                selected = currentDestination == NavDestination.SERVICES,
                enabled = tabEnabled(NavDestination.SERVICES),
                onClick = { onSelect(NavDestination.SERVICES) }
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            LockNavRailButton(
                isLocked = isLocked,
                isHolding = isHoldingLock,
                holdProgress = lockHoldProgress,
                onHoldChanged = onLockHoldChanged,
                onHoldCompleted = onLockHoldCompleted,
                onUnlockTap = onUnlockTap,
                onShortTapHint = onLockShortTapHint
            )
            NavRailButton(
                icon = Icons.Default.Slideshow,
                label = "Frame",
                selected = false,
                enabled = !isLocked,
                highlightColor = ZkylightColors.AccentGold,
                onClick = onTriggerSlideshow
            )
            NavRailButton(
                icon = Icons.Default.Settings,
                label = "Settings",
                selected = currentDestination == NavDestination.SETTINGS,
                enabled = tabEnabled(NavDestination.SETTINGS),
                onClick = { onSelect(NavDestination.SETTINGS) }
            )
        }
    }
}

@Composable
private fun LockNavRailButton(
    isLocked: Boolean,
    isHolding: Boolean,
    holdProgress: Float,
    onHoldChanged: (Boolean, Float) -> Unit,
    onHoldCompleted: () -> Unit,
    onUnlockTap: () -> Unit,
    onShortTapHint: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val latestHoldChanged by rememberUpdatedState(onHoldChanged)
    val latestCompleted by rememberUpdatedState(onHoldCompleted)
    val latestUnlockTap by rememberUpdatedState(onUnlockTap)
    val latestShortHint by rememberUpdatedState(onShortTapHint)

    // Subtle, understated styling when locked so toddlers aren't drawn to it
    val bgColor = when {
        isLocked -> Color(0xFF334155)
        isHolding -> ZkylightColors.Primary.copy(alpha = 0.35f)
        else -> Color.White.copy(alpha = 0.06f)
    }
    val contentColor = when {
        isLocked -> Color(0xFFE2E8F0)
        isHolding -> Color.White
        else -> Color(0xFF94A3B8)
    }

    Column(
        modifier = Modifier
            .width(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(
                if (isLocked) {
                    // When locked: tap Unlock to open the visual unlock guide (Swipe Up + Hold 5s, etc.)
                    Modifier.clickable { latestUnlockTap() }
                } else {
                    // When unlocked: hold continuously for 5 seconds to engage Lock Mode
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var completed = false
                            val startMs = System.currentTimeMillis()
                            val timerJob = scope.launch {
                                while (true) {
                                    val elapsed = System.currentTimeMillis() - startMs
                                    val progress = (elapsed / 5_000f).coerceIn(0f, 1f)
                                    latestHoldChanged(true, progress)
                                    if (elapsed >= 5_000L) {
                                        completed = true
                                        latestHoldChanged(false, 0f)
                                        latestCompleted()
                                        break
                                    }
                                    delay(40L)
                                }
                            }
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.none { it.pressed }) break
                                }
                            } finally {
                                timerJob.cancel()
                                latestHoldChanged(false, 0f)
                                if (!completed) {
                                    latestShortHint()
                                }
                            }
                        }
                    }
                }
            )
            .padding(vertical = 7.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(26.dp)
        ) {
            if (!isLocked && isHolding) {
                CircularProgressIndicator(
                    progress = { holdProgress },
                    modifier = Modifier.size(26.dp),
                    color = Color(0xFFFBBF24),
                    trackColor = Color.White.copy(alpha = 0.25f),
                    strokeWidth = 2.5.dp
                )
            }
            Icon(
                imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = if (isLocked) "Unlock section" else "Lock section (hold 5s)",
                tint = contentColor,
                modifier = Modifier.size(if (!isLocked && isHolding) 16.dp else 20.dp)
            )
        }
        Text(
            text = if (isLocked) "Unlock" else "Lock 5s",
            fontSize = 9.sp,
            fontWeight = if (isLocked || isHolding) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun NavRailButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    highlightColor: Color? = null,
    onClick: () -> Unit
) {
    val bgColor = when {
        selected -> ZkylightColors.NavRailActive
        highlightColor != null -> highlightColor.copy(alpha = 0.18f)
        else -> Color.Transparent
    }
    val contentColor = when {
        selected -> Color.White
        highlightColor != null -> highlightColor
        else -> Color(0xFF94A3B8)
    }

    Column(
        modifier = Modifier
            .width(58.dp)
            .alpha(if (enabled) 1f else 0.25f)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 7.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Preview(
    name = "Zkylight Tablet Dashboard",
    widthDp = 1280,
    heightDp = 760
)
@Composable
private fun ZkylightDashboardPreview() {
    val sample = remember { SampleDataFactory.createInitialState() }
    ZkylightTheme {
        ZkylightAppContent(
            state = sample,
            bannerMessage = null,
            currentDestination = NavDestination.DASHBOARD,
            isParentUnlocked = false,
            onParentUnlocked = {},
            onParentLocked = {},
            isSlideshowActive = false,
            activeScreensaverMode = ScreensaverMode.PHOTO_SLIDESHOW,
            slideshowSessionId = 0,
            slideshowPhotos = sample.photos,
            slideshowStartPhotoId = null,
            onSlideshowBatchExhausted = {},
            cachedServicesWebView = null,
            onCacheServicesWebView = {},
            isNightModeVisible = false,
            lockedDestination = null,
            onToggleLockMode = {},
            onSelectBrandLogo = {},
            onShowHint = {},
            onAnyInteraction = {},
            onSelectDestination = {},
            onStartSlideshow = {},
            onStartPhotoSlideshowDirect = {},
            onStartFlipClock = {},
            onStopSlideshow = {},
            onWakeFromNight = {},
            onTestNightMode = {},
            onRefreshWeather = {},
            onToggleWeatherUnit = {},
            onSearchWeatherCities = { _, _ -> },
            onRefreshSkiCams = {},
            onSelectSkiCamsRefreshMinutes = {},
            onCalendarViewModeChange = {},
            onUpsertEvent = {},
            onDeleteEvent = {},
            onGrabChore = { _, _ -> },
            onReleaseChore = {},
            onCompleteChore = { _, _ -> },
            onAddChore = { _, _, _, _ -> },
            onDeleteChore = {},
            onResetCompletedChores = {},
            onAdjustStars = { _, _ -> },
            onRedeemStars = { _, _, _ -> },
            onToggleKeepItem = { _, _ -> },
            onAddKeepItem = { _, _ -> },
            onDeleteKeepItem = { _, _ -> },
            onCreateKeepList = { _, _ -> },
            onTogglePinKeepList = {},
            onDeleteKeepList = {},
            onSyncKeepNow = {},
            onSelectAlbum = {},
            onToggleIncludeSelectedAlbum = {},
            onToggleIncludeOnThisDay = {},
            onToggleIncludeVideos = {},
            onToggleMuteVideos = {},
            onToggleRandomLibrary = {},
            onToggleOnlyIdentifiedFaces = {},
            onTogglePersonSelected = {},
            onClearSelectedPeople = {},
            onSelectRandomCount = {},
            onSelectFitMode = {},
            onSelectWidgetStyle = {},
            onSelectScreensaverMode = {},
            onSelectFlipClockStyle = {},
            onToggleFlipClock24Hour = {},
            onToggleFlipClockSeconds = {},
            onSyncImmichNow = {},
            onSaveDrawing = { _, _, _, _ -> },
            onDeleteDrawing = {},
            onSaveSettings = {},
            onUpsertMember = {},
            onDeleteMember = {},
            onConnectGoogleBrowser = { _, _, _, _ -> },
            onConnectGoogleRefreshToken = { _, _, _, _ -> },
            onRemoveGoogleAccount = {},
            onRefreshGoogleCalendars = {},
            onSyncCalendarsNow = {},
            onClearSampleEvents = {},
            onDetectTelegramChatId = { _, _ -> },
            onSendTestTelegram = { _, _, _ -> },
            onPollTelegramNow = { _, _, _ -> },
            onClearTelegramWebhook = { _, _ -> },
            onTestAndSyncKeepBridge = { _, _, _ -> },
            onTestAndSyncImmich = { _, _, _ -> },
            onAddExternalPhotoAlbum = { _, _, _, _ -> },
            onTestAndSyncExternalPhotoSource = { _, _ -> },
            onTestAndSyncMedia = { _, _, _, _, _ -> },
            onRefreshServices = {},
            onRefreshMedia = {},
            onResetDemoData = {}
        )
    }
}
