package com.apex.app

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import com.apex.app.features.home.personalHomeStore
import com.apex.app.features.home.stableKey
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.apex.app.core.ui.LocalPosterClickAnchor
import com.apex.app.core.ui.LocalVerticalBarPadding
import com.apex.app.core.ui.collectMappedAsState
import com.apex.app.features.usenet.UsenetRepository
import com.apex.app.navigation.PosterNavigationState
import com.apex.app.navigation.posterNavigationEntry
import com.apex.app.core.auth.AuthRepository
import com.apex.app.core.auth.AuthState
import com.apex.app.core.auth.DeviceSessionRegistration
import com.apex.app.core.build.AppFeaturePolicy
import com.apex.app.core.deeplink.AppDeepLink
import com.apex.app.core.deeplink.AppDeepLinkRepository
import com.apex.app.core.format.formatReleaseDateForDisplay
import com.apex.app.core.network.NetworkCondition
import com.apex.app.core.network.NetworkStatusRepository
import com.apex.app.core.sync.AppForegroundMonitor
import com.apex.app.core.sync.AppVisibility
import com.apex.app.core.sync.ProfileSettingsSync
import com.apex.app.core.sync.SyncManager
import com.apex.app.core.ui.DisintegrationRequestController
import com.apex.app.core.ui.NativeTabBridge
import com.apex.app.core.ui.ApexCardDepthSurface
import com.apex.app.core.ui.ApexContinueWatchingActionSheet
import com.apex.app.core.ui.ApexFloatingPrompt
import com.apex.app.core.ui.ApexPosterZoomActionOverlay
import com.apex.app.core.ui.ApexStatusModal
import com.apex.app.core.ui.ApexToastController
import com.apex.app.core.ui.ApexToastHost
import com.apex.app.core.ui.PosterZoomAnchor
import com.apex.app.core.ui.PosterZoomAnchorHolder
import com.apex.app.core.ui.PosterZoomOverlayAction
import com.apex.app.core.ui.PosterZoomOverlayExitAnimation
import com.apex.app.core.ui.TrackingListPickerDialog
import com.apex.app.core.ui.isLiquidGlassNativeTabBarSupported
import com.apex.app.core.ui.localizedContinueWatchingSubtitle
import com.apex.app.core.ui.rememberContinueWatchingTitle
import com.apex.app.core.ui.apex
import com.apex.app.core.ui.platformExitApp
import com.apex.app.features.addons.AddAddonResult
import com.apex.app.features.addons.AddonRepository
import com.apex.app.features.addons.enabledAddons
import com.apex.app.features.addons.isWaitingForFirstEnabledManifest
import com.apex.app.features.catalog.CatalogTarget
import com.apex.app.features.cloud.CloudLibraryContentType
import com.apex.app.features.cloud.CloudLibraryFile
import com.apex.app.features.cloud.CloudLibraryItem
import com.apex.app.features.cloud.CloudLibraryPlaybackResult
import com.apex.app.features.cloud.CloudLibraryPlaybackTargetLookupResult
import com.apex.app.features.cloud.CloudLibraryRepository
import com.apex.app.features.cloud.cloudLibraryDisplayArtworkUrl
import com.apex.app.features.cloud.playbackVideoId
import com.apex.app.features.cloud.providerPosterUrl
import com.apex.app.features.collection.CollectionRepository
import com.apex.app.features.collection.CollectionSyncService
import com.apex.app.features.details.MetaDetailsRepository
import com.apex.app.features.details.MetaScreenSettingsRepository
import com.apex.app.features.downloads.DownloadItem
import com.apex.app.features.downloads.DownloadSubtitles
import com.apex.app.features.downloads.DownloadsRepository
import com.apex.app.features.home.HomeCatalogSection
import com.apex.app.features.home.isRecommendation
import com.apex.app.features.home.HomeCatalogSettingsRepository
import com.apex.app.features.home.HomeRepository
import com.apex.app.features.home.buildAddonCatalogRefreshSignature
import com.apex.app.features.home.buildHomeCatalogDefinitions
import com.apex.app.features.home.opensDetails
import com.apex.app.features.home.components.shouldBlurContinueWatchingArtwork
import com.apex.app.features.library.LibraryItem
import com.apex.app.features.library.LibraryRepository
import com.apex.app.features.library.LibrarySection
import com.apex.app.features.library.rememberLibrarySectionTitleResolver
import com.apex.app.features.library.LibrarySortOption
import com.apex.app.features.library.LibrarySourceMode
import com.apex.app.features.library.PendingTrackingMembershipRemoval
import com.apex.app.features.library.TrackingMembershipRemovalConfirmationHost
import com.apex.app.features.library.executeTrackingMembershipOperation
import com.apex.app.features.library.librarySectionItemKey
import com.apex.app.features.library.showTrackingMembershipRewriteFeedback
import com.apex.app.features.library.toLibraryItem
import com.apex.app.features.library.toMetaPreview
import com.apex.app.features.membership.MemberAccessRepository
import com.apex.app.features.notifications.EpisodeReleaseNotificationsRepository
import com.apex.app.features.p2p.P2pSettingsRepository
import com.apex.app.features.usenet.UsenetPlayback
import com.apex.app.features.party.PartyEvent
import com.apex.app.features.party.PartyMedia
import com.apex.app.features.party.PartyRepository
import com.apex.app.features.party.PartyScreen
import com.apex.app.features.party.PartySync
import com.apex.app.features.party.message
import com.apex.app.features.player.ExternalPlayerIntentResult
import com.apex.app.features.player.externalPlaybackSession
import com.apex.app.features.player.infusePlaybackCallbacks
import com.apex.app.features.player.recordExternalPlaybackProgress
import com.apex.app.features.player.ExternalPlayerPlatform
import com.apex.app.features.player.PlayerLaunch
import com.apex.app.features.player.PlayerLaunchStore
import com.apex.app.features.player.PlayerSettingsRepository
import com.apex.app.features.player.SubtitleLanguageOption
import com.apex.app.features.player.prepareExternalPlayerLaunch
import com.apex.app.features.player.LockPlayerToLandscape
import com.apex.app.features.player.HidePlayerSystemBars
import com.apex.app.features.player.rememberExternalPlayerLauncher
import com.apex.app.features.profiles.ProfileRepository
import com.apex.app.features.settings.AccountSettingsScreen
import com.apex.app.features.search.rememberDockSearchState
import com.apex.app.features.settings.AddonsSettingsScreen
import com.apex.app.features.settings.ContinueWatchingSettingsScreen
import com.apex.app.features.settings.HomescreenSettingsScreen
import com.apex.app.features.settings.LicensesAttributionsSettingsScreen
import com.apex.app.features.settings.MetaScreenSettingsScreen
import com.apex.app.features.settings.PluginsSettingsScreen
import com.apex.app.features.settings.SupportersContributorsSettingsScreen
import com.apex.app.features.settings.ThemeSettingsRepository
import com.apex.app.features.streams.BingeGroupCacheRepository
import com.apex.app.features.streams.StreamAutoPlayPolicy
import com.apex.app.features.streams.StreamLaunch
import com.apex.app.features.streams.PlaybackAvailability
import com.apex.app.features.streams.rememberPlaybackAvailability
import com.apex.app.features.streams.StreamLaunchStore
import com.apex.app.features.streams.StreamsRepository
import com.apex.app.features.tracking.TrackingLibraryTab
import com.apex.app.features.tracking.TrackingMembershipApplyResult
import com.apex.app.features.tracking.TrackingProviderId
import com.apex.app.features.tracking.toggleTrackingLibraryMembership
import com.apex.app.features.updater.AppUpdaterHost
import com.apex.app.features.updater.AppUpdaterPlatform
import com.apex.app.features.updater.rememberAppUpdaterController
import com.apex.app.features.watched.WatchedRepository
import com.apex.app.features.watching.application.WatchingActions
import com.apex.app.features.watching.application.WatchingState
import com.apex.app.features.watching.application.canMarkWatched
import com.apex.app.features.watchprogress.ContinueWatchingItem
import com.apex.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.apex.app.features.watchprogress.ResumePromptRepository
import com.apex.app.features.watchprogress.WatchProgressRepository
import com.apex.app.features.watchprogress.WatchProgressSourceCoordinator
import com.apex.app.features.watchprogress.continueWatchingItemKey
import com.apex.app.features.watchprogress.nextUpDismissKey
import com.apex.app.features.watchprogress.toContinueWatchingItem
import com.apex.app.navigation.*
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.apex.app.features.servers.ServerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import apex.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import com.apex.app.core.ui.AppPresenceState
import com.apex.app.core.ui.PresenceSnapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import com.apex.app.features.player.dispatchNavigationBack
import com.apex.app.core.ui.PlatformEscapeShortcut
import com.apex.app.controller.ControllerFocusEngine
import com.apex.app.controller.ControllerMainOverlay
import com.apex.app.controller.ControllerNavigationHost

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalComposeUiApi::class)
@Composable
internal fun MainAppContent(
    initialTab: AppScreenTab = AppScreenTab.Home,
    initialRoute: AppRoute = TabsRoute,
    useNativeNavigation: Boolean = false,
    useNativeTabBar: Boolean = false,
    useTabletFloatingTabBar: Boolean = false,
    ownsAppRuntime: Boolean = true,
    onNavigate: ((AppRoute, launchSingleTop: Boolean) -> Unit)? = null,
    onGoBack: (() -> Unit)? = null,
    onReplace: ((AppRoute) -> Unit)? = null,
    onActivate: ((AppScreenTab) -> Unit)? = null,
    onTabTitles: ((home: String, search: String, library: String, profile: String, switchProfile: String, addProfile: String) -> Unit)? = null,
    appGateController: AppGateController? = null,
    onRootContentReady: ((Boolean) -> Unit)? = null,
    onSwitchProfile: () -> Unit = {},
) {
        val navBackStack = rememberNavBackStack(navigationSavedStateConfiguration, initialRoute)
        val posterNavigation = remember { PosterNavigationState() }
        val posterTransitionEnabled by remember {
            MetaScreenSettingsRepository.ensureLoaded()
            MetaScreenSettingsRepository.uiState
        }.collectMappedAsState { it.posterTransitionEnabled }
        val posterNavigationEnabled = supportsPosterNavigationMotion &&
            posterTransitionEnabled && !LocalApexVisuals.current.reduceMotion && onNavigate == null
        val routeDisposalDecorator = remember {
            RouteDisposalNavEntryDecorator<NavKey> { key ->
                if (key is AppRoute) disposeRoute(key)
            }
        }
        val navController = remember(navBackStack, onNavigate, onGoBack, onReplace, posterNavigationEnabled) {
            ApexNavigator(
                backStack = navBackStack,
                onExternalNavigate = onNavigate,
                onExternalBack = onGoBack,
                onExternalReplace = onReplace,
                onLocalNavigate = if (posterNavigationEnabled) posterNavigation::navigate else null,
                onLocalPop = if (posterNavigationEnabled) posterNavigation::clear else null,
            )
        }
        val appUpdaterController = rememberAppUpdaterController()
        val hapticFeedback = LocalHapticFeedback.current
        val focusManager = LocalFocusManager.current
        val uriHandler = LocalUriHandler.current
        val coroutineScope = rememberCoroutineScope()
        val htpcOnly = LocalDesktopTvMode.current?.enabled == true
        var selectedTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }
        var htpcTab by rememberSaveable(initialTab) {
            mutableStateOf(when (initialTab) {
                AppScreenTab.Library -> HtpcTab.Library
                AppScreenTab.Search -> HtpcTab.Search
                else -> HtpcTab.Home
            })
        }
        var htpcDirection by remember { mutableStateOf(1) }
        var searchFocusRequestCount by remember { mutableStateOf(0) }
        val homeScrollToTopRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
        val searchScrollToTopRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
        val searchListState = rememberLazyListState()
        val libraryScrollToTopRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
        val settingsRootActionRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }

        LaunchedEffect(ownsAppRuntime) {
            if (!ownsAppRuntime) return@LaunchedEffect
            warmProfileBoundRepositories()
        }
        val currentRoute = navBackStack.lastOrNull() as? AppRoute
        var registeredPlayerSystemBack by remember {
            mutableStateOf<Pair<PlayerRoute, () -> Unit>?>(null)
        }
        LaunchedEffect(currentRoute, posterNavigationEnabled) {
            val request = posterNavigation.active
            if (!posterNavigationEnabled || (request != null && currentRoute != request.to)) posterNavigation.clear()
        }
        LaunchedEffect(posterNavigation.active?.to) {
            posterNavigation.active?.to?.let { route ->
                MetaDetailsRepository.load(route.type, route.id)
            }
        }
        DisposableEffect(posterNavigation) {
            onDispose { posterNavigation.clear() }
        }
        val liquidGlassNativeTabBarEnabled by remember {
            ThemeSettingsRepository.liquidGlassNativeTabBarEnabled
        }.collectAsStateWithLifecycle()
        val desktopNavigationLayout by remember {
            ThemeSettingsRepository.desktopNavigationLayout
        }.collectAsStateWithLifecycle()
        val liquidGlassNativeTabBarSupported = remember { isLiquidGlassNativeTabBarSupported() }
        var showExitConfirmation by rememberSaveable { mutableStateOf(false) }
        var selectedPosterActionTarget by remember { mutableStateOf<PosterActionTarget?>(null) }
        var selectedPosterAnchor by remember { mutableStateOf<PosterZoomAnchor?>(null) }
        val posterOverlayHazeState = rememberHazeState()
        val dockHaze = rememberHazeState()
        val controllerActive by com.apex.app.controller.ControllerManager.isControllerActive.collectAsStateWithLifecycle()
        var selectedContinueWatchingForActions by remember { mutableStateOf<ContinueWatchingItem?>(null) }
        var selectedContinueWatchingZoomAnchor by remember { mutableStateOf<PosterZoomAnchor?>(null) }
        val libraryDisintegrationRequests = remember { DisintegrationRequestController<String>() }
        val continueWatchingDisintegrationRequests = remember { DisintegrationRequestController<String>() }
        var requestedSettingsPageName by rememberSaveable { mutableStateOf<String?>(null) }
        var showLibraryListPicker by remember { mutableStateOf(false) }
        var pickerItem by remember { mutableStateOf<LibraryItem?>(null) }
        var pickerTitle by remember { mutableStateOf("") }
        var pickerTabs by remember { mutableStateOf<List<TrackingLibraryTab>>(emptyList()) }
        var pickerMembership by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
        var pickerPending by remember { mutableStateOf(false) }
        var pickerError by remember { mutableStateOf<String?>(null) }
        var pendingTrackingRemoval by remember { mutableStateOf<PendingTrackingMembershipRemoval?>(null) }
        val trackingListsUpdateFailedMessage = stringResource(Res.string.tracking_lists_update_failed)
        remember { AddonRepository.initialize() }
        val librarySourceMode by remember {
            LibraryRepository.ensureLoaded()
            LibraryRepository.uiState
        }.collectMappedAsState { it.sourceMode }
        val authState by AuthRepository.state.collectAsStateWithLifecycle()
        val openPosterActions: (PosterActionTarget) -> Unit = { target ->
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            focusManager.clearFocus(force = true)
            selectedPosterAnchor = PosterZoomAnchorHolder.consume()
            coroutineScope.launch {
                withFrameNanos { }
                selectedPosterActionTarget = target
            }
        }
        val activeProfileIndex by ProfileRepository.state.collectMappedAsState { it.activeProfile?.profileIndex }
        val dockSearch = rememberDockSearchState(activeProfileIndex)
        val socialAccount by com.apex.app.features.trakt.TraktAuthRepository.uiState.collectMappedAsState {
            it.username to it.mode
        }
        val profileSession = key(activeProfileIndex, socialAccount) {
            val sessionScope = rememberCoroutineScope()
            remember { OwnProfileSession(activeProfileIndex, socialAccount.first, sessionScope) }
        }
        if (htpcOnly && SocialSync.configured) {
            val profileId = activeProfileIndex
            val trakt by com.apex.app.features.trakt.TraktAuthRepository.uiState.collectAsStateWithLifecycle()
            val username = trakt.username
            LaunchedEffect(profileId, username, trakt.mode) {
                if (profileId != null && !username.isNullOrBlank() &&
                    trakt.mode == com.apex.app.features.trakt.TraktConnectionMode.CONNECTED
                ) {
                    SocialProfileAvatars.refresh(profileId, username)
                }
            }
            LaunchedEffect(profileId, username, trakt.mode, currentRoute is PlayerRoute,
                htpcTab == HtpcTab.Achievements, htpcTab == HtpcTab.Profile) {
                if (profileId != null && !username.isNullOrBlank() && currentRoute !is PlayerRoute &&
                    trakt.mode == com.apex.app.features.trakt.TraktConnectionMode.CONNECTED
                ) {
                    while (true) {
                        VerifiedCinemaRepository.refresh(profileId, username)
                        delay(5 * 60_000L)
                    }
                }
            }
        }
    val playerSettingsUiState by remember {
        PlayerSettingsRepository.ensureLoaded()
        PlayerSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val streamAutoPlayEnabled by PlayerSettingsRepository.uiState.collectMappedAsState(
        StreamAutoPlayPolicy::isEffectivelyEnabled,
    )
    val sharedOpening = remember(currentRoute is StreamRoute || currentRoute is PlayerRoute) {
        if (isWindows && (currentRoute is StreamRoute || currentRoute is PlayerRoute)) SharedPlaybackOpening() else null
    }
    var visiblePlayerEntries by remember { mutableIntStateOf(0) }
    val blurHints = htpcOnly && controllerActive && currentRoute !is PlayerRoute && !LocalApexVisuals.current.solidDock
    var streamOpeningVisible by remember(currentRoute) { mutableStateOf(false) }
    var streamLandscapeLoadingVisible by remember(currentRoute) { mutableStateOf(false) }
    if (currentRoute is PlayerRoute || visiblePlayerEntries > 0 || streamLandscapeLoadingVisible) {
        LockPlayerToLandscape()
        HidePlayerSystemBars()
    }
    val p2pSettingsUiState by remember {
        P2pSettingsRepository.ensureLoaded()
        P2pSettingsRepository.uiState
    }.collectAsStateWithLifecycle()
    val watchedUiState by remember {
        WatchedRepository.ensureLoaded()
        WatchedRepository.uiState
    }.collectAsStateWithLifecycle()
    val fullyWatchedSeriesKeys by WatchedRepository.fullyWatchedSeriesKeys.collectAsStateWithLifecycle()
    val completedDownloads by remember {
        DownloadsRepository.ensureLoaded()
        DownloadsRepository.uiState
    }.collectMappedAsState { it.completedItems }
    val networkCondition by NetworkStatusRepository.uiState.collectMappedAsState { it.condition }
    val playbackAvailability = rememberPlaybackAvailability()
    val playbackUnavailableMessage = stringResource(Res.string.playback_unavailable_message)
    val downloadedProviderLabel = stringResource(Res.string.provider_downloaded)
    val externalPlayerNotConfiguredText = stringResource(Res.string.external_player_not_configured)
    val externalPlayerUnavailableText = stringResource(Res.string.external_player_unavailable)
    val externalPlayerFailedText = stringResource(Res.string.external_player_failed)
    val failedOpenBrowserText = stringResource(Res.string.settings_trakt_failed_open_browser)
    val cloudLibraryPlayFailedText = stringResource(Res.string.cloud_library_play_failed)
    val cloudLibraryPlayDisabledText = stringResource(Res.string.cloud_library_play_disabled)
    val cloudLibraryPlayNotConnectedText = stringResource(Res.string.cloud_library_play_not_connected)
    val nativeTabHomeTitle = stringResource(Res.string.compose_nav_home)
    val nativeTabSearchTitle = stringResource(Res.string.compose_nav_search)
    val nativeTabLibraryTitle = stringResource(Res.string.compose_nav_library)
    val nativeTabProfileTitle = stringResource(Res.string.compose_nav_profile)
    val nativeSwitchProfileTitle = stringResource(Res.string.compose_settings_root_switch_profile_title)
    val nativeAddProfileTitle = stringResource(Res.string.compose_profile_add_profile)
    val homescreenSettingsTitle = stringResource(Res.string.compose_settings_page_homescreen)
    val metaScreenSettingsTitle = stringResource(Res.string.compose_settings_page_meta_screen)
    val continueWatchingSettingsTitle = stringResource(Res.string.compose_settings_page_continue_watching)
    val debridSettingsTitle = stringResource(Res.string.compose_settings_page_debrid)
    val downloadsTitle = stringResource(Res.string.compose_settings_root_downloads_title)
    val addonsSettingsTitle = stringResource(Res.string.compose_settings_page_addons)
    val pluginsSettingsTitle = stringResource(Res.string.compose_settings_page_plugins)
    val accountSettingsTitle = stringResource(Res.string.compose_settings_page_account)
    val supportersSettingsTitle = stringResource(Res.string.compose_settings_page_supporters_contributors)
    val licensesSettingsTitle = stringResource(Res.string.compose_settings_page_licenses_attributions)
    val collectionsTitle = stringResource(Res.string.collections_header)
    val newCollectionTitle = stringResource(Res.string.collections_new)
    val detailsFallbackTitle = stringResource(Res.string.meta_section_details_title)
    val watchPartyTitle = stringResource(Res.string.party_title)
    val isRemoteLibrarySource = librarySourceMode != LibrarySourceMode.LOCAL
    val appContentGeneration = if (ownsAppRuntime && appGateController != null) {
        val generation by appGateController.contentGeneration.collectAsStateWithLifecycle()
        generation
    } else {
        0
    }
    var initialHomeReady by rememberSaveable(ownsAppRuntime, appContentGeneration) {
        mutableStateOf(!ownsAppRuntime)
    }
    var offlineLaunchRouteHandled by rememberSaveable { mutableStateOf(false) }
    var networkToastBaselineReady by rememberSaveable { mutableStateOf(false) }
    var lastNetworkToastCondition by rememberSaveable { mutableStateOf(NetworkCondition.Unknown.name) }
    var watchSourceReconnectPending by remember { mutableStateOf(false) }
    val serversRevision by remember {
        ServerRepository.ensureLoaded()
        ServerRepository.uiState
    }.collectMappedAsState { it.revision }

    LaunchedEffect(appContentGeneration, serversRevision) {
        if (!ownsAppRuntime) return@LaunchedEffect
        AddonRepository.uiState
            .map { state -> buildAddonCatalogRefreshSignature(state.addons) }
            .distinctUntilChanged()
            .collectLatest {
                val enabledAddons = AddonRepository.uiState.value.addons.enabledAddons()
                if (enabledAddons.isWaitingForFirstEnabledManifest()) return@collectLatest
                val definitions = withContext(Dispatchers.Default) {
                    buildHomeCatalogDefinitions(enabledAddons)
                }
                HomeCatalogSettingsRepository.syncCatalogs(enabledAddons, definitions)
                HomeRepository.refresh(enabledAddons, definitions = definitions)
            }
    }

    fun activateTab(tab: AppScreenTab) {
        if (htpcOnly) {
            when (tab) {
                AppScreenTab.Home -> htpcTab = HtpcTab.Home
                AppScreenTab.Library -> htpcTab = HtpcTab.Library
                AppScreenTab.Search -> htpcTab = HtpcTab.Search
                else -> Unit
            }
        }
        if (useNativeNavigation && onActivate != null) {
            onActivate(tab)
        } else {
            selectedTab = tab
        }
    }

    fun handleRootTabClick(tab: AppScreenTab) {
        if (selectedTab != tab) {
            activateTab(tab)
            return
        }

        when (tab) {
            AppScreenTab.Home -> homeScrollToTopRequests.tryEmit(Unit)
            AppScreenTab.Search -> {
                searchFocusRequestCount++
                searchScrollToTopRequests.tryEmit(Unit)
            }
            AppScreenTab.Library -> libraryScrollToTopRequests.tryEmit(Unit)
            AppScreenTab.Settings -> settingsRootActionRequests.tryEmit(Unit)
        }
    }

    LaunchedEffect(
        liquidGlassNativeTabBarSupported,
        liquidGlassNativeTabBarEnabled,
        useNativeNavigation,
        onActivate,
        initialTab,
        currentRoute,
    ) {
        NativeTabBridge.requestedTabs.collectLatest { requestedTab ->
            val requestedAppTab = requestedTab.toAppScreenTab()
            if (
                useNativeNavigation &&
                currentRoute is TabsRoute &&
                requestedAppTab == selectedTab
            ) {
                handleRootTabClick(requestedAppTab)
            } else if (
                !useNativeNavigation &&
                liquidGlassNativeTabBarSupported &&
                liquidGlassNativeTabBarEnabled
            ) {
                handleRootTabClick(requestedAppTab)
            }
        }
    }

    LaunchedEffect(
        nativeTabHomeTitle,
        nativeTabSearchTitle,
        nativeTabLibraryTitle,
        nativeTabProfileTitle,
        nativeSwitchProfileTitle,
        nativeAddProfileTitle,
        onTabTitles,
    ) {
        NativeTabBridge.publishTabTitles(
            home = nativeTabHomeTitle,
            search = nativeTabSearchTitle,
            library = nativeTabLibraryTitle,
            profile = nativeTabProfileTitle,
        )
        onTabTitles?.invoke(
            nativeTabHomeTitle,
            nativeTabSearchTitle,
            nativeTabLibraryTitle,
            nativeTabProfileTitle,
            nativeSwitchProfileTitle,
            nativeAddProfileTitle,
        )
    }

    LaunchedEffect(initialTab) {
        snapshotFlow { selectedTab }.collectLatest { tab ->
            NativeTabBridge.publishSelectedTab(tab.toNativeNavigationTab())
            if (tab != AppScreenTab.Search && !htpcOnly) {
                searchFocusRequestCount = 0
            }
        }
    }

    LaunchedEffect(selectedTab, navBackStack.lastOrNull()) {
        val topRoute = navBackStack.lastOrNull()
        if (topRoute is PlayerRoute) return@LaunchedEffect
        val detailTitle = (topRoute as? DetailRoute)?.title
        AppPresenceState.publish(
            if (topRoute is DetailRoute && !detailTitle.isNullOrBlank()) {
                PresenceSnapshot.Details(detailTitle, com.apex.app.core.ui.PresenceMedia(topRoute.id, topRoute.type))
            } else {
                PresenceSnapshot.Tab(selectedTab)
            },
        )
    }

    var profileSwitchLoading by remember { mutableStateOf(false) }

    val rootContentReady = !ownsAppRuntime || (initialHomeReady && !profileSwitchLoading)

    LaunchedEffect(
        rootContentReady,
        ownsAppRuntime,
        onRootContentReady,
    ) {
        if (ownsAppRuntime) {
            onRootContentReady?.invoke(rootContentReady)
        }
    }

    LaunchedEffect(
        currentRoute,
        liquidGlassNativeTabBarSupported,
        liquidGlassNativeTabBarEnabled,
        initialHomeReady,
        profileSwitchLoading,
        useNativeNavigation,
    ) {
        val visible = !useNativeNavigation &&
            liquidGlassNativeTabBarSupported &&
            liquidGlassNativeTabBarEnabled &&
            initialHomeReady &&
            !profileSwitchLoading &&
            currentRoute is TabsRoute
        NativeTabBridge.publishTabBarVisible(visible)
    }

    DisposableEffect(Unit) {
        onDispose {
            NativeTabBridge.publishTabBarVisible(false)
        }
    }

    LaunchedEffect(appContentGeneration) {
        if (!ownsAppRuntime) return@LaunchedEffect
        NetworkStatusRepository.ensureStarted()
        EpisodeReleaseNotificationsRepository.refreshAsync()
        kotlinx.coroutines.delay(5_000)
        initialHomeReady = true
    }

    LaunchedEffect(networkCondition) {
        if (!ownsAppRuntime) return@LaunchedEffect
        val condition = networkCondition
        if (!networkToastBaselineReady) {
            networkToastBaselineReady = true
            lastNetworkToastCondition = condition.name
            return@LaunchedEffect
        }

        val previousConditionName = lastNetworkToastCondition
        if (previousConditionName == condition.name) return@LaunchedEffect

        when (condition) {
            NetworkCondition.NoInternet -> {
                ApexToastController.show(getString(Res.string.network_no_internet_connection))
            }

            NetworkCondition.ServersUnreachable -> {
                ApexToastController.show(getString(Res.string.network_cannot_reach_servers))
            }

            NetworkCondition.Online -> {
                if (
                    previousConditionName == NetworkCondition.NoInternet.name ||
                    previousConditionName == NetworkCondition.ServersUnreachable.name
                ) {
                    MemberAccessRepository.refresh()
                    ApexToastController.show(getString(Res.string.network_back_online))
                }
            }

            NetworkCondition.Unknown,
            NetworkCondition.Checking,
            -> Unit
        }

        lastNetworkToastCondition = condition.name
    }

    LaunchedEffect(
        networkCondition,
        (authState as? AuthState.Authenticated)?.userId,
        activeProfileIndex,
    ) {
        if (!ownsAppRuntime) return@LaunchedEffect
        when (networkCondition) {
            NetworkCondition.NoInternet,
            NetworkCondition.ServersUnreachable,
            -> watchSourceReconnectPending = true

            NetworkCondition.Online -> {
                if (!watchSourceReconnectPending) return@LaunchedEffect

                val profileId = activeProfileIndex
                    ?: ProfileRepository.activeProfileId
                val authenticatedState = authState as? AuthState.Authenticated
                if (authenticatedState != null && !authenticatedState.isAnonymous) {
                    SyncManager.requestForegroundPull(profileId = profileId)
                    watchSourceReconnectPending = false
                } else {
                    val result = WatchProgressSourceCoordinator.refreshActiveSource(
                        profileId = profileId,
                        force = true,
                    )
                    if (result.succeeded) {
                        watchSourceReconnectPending = false
                    }
                }
            }

            NetworkCondition.Unknown,
            NetworkCondition.Checking,
            -> Unit
        }
    }

    LaunchedEffect(
        initialHomeReady,
        offlineLaunchRouteHandled,
        networkCondition,
        completedDownloads,
    ) {
        if (!ownsAppRuntime) return@LaunchedEffect
        if (!initialHomeReady || offlineLaunchRouteHandled) return@LaunchedEffect

        when (networkCondition) {
            NetworkCondition.Unknown,
            NetworkCondition.Checking,
            -> return@LaunchedEffect

            NetworkCondition.Online -> {
                offlineLaunchRouteHandled = true
            }

            NetworkCondition.NoInternet,
            NetworkCondition.ServersUnreachable,
            -> {
                offlineLaunchRouteHandled = true
                if (!AppFeaturePolicy.downloadsEnabled) return@LaunchedEffect
                val hasPlayableDownload = completedDownloads.any {
                    DownloadsRepository.playableLocalFileUri(it) != null
                }
                if (hasPlayableDownload) {
                    activateTab(AppScreenTab.Library)
                    navController.navigate(DownloadsRoute(downloadsTitle)) {
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    LaunchedEffect(authState, activeProfileIndex) {
        if (!ownsAppRuntime) return@LaunchedEffect
        val authenticatedState = authState as? AuthState.Authenticated
        val activeProfileId = activeProfileIndex
        val syncProfileId = activeProfileId?.takeIf {
            authenticatedState != null && !authenticatedState.isAnonymous
        }
        if (syncProfileId != null) {
            withContext(Dispatchers.Default) {
                SyncManager.pullAllForProfile(syncProfileId)
            }
        }
        try {
            AppForegroundMonitor.events().collect { visibility ->
                when (visibility) {
                    AppVisibility.Foreground -> {
                        UsenetRepository.onAppForegrounded()
                        NetworkStatusRepository.requestForegroundRefresh()
                        DeviceSessionRegistration.registerIfAuthenticated()
                        MemberAccessRepository.refreshIfStale()
                        if (syncProfileId != null) {
                            SyncManager.startPeriodicNuvioSyncPull(syncProfileId)
                            SyncManager.requestForegroundPull(syncProfileId)
                        } else {
                            SyncManager.stopPeriodicNuvioSyncPull()
                        }
                    }
                    AppVisibility.Background -> {
                        // The engine stops unless a session plays; a player in the background keeps it.
                        UsenetRepository.onAppBackgrounded()
                        SyncManager.stopPeriodicNuvioSyncPull()
                    }
                }
            }
        } finally {
            SyncManager.stopPeriodicNuvioSyncPull()
        }
    }
    var resumePromptItem by remember { mutableStateOf<ContinueWatchingItem?>(null) }
    var lastExternalPlayerLaunch by remember { mutableStateOf<PlayerLaunch?>(null) }
    val activePlaybackProfileId = activeProfileIndex ?: ProfileRepository.activeProfileId
    val launchExternalPlayer = rememberExternalPlayerLauncher { result ->
        // Back from the external player: nothing plays its Usenet session any more.
        UsenetPlayback.release(lastExternalPlayerLaunch?.sourceUrl)
        if (result != null) {
            val fallbackSession = lastExternalPlayerLaunch?.externalPlaybackSession()
            coroutineScope.launch {
                recordExternalPlaybackProgress(result, fallbackSession)
                result.callbackId?.let(infusePlaybackCallbacks::consume)
            }
        }
    }
    val continueWatchingPreferencesUiState by remember {
        ContinueWatchingPreferencesRepository.ensureLoaded()
        ContinueWatchingPreferencesRepository.uiState
    }.collectAsStateWithLifecycle()
    val showResumePromptOnLaunch by ContinueWatchingPreferencesRepository.uiState.collectMappedAsState {
        it.showResumePromptOnLaunch
    }
    val supportsLaunchResumePrompt = LocalDesktopTvMode.current == null

    LaunchedEffect(
        initialHomeReady,
        profileSwitchLoading,
        activeProfileIndex,
        showResumePromptOnLaunch,
        supportsLaunchResumePrompt,
    ) {
        if (!ownsAppRuntime || !supportsLaunchResumePrompt) return@LaunchedEffect
        if (!initialHomeReady || profileSwitchLoading) return@LaunchedEffect
        if (resumePromptItem != null) return@LaunchedEffect
        if (currentRoute is StreamRoute || currentRoute is PlayerRoute || currentRoute is PartyRoute) return@LaunchedEffect
        if (showResumePromptOnLaunch) {
            resumePromptItem = ResumePromptRepository.consumeResumePrompt()
        }
    }

    LaunchedEffect(currentRoute) {
        val inPlaybackFlow = currentRoute is StreamRoute || currentRoute is PlayerRoute || currentRoute is PartyRoute
        if (inPlaybackFlow) {
            resumePromptItem = null
        }
    }

        LaunchedEffect(navController) {
            if (!ownsAppRuntime) return@LaunchedEffect
            AppDeepLinkRepository.pendingDeepLink.collectLatest { deepLink ->
                when (deepLink) {
                    is AppDeepLink.Meta -> {
                        activateTab(AppScreenTab.Home)
                        val routeTitle = runCatching {
                            MetaDetailsRepository.fetch(deepLink.type, deepLink.id)?.name
                        }.getOrNull().orEmpty().ifBlank { detailsFallbackTitle }
                        navController.navigate(
                            DetailRoute(
                                type = deepLink.type,
                                id = deepLink.id,
                                title = routeTitle,
                            )
                        ) {
                            launchSingleTop = true
                        }
                        AppDeepLinkRepository.markConsumed(deepLink)
                    }

                    is AppDeepLink.AddonInstall -> {
                        activateTab(AppScreenTab.Settings)
                        navController.navigate(AddonsSettingsRoute(addonsSettingsTitle)) {
                            launchSingleTop = true
                        }
                        ApexToastController.show(getString(Res.string.addons_modal_checking_title))
                        AddonRepository.initialize()
                        when (val result = AddonRepository.addAddon(deepLink.manifestUrl)) {
                            is AddAddonResult.Success -> {
                                ApexToastController.show(
                                    getString(Res.string.addons_modal_success_message, result.manifest.name),
                                )
                            }

                            is AddAddonResult.TrackingConsentRequired -> {
                                AddonRepository.requestTrackingConsent(result.manifest)
                            }

                            is AddAddonResult.Error -> {
                                ApexToastController.show(result.message)
                            }
                        }
                        AppDeepLinkRepository.markConsumed(deepLink)
                    }

                    AppDeepLink.Downloads -> {
                        if (AppFeaturePolicy.downloadsEnabled) {
                            activateTab(AppScreenTab.Library)
                            navController.navigate(DownloadsRoute(downloadsTitle)) {
                                launchSingleTop = true
                            }
                        }
                        AppDeepLinkRepository.markConsumed(deepLink)
                    }

                    is AppDeepLink.Room -> Unit // Handled after the social profile is available.
                    is AppDeepLink.Party -> {
                        appGateController?.appReady?.first { it }
                        navController.navigate(PartyRoute(code = deepLink.code, title = watchPartyTitle)) {
                            launchSingleTop = true
                        }
                        AppDeepLinkRepository.markConsumed(deepLink)
                    }

                    null -> Unit
                }
            }
        }

        suspend fun openExternalPlayback(launch: PlayerLaunch): Boolean {
            if (!externalPlayerSupported) return false

            lastExternalPlayerLaunch = launch

            val bingeGroup = launch.bingeGroup
            if (bingeGroup != null && launch.parentMetaId.isNotBlank()) {
                BingeGroupCacheRepository.save(launch.parentMetaId, bingeGroup)
            }

            val baseRequest = launch.toExternalPlayerPlaybackRequest()
            val shouldForwardSubtitles = playerSettingsUiState.externalPlayerForwardSubtitles &&
                !playerSettingsUiState.preferredSubtitleLanguage.equals(SubtitleLanguageOption.NONE, ignoreCase = true)
            val shouldSendSkipSegments = playerSettingsUiState.externalPlayerSendSkipSegments
            if (shouldForwardSubtitles) {
                StreamsRepository.setOverlayVisible(true, getString(Res.string.streams_loading_subtitles))
            } else if (shouldSendSkipSegments) {
                StreamsRepository.setOverlayVisible(true, getString(Res.string.streams_loading_skip_segments))
            }
            val enrichedRequest = prepareExternalPlayerLaunch(
                request = baseRequest,
                type = launch.contentType ?: launch.parentMetaType,
                videoId = launch.videoId ?: launch.parentMetaId,
                contentId = launch.parentMetaId,
                forwardSubtitles = playerSettingsUiState.externalPlayerForwardSubtitles,
                sendSkipSegments = shouldSendSkipSegments,
                preferredLanguage = playerSettingsUiState.preferredSubtitleLanguage,
                secondaryLanguage = playerSettingsUiState.secondaryPreferredSubtitleLanguage,
                subtitleExtras = launch.subtitleExtras,
                onOverlayMessage = { message -> StreamsRepository.setOverlayVisible(true, message) },
            )
            StreamsRepository.setOverlayVisible(false)
            return when (
                val intentResult = ExternalPlayerPlatform.buildIntent(
                    request = enrichedRequest,
                    playerId = playerSettingsUiState.externalPlayerId,
                )
            ) {
                is ExternalPlayerIntentResult.Success -> {
                    val launched = launchExternalPlayer(intentResult)
                    if (!launched) {
                        ApexToastController.show(externalPlayerFailedText)
                    }
                    launched
                }
                ExternalPlayerIntentResult.NotConfigured -> {
                    ApexToastController.show(externalPlayerNotConfiguredText)
                    false
                }
                ExternalPlayerIntentResult.Failed -> {
                    ApexToastController.show(externalPlayerFailedText)
                    false
                }
            }.also { launched ->
                // A Usenet session opened for a player that never started has no owner.
                if (!launched) UsenetPlayback.release(launch.sourceUrl)
            }
        }

        fun openDownloadedItem(item: DownloadItem) {
            val sourceUrl = DownloadsRepository.playableLocalFileUri(item) ?: return
            val resumeEntry = item.videoId
                .takeIf { it.isNotBlank() }
                ?.let(WatchProgressRepository::progressForVideo)
                ?.takeIf { it.isResumable }

            val playerLaunch = PlayerLaunch(
                profileId = activePlaybackProfileId,
                title = item.title,
                sourceUrl = sourceUrl,
                sourceHeaders = emptyMap(),
                sourceResponseHeaders = emptyMap(),
                externalSubtitles = DownloadSubtitles.localSubtitles(sourceUrl),
                streamType = null,
                logo = item.logo,
                poster = item.poster,
                background = item.background,
                seasonNumber = item.seasonNumber,
                episodeNumber = item.episodeNumber,
                episodeTitle = item.episodeTitle,
                episodeThumbnail = item.episodeThumbnail,
                streamTitle = item.streamTitle,
                streamSubtitle = item.streamSubtitle,
                providerName = item.providerName,
                providerAddonId = item.providerAddonId,
                contentType = item.contentType,
                videoId = item.videoId,
                parentMetaId = item.parentMetaId,
                parentMetaType = item.parentMetaType,
                initialPositionMs = resumeEntry?.lastPositionMs?.takeIf { it > 0L } ?: 0L,
                initialProgressFraction = resumeEntry?.progressFraction?.takeIf { it > 0f },
            )
            if (playerSettingsUiState.externalPlayerEnabled) {
                coroutineScope.launch { openExternalPlayback(playerLaunch) }
                return
            }
            val launchId = PlayerLaunchStore.put(playerLaunch)
            navController.navigate(PlayerRoute(launchId = launchId, title = playerLaunch.title))
        }

        fun openExternalStreamUrl(url: String): Boolean {
            val opened = runCatching {
                uriHandler.openUri(url)
            }.isSuccess
            if (!opened) {
                ApexToastController.show(failedOpenBrowserText)
            }
            return opened
        }

        suspend fun launchCloudLibraryFile(
            item: CloudLibraryItem,
            file: CloudLibraryFile,
            resumePositionMs: Long? = null,
            resumeProgressFraction: Float? = null,
            startFromBeginning: Boolean = false,
        ): Boolean {
            return when (
                val resolved = CloudLibraryRepository.resolvePlayback(
                    item = item,
                    file = file,
                )
            ) {
                is CloudLibraryPlaybackResult.Success -> {
                    val playbackTitle = resolved.filename
                        ?.takeIf { it.isNotBlank() }
                        ?: file.name.ifBlank { item.name }
                    val playerLaunch = PlayerLaunch(
                        profileId = activePlaybackProfileId,
                        title = playbackTitle,
                        sourceUrl = resolved.url,
                        streamTitle = playbackTitle,
                        streamSubtitle = item.name.takeIf { it != playbackTitle },
                        providerName = item.providerName,
                        providerAddonId = "cloud:${item.providerId}",
                        poster = item.providerPosterUrl(),
                        contentType = CloudLibraryContentType,
                        videoId = item.playbackVideoId(file),
                        parentMetaId = item.stableKey,
                        parentMetaType = CloudLibraryContentType,
                        initialPositionMs = if (startFromBeginning) 0L else (resumePositionMs ?: 0L),
                        initialProgressFraction = if (startFromBeginning) null else resumeProgressFraction,
                    )
                    if (externalPlayerSupported && playerSettingsUiState.externalPlayerEnabled) {
                        openExternalPlayback(playerLaunch)
                        true
                    } else {
                        val launchId = PlayerLaunchStore.put(playerLaunch)
                        navController.navigate(PlayerRoute(launchId = launchId, title = playerLaunch.title))
                        true
                    }
                }

                else -> false
            }
        }

        fun launchPlaybackWithDownloadPreference(
            type: String,
            videoId: String,
            parentMetaId: String,
            parentMetaType: String,
            title: String,
            logo: String?,
            poster: String?,
            background: String?,
            seasonNumber: Int?,
            episodeNumber: Int?,
            episodeTitle: String?,
            episodeThumbnail: String?,
            pauseDescription: String?,
            resumePositionMs: Long?,
            resumeProgressFraction: Float?,
            manualSelection: Boolean,
            startFromBeginning: Boolean,
            partySource: com.apex.app.features.party.PartySource? = null,
            clicked: kotlin.time.TimeMark = kotlin.time.TimeSource.Monotonic.markNow(),
        ) {
            val targetResumePositionMs = if (startFromBeginning) 0L else (resumePositionMs ?: 0L)
            val targetResumeProgressFraction = if (startFromBeginning) null else resumeProgressFraction

            if (!manualSelection && partySource == null && AppFeaturePolicy.downloadsEnabled) {
                val downloadedItem = DownloadsRepository.findPlayableDownload(
                    parentMetaId = parentMetaId,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    videoId = videoId,
                )
                val localSourceUrl = downloadedItem?.let(DownloadsRepository::playableLocalFileUri)
                if (!localSourceUrl.isNullOrBlank()) {
                    val playerLaunch = PlayerLaunch(
                        profileId = activePlaybackProfileId,
                        title = title,
                        sourceUrl = localSourceUrl,
                        sourceHeaders = emptyMap(),
                        sourceResponseHeaders = emptyMap(),
                        externalSubtitles = DownloadSubtitles.localSubtitles(localSourceUrl),
                        logo = logo,
                        poster = poster,
                        background = background,
                        seasonNumber = seasonNumber,
                        episodeNumber = episodeNumber,
                        episodeTitle = episodeTitle,
                        episodeThumbnail = episodeThumbnail,
                        streamTitle = downloadedItem.streamTitle.ifBlank { title },
                        streamSubtitle = downloadedItem.streamSubtitle,
                        pauseDescription = pauseDescription,
                        providerName = downloadedItem.providerName.ifBlank { downloadedProviderLabel },
                        providerAddonId = downloadedItem.providerAddonId,
                        contentType = type,
                        videoId = videoId,
                        parentMetaId = parentMetaId,
                        parentMetaType = parentMetaType,
                        initialPositionMs = targetResumePositionMs,
                        initialProgressFraction = targetResumeProgressFraction,
                    )
                    if (externalPlayerSupported && playerSettingsUiState.externalPlayerEnabled) {
                        coroutineScope.launch { openExternalPlayback(playerLaunch) }
                        return
                    }
                    val launchId = PlayerLaunchStore.put(playerLaunch)
                    navController.navigate(PlayerRoute(launchId = launchId, title = playerLaunch.title))
                    return
                }
            }

            if (!PlaybackAvailability.current().canStream(type, videoId)) {
                ApexToastController.show(playbackUnavailableMessage)
                return
            }

            val streamLaunchId = StreamLaunchStore.put(
                StreamLaunch(
                    clicked = clicked.takeUnless { manualSelection },
                    followingPartyId = partySource?.let { PartyRepository.state.value.party?.id },
                    partySource = partySource,
                    profileId = activePlaybackProfileId,
                    type = type,
                    videoId = videoId,
                    parentMetaId = parentMetaId,
                    parentMetaType = parentMetaType,
                    title = title,
                    logo = logo,
                    poster = poster,
                    background = background,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    episodeTitle = episodeTitle,
                    episodeThumbnail = episodeThumbnail,
                    pauseDescription = pauseDescription,
                    resumePositionMs = if (startFromBeginning) 0L else resumePositionMs,
                    resumeProgressFraction = targetResumeProgressFraction,
                    manualSelection = manualSelection,
                    startFromBeginning = startFromBeginning,
                ),
            )
            navController.navigate(
                StreamRoute(launchId = streamLaunchId, title = title),
            )
        }

        fun launchConfirmedMedia(media: PartyMedia, groupPosition: Long? = null) {
            if (navController.currentRoute is PlayerRoute) navController.popBackStack()
            val follow = isDesktop && PartyRepository.state.value.party?.isHost == false
            val resumePositionMs = groupPosition ?: PartyRepository.playback.value
                ?.takeIf { it.mediaKey == null || it.mediaKey == media.key }
                ?.let { PartySync.expectedPositionMs(it, PartyRepository.nowMs()) }
            launchPlaybackWithDownloadPreference(
                type = media.type,
                videoId = media.videoId ?: media.metaId,
                parentMetaId = media.metaId,
                parentMetaType = media.metaType,
                title = media.title,
                logo = media.logo,
                poster = media.poster,
                background = media.background,
                seasonNumber = media.season,
                episodeNumber = media.episode,
                episodeTitle = media.episodeTitle,
                episodeThumbnail = null,
                pauseDescription = null,
                resumePositionMs = resumePositionMs,
                resumeProgressFraction = null,
                manualSelection = !follow || playerSettingsUiState.streamAutoPlayMode == com.apex.app.features.streams.StreamAutoPlayMode.MANUAL,
                partySource = if (follow) media.source ?: com.apex.app.features.party.PartySource() else null,
                startFromBeginning = resumePositionMs == null,
            )
        }

        val pendingPartyOpen = remember { mutableStateOf(false) }
        fun openPartyMedia(media: PartyMedia) {
            val party = PartyRepository.state.value.party ?: return
            if (pendingPartyOpen.value) return
            val route = navController.currentRoute
            pendingPartyOpen.value = true
            coroutineScope.launch {
                try {
                    val current = PartyRepository.confirmedMedia(party.id)
                    if (navController.currentRoute != route) return@launch
                    if (current == null) {
                        ApexToastController.show("Não foi possível confirmar o título da sessão. Tente novamente.")
                    } else {
                        launchConfirmedMedia(current)
                    }
                } finally {
                    pendingPartyOpen.value = false
                }
            }
        }

        fun playAction(click: kotlin.time.TimeMark? = null): ContentPlayAction =
            { type, videoId, parentMetaId, parentMetaType, title, logo, poster, background, seasonNumber, episodeNumber, episodeTitle, episodeThumbnail, pauseDescription, resumePositionMs ->
                launchPlaybackWithDownloadPreference(
                    type = type,
                    videoId = videoId,
                    parentMetaId = parentMetaId,
                    parentMetaType = parentMetaType,
                    title = title,
                    logo = logo,
                    poster = poster,
                    background = background,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    episodeTitle = episodeTitle,
                    episodeThumbnail = episodeThumbnail,
                    pauseDescription = pauseDescription,
                    resumePositionMs = resumePositionMs,
                    resumeProgressFraction = null,
                    manualSelection = false,
                    startFromBeginning = false,
                    clicked = click ?: kotlin.time.TimeSource.Monotonic.markNow(),
                )
            }
        val onPlay = playAction()

        val onPlayManually: ContentPlayAction =
            { type, videoId, parentMetaId, parentMetaType, title, logo, poster, background, seasonNumber, episodeNumber, episodeTitle, episodeThumbnail, pauseDescription, resumePositionMs ->
                launchPlaybackWithDownloadPreference(
                    type = type,
                    videoId = videoId,
                    parentMetaId = parentMetaId,
                    parentMetaType = parentMetaType,
                    title = title,
                    logo = logo,
                    poster = poster,
                    background = background,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    episodeTitle = episodeTitle,
                    episodeThumbnail = episodeThumbnail,
                    pauseDescription = pauseDescription,
                    resumePositionMs = resumePositionMs,
                    resumeProgressFraction = null,
                    manualSelection = true,
                    startFromBeginning = false,
                )
            }

        val inPartyPlayer by rememberUpdatedState(currentRoute is PlayerRoute)
        LaunchedEffect(Unit) {
            if (!ownsAppRuntime) return@LaunchedEffect
            PartyRepository.events.collect { event ->
                if (!inPartyPlayer || event !is com.apex.app.features.party.PartyEvent.MemberJoined)
                    ApexToastController.show(event.message())
            }
        }

        val socialRooms = rememberRooms(
            ownsAppRuntime && htpcOnly && SocialSync.configured &&
                socialAccount.second == com.apex.app.features.trakt.TraktConnectionMode.CONNECTED,
            activeProfileIndex, socialAccount.first, currentRoute is PlayerRoute, ::openPartyMedia,
            boardCache = profileSession.board,
        )
        LaunchedEffect(ownsAppRuntime, socialRooms, navController) {
            if (!ownsAppRuntime) return@LaunchedEffect
            AppDeepLinkRepository.pendingDeepLink.collectLatest { link ->
                if (link !is AppDeepLink.Room) return@collectLatest
                appGateController?.appReady?.first { it }
                when {
                    socialRooms == null -> ApexToastController.show("Conecte o Trakt e cole o convite em Assistir juntos.")
                    socialRooms.room.isNotBlank() || PartyRepository.state.value.party != null || socialRooms.watching ->
                        ApexToastController.show("Saia da sessão ou do player antes de abrir outro convite.")
                    else -> {
                        socialRooms.inviteCode = link.code
                        socialRooms.showOnNextVisit = true
                        navController.navigate(com.apex.app.navigation.SocialRoute) { launchSingleTop = true }
                    }
                }
                AppDeepLinkRepository.markConsumed(link)
            }
        }
        androidx.compose.runtime.SideEffect {
            socialRooms?.resumeGroup = { media, position -> launchConfirmedMedia(media, position) }
        }
        val onCatalogClick: (HomeCatalogSection) -> Unit = { section ->
            val launchId = CatalogLaunchStore.put(
                CatalogLaunch(
                    title = section.title,
                    subtitle = section.subtitle,
                    target = section.target,
                    recommendations = section.items.takeIf { section.isRecommendation() },
                ),
            )
            navController.navigate(
                CatalogRoute(
                    launchId = launchId,
                    title = section.title,
                    subtitle = section.subtitle,
                ),
            )
        }

        val librarySectionSubtitle = when (librarySourceMode) {
            LibrarySourceMode.LOCAL -> stringResource(Res.string.compose_catalog_subtitle_library)
            LibrarySourceMode.TRAKT -> stringResource(Res.string.compose_catalog_subtitle_trakt_library)
            LibrarySourceMode.SIMKL -> stringResource(Res.string.compose_catalog_subtitle_simkl_library)
                                    LibrarySourceMode.MDBLIST -> stringResource(Res.string.library_mdblist_title)
        }

        val resolveLibrarySectionTitle = rememberLibrarySectionTitleResolver()

        val onLibrarySectionViewAllClick: (LibrarySection, LibrarySortOption) -> Unit = { section, sortOption ->
            val sectionTitle = resolveLibrarySectionTitle(section.type, section.displayTitle)
            val launchId = CatalogLaunchStore.put(
                CatalogLaunch(
                    title = sectionTitle,
                    subtitle = librarySectionSubtitle,
                    target = CatalogTarget.Library(
                        contentType = section.items.firstOrNull()?.type ?: "movie",
                        sectionType = section.type,
                        sortOption = sortOption,
                    ),
                ),
            )
            navController.navigate(
                CatalogRoute(
                    launchId = launchId,
                    title = sectionTitle,
                    subtitle = librarySectionSubtitle,
                ),
            )
        }

        fun canPlayContinueWatching(item: ContinueWatchingItem): Boolean =
            item.isCloudLibraryContinueWatchingItem() || playbackAvailability.canPlay(
                type = item.parentMetaType,
                videoId = item.videoId,
                parentMetaId = item.parentMetaId,
                seasonNumber = item.seasonNumber,
                episodeNumber = item.episodeNumber,
            )

        fun canSelectContinueWatchingStreams(item: ContinueWatchingItem): Boolean =
            !item.isCloudLibraryContinueWatchingItem() &&
                playbackAvailability.canStream(item.parentMetaType, item.videoId)

        val openContinueWatching: (ContinueWatchingItem, Boolean, Boolean) -> Unit = { item, manualSelection, startFromBeginning ->
            resumePromptItem = null
            if (item.isCloudLibraryContinueWatchingItem()) {
                coroutineScope.launch {
                    when (
                        val lookup = CloudLibraryRepository.findPlaybackTargetForProgressResult(
                            contentId = item.parentMetaId,
                            videoId = item.videoId,
                        )
                    ) {
                        is CloudLibraryPlaybackTargetLookupResult.Found -> {
                            val launched = launchCloudLibraryFile(
                                item = lookup.target.item,
                                file = lookup.target.file,
                                resumePositionMs = item.resumePositionMs,
                                resumeProgressFraction = item.resumeProgressFraction,
                                startFromBeginning = startFromBeginning,
                            )
                            if (!launched) {
                                ApexToastController.show(cloudLibraryPlayFailedText)
                            }
                        }

                        CloudLibraryPlaybackTargetLookupResult.Disabled -> {
                            ApexToastController.show(cloudLibraryPlayDisabledText)
                        }

                        is CloudLibraryPlaybackTargetLookupResult.NotConnected -> {
                            val providerName = lookup.providerName?.takeIf { it.isNotBlank() }
                            ApexToastController.show(
                                providerName?.let { name ->
                                    getString(Res.string.cloud_library_play_provider_not_connected, name)
                                }
                                    ?: cloudLibraryPlayNotConnectedText,
                            )
                        }

                        CloudLibraryPlaybackTargetLookupResult.NotFound -> {
                            ApexToastController.show(cloudLibraryPlayFailedText)
                        }
                    }
                }
            } else {
                launchPlaybackWithDownloadPreference(
                    type = item.parentMetaType,
                    videoId = item.videoId,
                    parentMetaId = item.parentMetaId,
                    parentMetaType = item.parentMetaType,
                    title = item.title,
                    logo = item.logo,
                    poster = item.poster,
                    background = item.background,
                    seasonNumber = item.seasonNumber,
                    episodeNumber = item.episodeNumber,
                    episodeTitle = item.episodeTitle,
                    episodeThumbnail = item.episodeThumbnail,
                    pauseDescription = item.pauseDescription,
                    resumePositionMs = item.resumePositionMs,
                    resumeProgressFraction = item.resumeProgressFraction,
                    manualSelection = manualSelection,
                    startFromBeginning = startFromBeginning,
                )
            }
        }

        val onContinueWatchingClick: (ContinueWatchingItem) -> Unit = { item ->
            if (
                !item.isCloudLibraryContinueWatchingItem() &&
                continueWatchingPreferencesUiState.clickAction.opensDetails(item)
            ) {
                navController.navigate(item.toContinueWatchingDetailRoute())
            } else {
                openContinueWatching(item, false, false)
            }
        }

        val onContinueWatchingStartFromBeginning: (ContinueWatchingItem) -> Unit = { item ->
            openContinueWatching(item, false, true)
        }

        val onContinueWatchingPlayManually: (ContinueWatchingItem) -> Unit = { item ->
            openContinueWatching(item, true, false)
        }

        val onContinueWatchingRemove: (ContinueWatchingItem) -> Unit = { item ->
            continueWatchingDisintegrationRequests.arm(continueWatchingItemKey(item))
            if (item.isNextUp) {
                ContinueWatchingPreferencesRepository.addDismissedNextUpKey(
                    nextUpDismissKey(
                        item.parentMetaId,
                        item.nextUpSeedSeasonNumber,
                        item.nextUpSeedEpisodeNumber,
                    ),
                )
            } else {
                WatchProgressRepository.removeProgress(contentId = item.parentMetaId)
            }
        }

        val onContinueWatchingMarkWatched: (ContinueWatchingItem) -> Unit = { item ->
            continueWatchingDisintegrationRequests.arm(continueWatchingItemKey(item))
            WatchingActions.markContinueWatchingWatched(item)
        }

        val onContinueWatchingLongPress: (ContinueWatchingItem) -> Unit = { item ->
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            val zoomAnchor = PosterZoomAnchorHolder.consume()
            selectedContinueWatchingZoomAnchor = zoomAnchor
            selectedContinueWatchingForActions = item
        }

        // Desktop has no system back, so mouse Back joins Esc in Compose's window back
        // dispatcher; open dialogs then take it before screen-level handlers.
        val mouseBackInput = remember { DirectNavigationEventInput() }
        if (isDesktop) {
            val navigationEventDispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
            DisposableEffect(navigationEventDispatcher) {
                navigationEventDispatcher?.addInput(mouseBackInput)
                onDispose { navigationEventDispatcher?.removeInput(mouseBackInput) }
            }
        }

        AppUpdaterHost(
            controller = appUpdaterController,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.apex.colors.background)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Press) {
                                    if (!event.changes.any { it.isConsumed }) {
                                        if (event.button == PointerButton.Back) {
                                            event.changes.forEach { it.consume() }
                                            if (isDesktop) {
                                                mouseBackInput.backCompleted()
                                            } else {
                                                navController.popBackStack()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
            ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onPreviewKeyEvent { event ->
                        if (htpcOnly && currentRoute is TabsRoute && selectedTab == htpcTab.appTab &&
                            event.type == KeyEventType.KeyDown && event.isCtrlPressed && event.key == Key.F
                        ) {
                            ControllerFocusEngine.setNavigationZoneExpanded(false)
                            activateTab(AppScreenTab.Search)
                            searchFocusRequestCount++
                            true
                        } else false
                    }
                    .then(
                        if (selectedPosterActionTarget != null || selectedContinueWatchingZoomAnchor != null) {
                            Modifier.hazeSource(state = posterOverlayHazeState)
                        } else {
                            Modifier
                        },
                    )
                    .background(MaterialTheme.apex.colors.background),
            ) {
            val verticalBarPadding = LocalVerticalBarPadding.current
            val drawsUnderVerticalBar = currentRoute.drawsUnderVerticalBar(selectedTab)
            SharedTransitionLayout {
                CompositionLocalProvider(
                    LocalSharedPlaybackOpening provides sharedOpening,
                    LocalSocialRooms provides socialRooms,
                    LocalPosterClickAnchor provides if (posterNavigationEnabled) posterNavigation::prepare else null,
                    LocalUseNativeNavigation provides useNativeNavigation,
                    LocalNativeNavigationBarHidden provides (currentRoute?.hidesNavigationBar == true),
                    LocalVerticalBarPadding provides if (drawsUnderVerticalBar) verticalBarPadding else PaddingValues(),
                ) {
                val navigateBack = {
                    val routeAtRequest = navController.currentRoute
                    dispatchNavigationBack(
                        isPlayerRoute = routeAtRequest is PlayerRoute,
                        playerBack = registeredPlayerSystemBack
                            ?.takeIf { (route, _) -> route == routeAtRequest }
                            ?.second,
                        pop = {
                            // A top-level tab has nothing to pop, so Back used to do nothing
                            // there. Treat it as "return to Home" instead.
                            if (!navController.popBackStack()) {
                                selectedTab = if (htpcOnly && selectedTab == AppScreenTab.Settings) {
                                    htpcTab.appTab
                                } else {
                                    htpcTab = HtpcTab.Home
                                    AppScreenTab.Home
                                }
                            }
                        },
                    )
                }

                val tvModeEnabled = LocalDesktopTvMode.current?.enabled == true
                val htpcRootTab = htpcTab.takeIf {
                    tvModeEnabled && selectedTab == it.appTab
                }
                var profileDrawerVisible by remember { mutableStateOf(false) }
                var trophyInspectorVisible by remember { mutableStateOf(false) }
                val reportProfileDrawerVisibility = remember {
                    { visible: Boolean ->
                        profileDrawerVisible = visible
                        if (visible) ControllerFocusEngine.setNavigationZoneExpanded(false)
                    }
                }
                val showHtpcChrome = currentRoute is TabsRoute && htpcRootTab != null && initialHomeReady &&
                    !profileDrawerVisible && !trophyInspectorVisible
                val openHtpcSettings = {
                    ControllerFocusEngine.setNavigationZoneExpanded(false)
                    activateTab(AppScreenTab.Settings)
                }
                val profileContent: @Composable (Boolean, () -> Unit) -> Unit = { inTab, back ->
                    val trakt by com.apex.app.features.trakt.TraktAuthRepository.uiState.collectAsStateWithLifecycle()
                    if (SocialSync.configured && trakt.mode == com.apex.app.features.trakt.TraktConnectionMode.CONNECTED) {
                        SocialScreen(
                            session = profileSession,
                            onBack = back,
                            onTitle = { type, id, title -> navController.navigate(DetailRoute(type, id, title)) },
                            initialTab = "Meu perfil",
                            onDrawerVisibilityChanged = reportProfileDrawerVisibility.takeIf { inTab },
                            onSettings = openHtpcSettings.takeIf { inTab },
                            topChromePadding = if (inTab) HtpcChromeHeight else 0.dp,
                        )
                    } else {
                        HtpcProfileScreen(
                            onEdit = onSwitchProfile,
                            onSettings = openHtpcSettings.takeIf { inTab },
                            onSocial = { navController.navigate(SocialOwnProfileRoute) },
                            onTrophies = { navController.navigate(TrophyRoomRoute) },
                            onCollection = { profileId, id -> navController.navigate(CinemaCollectionRoute(profileId, id)) },
                            onTitle = { type, id, title -> navController.navigate(DetailRoute(type, id, title)) },
                        )
                    }
                }
                fun selectHtpcTab(tab: HtpcTab, direction: Int = if (tab.ordinal > htpcTab.ordinal) 1 else -1) {
                    if (tab == htpcTab) {
                        when (tab) {
                            HtpcTab.Home, HtpcTab.Library, HtpcTab.Search -> handleRootTabClick(tab.appTab)
                            else -> Unit
                        }
                        return
                    }
                    htpcDirection = direction
                    ControllerFocusEngine.clearFocus()
                    ControllerFocusEngine.setNavigationZoneExpanded(false)
                    selectedTab = tab.appTab
                    htpcTab = tab
                }
                val openSearch: () -> Unit = {
                    if (tvModeEnabled) {
                        if (htpcTab != HtpcTab.Search || selectedTab != AppScreenTab.Search) {
                            if (htpcTab == HtpcTab.Search) activateTab(AppScreenTab.Search)
                            else selectHtpcTab(HtpcTab.Search)
                        }
                    } else {
                        ControllerFocusEngine.setNavigationZoneExpanded(false)
                        activateTab(AppScreenTab.Search)
                    }
                    searchFocusRequestCount++
                }
                fun moveTopLevelSection(step: Int): Boolean {
                    if (profileDrawerVisible) return true
                    if (!tvModeEnabled) {
                        if (currentRoute !is TabsRoute) return false
                        val tabs = AppScreenTab.entries
                        activateTab(tabs[(tabs.indexOf(selectedTab) + step).mod(tabs.size)])
                        return true
                    }
                    if (navController.currentRoute !is TabsRoute || selectedTab != htpcTab.appTab) return false
                    selectHtpcTab(htpcTab.move(step), step)
                    return true
                }
                PlatformEscapeShortcut {
                    if (tvModeEnabled && currentRoute != null && currentRoute !is PlayerRoute) {
                        ControllerFocusEngine.handleEvent(
                            com.apex.app.controller.ControllerEvent.ButtonPressed(com.apex.app.controller.XboxButton.B),
                        )
                    } else {
                        navigateBack()
                    }
                }
                ControllerNavigationHost(
                    onOpenSettings = {
                        if (showHtpcChrome &&
                            !com.apex.app.controller.PadBindings.editing &&
                            !com.apex.app.controller.PlatformVirtualKeyboard.isKeyboardActive
                        ) {
                            openHtpcSettings()
                            true
                        } else false
                    },
                    currentRoute = currentRoute,
                    selectedTab = selectedTab,
                    htpcTab = htpcRootTab,
                    onBack = {
                        if (showHtpcChrome && ControllerFocusEngine.isNavigationZoneExpanded.value) {
                            ControllerFocusEngine.dismissTvNavigation()
                        } else if (showHtpcChrome && htpcRootTab == HtpcTab.Home) {
                            showExitConfirmation = true
                        } else {
                            navigateBack()
                        }
                        true
                    },
                    onBumperLeft = { moveTopLevelSection(-1) },
                    onBumperRight = { moveTopLevelSection(1) },
                    onSearch = {
                        if (currentRoute is TabsRoute && !profileDrawerVisible) {
                            openSearch()
                            true
                        } else {
                            false
                        }
                    },
                    onOpenNavigation = openNavigation@{
                        if (tvModeEnabled) {
                            if (!showHtpcChrome) return@openNavigation false
                            if (ControllerFocusEngine.isNavigationZoneExpanded.value) {
                                ControllerFocusEngine.dismissTvNavigation()
                            } else {
                                ControllerFocusEngine.setNavigationZoneExpanded(true)
                            }
                            return@openNavigation true
                        }
                        ControllerFocusEngine.setNavigationZoneExpanded(true)
                        val tabName = when (selectedTab) {
                            AppScreenTab.Home -> "home"
                            AppScreenTab.Search -> "search"
                            AppScreenTab.Library -> "library"
                            AppScreenTab.Settings -> "settings"
                        }
                        // The navigation rail can be a sidebar or the floating top bar depending on
                        // the Desktop Navigation setting; try the top bar first, then the sidebar.
                        (!tvModeEnabled && ControllerFocusEngine.requestFocus("top_nav_$tabName", triggerScroll = false)) ||
                            ControllerFocusEngine.requestFocus("sidebar_$tabName", triggerScroll = false)
                    },
                )

                val useWindowsPlayerSurface = LocalDesktopTvMode.current != null
                NavDisplay(
                    backStack = navBackStack,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (showHtpcChrome || blurHints) Modifier.hazeSource(dockHaze) else Modifier)
                        .padding(if (drawsUnderVerticalBar) PaddingValues() else verticalBarPadding),
                    onBack = navigateBack,
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
                        routeDisposalDecorator,
                    ),
                    sharedTransitionScope = this@SharedTransitionLayout,
                    entryProvider = entryProvider<NavKey> {
                entry<TabsRoute> {
                    val tabsRouteActiveState = rememberUpdatedState(currentRoute is TabsRoute)
                    MainTabsDestination(
                        selectedTab = selectedTab,
                        initialHomeReady = initialHomeReady,
                        rootRouteActive = currentRoute is TabsRoute,
                        useTabletFloatingTabBar = useTabletFloatingTabBar,
                        useNativeNavigation = useNativeNavigation,
                        useNativeTabBar = useNativeTabBar,
                        liquidGlassNativeTabBarSupported = liquidGlassNativeTabBarSupported,
                        liquidGlassNativeTabBarEnabled = liquidGlassNativeTabBarEnabled,
                        desktopNavigationLayout = desktopNavigationLayout,
                        requests = remember(
                            homeScrollToTopRequests,
                            searchScrollToTopRequests,
                            libraryScrollToTopRequests,
                            settingsRootActionRequests,
                        ) {
                            AppTabRequests(
                                homeScrollToTopRequests = homeScrollToTopRequests,
                                searchScrollToTopRequests = searchScrollToTopRequests,
                                libraryScrollToTopRequests = libraryScrollToTopRequests,
                                settingsRootActionRequests = settingsRootActionRequests,
                            )
                        },
                        state = remember(
                            searchListState,
                            appContentGeneration,
                            activeProfileIndex,
                            searchFocusRequestCount,
                            dockSearch,
                            tabsRouteActiveState,
                            libraryDisintegrationRequests.current,
                            continueWatchingDisintegrationRequests.current,
                            requestedSettingsPageName,
                        ) {
                            AppTabState(
                                searchListState = searchListState,
                                homeContentGeneration = appContentGeneration,
                                profileId = activeProfileIndex,
                                searchFocusRequestCount = searchFocusRequestCount,
                                dockSearch = dockSearch.takeIf { tvModeEnabled },
                                tabsRouteActiveState = tabsRouteActiveState,
                                libraryDisintegrationRequest = libraryDisintegrationRequests.current,
                                continueWatchingDisintegrationRequest = continueWatchingDisintegrationRequests.current,
                                requestedSettingsPageName = requestedSettingsPageName,
                            )
                        },
                        actions = { isTabletLayout ->
                            AppTabActions(
                                onBackFromTab = navigateBack.takeIf { tvModeEnabled },
                                onCatalogClick = onCatalogClick,
                                onPosterClick = navController::openPreview,
                                onPosterLongClick = { meta ->
                                    openPosterActions(PosterActionTarget(preview = meta))
                                },
                                onLibraryPosterClick = { item ->
                                    navController.navigate(
                                        DetailRoute(type = item.type, id = item.id, title = item.name),
                                    )
                                },
                                onLibraryPosterLongClick = { item, section ->
                                    openPosterActions(
                                        PosterActionTarget(
                                            preview = item.toMetaPreview(),
                                            libraryItem = item,
                                            libraryListKey = section.type,
                                        ),
                                    )
                                },
                                onLibrarySectionViewAllClick = onLibrarySectionViewAllClick,
                                onLibraryCinemaCollection = { profileId, collectionId ->
                                    navController.navigate(CinemaCollectionRoute(profileId, collectionId))
                                },
                                onCloudFilePlay = { item, file ->
                                    coroutineScope.launch {
                                        val resumeItem = WatchProgressRepository
                                            .progressForVideo(
                                                videoId = item.playbackVideoId(file),
                                                parentMetaId = item.id,
                                            )
                                            ?.takeIf { it.isResumable }
                                            ?.toContinueWatchingItem()
                                        if (
                                            !launchCloudLibraryFile(
                                                item = item,
                                                file = file,
                                                resumePositionMs = resumeItem?.resumePositionMs,
                                                resumeProgressFraction = resumeItem?.resumeProgressFraction,
                                            )
                                        ) {
                                            ApexToastController.show(cloudLibraryPlayFailedText)
                                        }
                                    }
                                },
                                onConnectCloudClick = {
                                    if (useNativeNavigation && !isTabletLayout) {
                                        activateTab(AppScreenTab.Settings)
                                        navController.navigate(
                                            SettingsPageRoute(
                                                pageName = "Debrid",
                                                title = debridSettingsTitle,
                                            )
                                        )
                                    } else {
                                        requestedSettingsPageName = "Debrid"
                                        activateTab(AppScreenTab.Settings)
                                    }
                                },
                                onContinueWatchingClick = onContinueWatchingClick,
                                onContinueWatchingLongPress = onContinueWatchingLongPress,
                                onSwitchProfile = onSwitchProfile,
                                onSettingsPageClick = if (useNativeNavigation && !isTabletLayout) {
                                    { pageName, title ->
                                        navController.navigate(SettingsPageRoute(pageName, title))
                                    }
                                } else {
                                    null
                                },
                                onHomescreenSettingsClick = { navController.navigate(HomescreenSettingsRoute(homescreenSettingsTitle)) },
                                onMetaScreenSettingsClick = { navController.navigate(MetaScreenSettingsRoute(metaScreenSettingsTitle)) },
                                onContinueWatchingSettingsClick = { navController.navigate(ContinueWatchingSettingsRoute(continueWatchingSettingsTitle)) },
                                onAddonsSettingsClick = { navController.navigate(AddonsSettingsRoute(addonsSettingsTitle)) },
                                onPluginsSettingsClick = {
                                    if (AppFeaturePolicy.pluginsEnabled) {
                                        navController.navigate(PluginsSettingsRoute(pluginsSettingsTitle))
                                    }
                                },
                                onAccountSettingsClick = { navController.navigate(AccountSettingsRoute(accountSettingsTitle)) },
                                onSupportersContributorsSettingsClick = {
                                    if (AppFeaturePolicy.supportersContributorsPageEnabled) {
                                        navController.navigate(SupportersContributorsSettingsRoute(supportersSettingsTitle))
                                    }
                                },
                                onLicensesAttributionsSettingsClick = {
                                    navController.navigate(LicensesAttributionsSettingsRoute(licensesSettingsTitle))
                                },
                                onCheckForUpdatesClick = if (AppFeaturePolicy.inAppUpdaterEnabled) {
                                    {
                                        appUpdaterController.checkForUpdates(
                                            force = true,
                                            showNoUpdateFeedback = true,
                                        )
                                    }
                                } else {
                                    null
                                },
                                onTestUpdateBannerClick = if (
                                    AppFeaturePolicy.inAppUpdaterEnabled && AppUpdaterPlatform.isDebugBuild
                                ) {
                                    appUpdaterController::showDebugTestUpdate
                                } else {
                                    null
                                },
                                onCollectionsSettingsClick = { navController.navigate(CollectionsRoute(collectionsTitle)) },
                                onWatchPartySettingsClick = { navController.navigate(PartyRoute(title = watchPartyTitle)) },
                                onFolderClick = { collectionId, folderId ->
                                    val folderTitle = CollectionRepository.collections.value
                                        .firstOrNull { it.id == collectionId }
                                        ?.folders
                                        ?.firstOrNull { it.id == folderId }
                                        ?.title
                                        .orEmpty()
                                    navController.navigate(
                                        FolderDetailRoute(
                                            collectionId = collectionId,
                                            folderId = folderId,
                                            title = folderTitle.ifBlank { collectionsTitle },
                                        )
                                    )
                                },
                                onRequestedSettingsPageConsumed = {
                                    requestedSettingsPageName = null
                                },
                                onInitialHomeContentRendered = { initialHomeReady = true },
                            )
                        },
                        onBack = {
                            if (tvModeEnabled && !showHtpcChrome) {
                                selectedTab = htpcTab.appTab
                            } else if (selectedTab != AppScreenTab.Home || htpcRootTab != null && htpcRootTab != HtpcTab.Home) {
                                activateTab(AppScreenTab.Home)
                            } else {
                                showExitConfirmation = !showExitConfirmation
                            }
                        },
                        onTabSelected = ::handleRootTabClick,
                        onProfileSelected = { profile ->
                            profileSwitchLoading = true
                            NativeTabBridge.publishTabBarVisible(false)
                            activateTab(AppScreenTab.Home)
                            coroutineScope.launch {
                                try {
                                    ProfileRepository.switchToProfile(profile.profileIndex)
                                    warmProfileBoundRepositories()
                                    withContext(Dispatchers.Default) {
                                        SyncManager.pullAllForProfile(profile.profileIndex)
                                    }
                                    delay(300)
                                } finally {
                                    profileSwitchLoading = false
                                }
                            }
                        },
                        onAddProfileRequested = onSwitchProfile,
                        onProfileSettings = openHtpcSettings,
                        htpcTab = htpcRootTab,
                        htpcDirection = htpcDirection,
                        htpcSectionContent = { tab ->
                            when (tab) {
                                HtpcTab.Achievements -> com.apex.app.features.cinema.TrophyRoomScreen(
                                    onBack = { selectHtpcTab(HtpcTab.Home) },
                                    onCollection = { profileId, id -> navController.navigate(CinemaCollectionRoute(profileId, id)) },
                                    showBack = false,
                                    topChromePadding = HtpcChromeHeight,
                                    onInspectionVisibilityChanged = { trophyInspectorVisible = it },
                                )
                                HtpcTab.Social -> SocialScreen(
                                    partyContent = { back -> SocialRoomPage(back, ::openPartyMedia) { selectHtpcTab(HtpcTab.Home) } },
                                    session = profileSession,
                                    onBack = { selectHtpcTab(HtpcTab.Home) },
                                    onTitle = { type, id, title -> navController.navigate(DetailRoute(type, id, title)) },
                                    onDrawerVisibilityChanged = reportProfileDrawerVisibility,
                                    topChromePadding = HtpcChromeHeight,
                                )
                                HtpcTab.Profile -> profileContent(true) { selectHtpcTab(HtpcTab.Home) }
                                else -> Unit
                            }
                        },
                    )
                }
                entry<HtpcProfileRoute> {
                    profileContent(false) { navController.popBackStack() }
                }
                entry<SocialOwnProfileRoute> {
                    SocialScreen(onBack = { navController.popBackStack() },
                        session = profileSession,
                        onTitle = { type, id, title -> navController.navigate(DetailRoute(type, id, title)) }, initialTab = "Meu perfil")
                }
                entry<com.apex.app.navigation.SocialRoute> {
                    SocialScreen(
                        partyContent = { back -> SocialRoomPage(back, ::openPartyMedia) { navController.popBackStack() } },
                        session = profileSession,
                        onBack = { navController.popBackStack() },
                        onTitle = { type, id, title -> navController.navigate(DetailRoute(type, id, title)) }
                    )
                }
                entry<com.apex.app.navigation.CinemaRoute> {
                    val settingsPage = com.apex.app.features.settings.SettingsPage.TmdbEnrichment
                    val settingsTitle = stringResource(settingsPage.titleRes)
                    com.apex.app.features.cinema.CinemaScreen(
                        onSuggestion = { navController.navigate(DetailRoute(it.type, it.id, it.name)) },
                        onTrophies = { navController.navigate(com.apex.app.navigation.TrophyRoomRoute) },
                        onBack = { navController.popBackStack() },
                        onSettings = { navController.navigate(SettingsPageRoute(settingsPage.name, settingsTitle)) },
                        onCollection = { profileId, id ->
                            navController.navigate(com.apex.app.navigation.CinemaCollectionRoute(profileId, id))
                        },
                    )
                }
                entry<com.apex.app.navigation.TrophyRoomRoute> {
                    com.apex.app.features.cinema.TrophyRoomScreen(
                        onBack = { navController.popBackStack() },
                        onCollection = { profileId, id ->
                            navController.navigate(com.apex.app.navigation.CinemaCollectionRoute(profileId, id))
                        },
                    )
                }
                entry<com.apex.app.navigation.CinemaCollectionRoute> { route ->
                    val collectionScope = rememberCoroutineScope()
                    var pendingPlay by remember(route) { mutableStateOf<kotlinx.coroutines.Job?>(null) }
                    com.apex.app.features.cinema.CinemaCollectionScreen(
                        route = route,
                        onBack = { navController.popBackStack() },
                        onFilm = { film, show ->
                            val playFromCollection = playAction(kotlin.time.TimeSource.Monotonic.markNow())
                            pendingPlay?.cancel()
                            pendingPlay = collectionScope.launch {
                                com.apex.app.features.cinema.playCollectionItem(film, show, play = {
                                    type, video, parent, parentType, title, logo, poster, art, season, number,
                                    episodeTitle, thumbnail, description, resume ->
                                    if (navController.currentRoute == route) {
                                        playFromCollection(type, video, parent, parentType, title, logo, poster, art,
                                            season, number, episodeTitle, thumbnail, description, resume)
                                    }
                                })
                            }
                        },
                    )
                }
                entry<com.apex.app.navigation.TvCalendarRoute> {
                    TvCalendarScreen(
                        onEpisode = { episode ->
                            if (episode.available) {
                                onPlayManually(
                                    episode.seriesType, episode.videoId, episode.seriesId, episode.seriesType,
                                    episode.seriesTitle, episode.logo, episode.poster, episode.backdrop,
                                    episode.season, episode.episode, episode.title, episode.thumbnail, null, null,
                                )
                            } else {
                                navController.navigate(DetailRoute(episode.seriesType, episode.seriesId, episode.seriesTitle))
                            }
                        },
                    )
                }
                entry<DetailRoute> { route ->
                    DetailsDestination(
                        route = route,
                        navController = navController,
                        onPlay = onPlay,
                        onPlayManually = onPlayManually,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                    )
                }
                entry<PersonDetailRoute> { route ->
                    PersonDestination(
                        route = route,
                        navController = navController,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                    )
                }
                entry<EntityBrowseRoute> { route ->
                    EntityDestination(route = route, navController = navController)
                }
                entry<StreamRoute>(
                    metadata = if (isDesktop) {
                        NavDisplay.transitionSpec {
                            fadeIn(animationSpec = tween(160)) togetherWith
                                fadeOut(animationSpec = tween(160))
                        } + NavDisplay.popTransitionSpec {
                            fadeIn(animationSpec = tween(160)) togetherWith
                                fadeOut(animationSpec = tween(160))
                        }
                    } else {
                        emptyMap()
                    },
                ) { route ->
                    val session = StreamLaunchStore.get(route.launchId)
                    if (session?.followingPartyId != null && currentRoute == route) {
                        val state by PartyRepository.state.collectAsStateWithLifecycle()
                        val current = state.party
                        val expectedKey = com.apex.app.features.party.partyMediaKey(
                            session.parentMetaType ?: session.type, session.parentMetaId ?: session.videoId,
                            session.seasonNumber, session.episodeNumber,
                        )
                        if (current == null || current.id != session.followingPartyId || current.media.key != expectedKey) {
                            LaunchedEffect(route, current?.id, current?.media?.key) {
                                if (navController.currentRoute == route) {
                                    navController.popBackStack()
                                    if (current != null && current.id == session.followingPartyId) launchConfirmedMedia(current.media)
                                }
                            }
                            return@entry
                        }
                    }
                    StreamDestination(
                        route = route,
                        isRouteActive = currentRoute == route,
                        onLoadingChanged = { landscape, opening ->
                            if (currentRoute == route) {
                                streamLandscapeLoadingVisible = landscape
                                streamOpeningVisible = opening
                            }
                        },
                        navController = navController,
                        p2pEnabled = p2pSettingsUiState.p2pEnabled,
                        openExternalPlayback = ::openExternalPlayback,
                        openExternalStreamUrl = ::openExternalStreamUrl,
                    )
                }
                entry<PlayerRoute>(
                    metadata = if (useWindowsPlayerSurface) {
                        NavDisplay.transitionSpec {
                            androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                        } + NavDisplay.popTransitionSpec {
                            androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                        }
                    } else if (isIos) {
                        NavDisplay.transitionSpec {
                            fadeIn(animationSpec = tween(220)) togetherWith
                                fadeOut(animationSpec = tween(220))
                        } + NavDisplay.popTransitionSpec {
                            fadeIn(animationSpec = tween(220)) togetherWith
                                fadeOut(animationSpec = tween(220))
                        }
                    } else {
                        emptyMap()
                    },
                ) { route ->
                    if (!isIos) {
                        DisposableEffect(route) {
                            visiblePlayerEntries += 1
                            onDispose { visiblePlayerEntries -= 1 }
                        }
                    }
                    PlayerDestination(
                        route = route,
                        navController = navController,
                        externalPlayerId = playerSettingsUiState.externalPlayerId,
                        externalPlayerNotConfiguredText = externalPlayerNotConfiguredText,
                        externalPlayerFailedText = externalPlayerFailedText,
                        onExternalPlayerLaunch = { launch -> lastExternalPlayerLaunch = launch },
                        launchExternalPlayer = launchExternalPlayer,
                        openExternalStreamUrl = ::openExternalStreamUrl,
                        onSystemBackHandlerChanged = { playerRoute, handler ->
                            if (handler == null) {
                                if (registeredPlayerSystemBack?.first == playerRoute) {
                                    registeredPlayerSystemBack = null
                                }
                            } else {
                                registeredPlayerSystemBack = playerRoute to handler
                            }
                        },
                        onOpenPartyMedia = { media ->
                            // A new title received by the active player is already authoritative.
                            // The host presence can lag behind this update by one heartbeat.
                            val currentParty = PartyRepository.state.value.party
                            if (isDesktop && currentParty?.isHost == false && currentParty.media.key == media.key &&
                                navController.currentRoute == route
                            ) launchConfirmedMedia(currentParty.media) else openPartyMedia(media)
                        },
                    )
                }
                entry<CatalogRoute> { route ->
                    CatalogDestination(
                        route = route,
                        navController = navController,
                        onPosterLongClick = openPosterActions,
                    )
                }
                entry<HomescreenSettingsRoute> { route ->
                    SettingsDestination(route, navController) { onBack ->
                        HomescreenSettingsScreen(onBack = onBack)
                    }
                }
                entry<MetaScreenSettingsRoute> { route ->
                    SettingsDestination(route, navController) { onBack ->
                        MetaScreenSettingsScreen(onBack = onBack)
                    }
                }
                entry<ContinueWatchingSettingsRoute> { route ->
                    SettingsDestination(route, navController) { onBack ->
                        ContinueWatchingSettingsScreen(onBack = onBack)
                    }
                }
                entry<SettingsPageRoute> { route ->
                    SettingsRootDestination(
                        route = route,
                        navController = navController,
                        useNativeNavigation = useNativeNavigation,
                        collectionsTitle = collectionsTitle,
                        onCheckForUpdates = if (AppFeaturePolicy.inAppUpdaterEnabled) {
                            { appUpdaterController.checkForUpdates(force = true, showNoUpdateFeedback = true) }
                        } else null,
                        onTestUpdateBanner = if (
                            AppFeaturePolicy.inAppUpdaterEnabled && AppUpdaterPlatform.isDebugBuild
                        ) appUpdaterController::showDebugTestUpdate else null,
                    )
                }
                entry<DownloadsRoute> { route ->
                    DownloadsDestination(
                        route = route,
                        navController = navController,
                        useNativeNavigation = useNativeNavigation,
                        onOpenDownload = ::openDownloadedItem,
                    )
                }
                entry<DownloadShowRoute> { route ->
                    DownloadShowDestination(
                        route = route,
                        navController = navController,
                        onOpenDownload = ::openDownloadedItem,
                    )
                }
                entry<AddonsSettingsRoute> { route ->
                    SettingsDestination(route, navController) { onBack ->
                        AddonsSettingsScreen(onBack = onBack)
                    }
                }
                if (AppFeaturePolicy.pluginsEnabled) {
                    entry<PluginsSettingsRoute> { route ->
                        SettingsDestination(route, navController) { onBack ->
                            PluginsSettingsScreen(onBack = onBack)
                        }
                    }
                }
                entry<PartyRoute> { route ->
                    SettingsDestination(route, navController) { onBack ->
                        PartyScreen(
                            initialCode = route.code,
                            onBack = onBack,
                            onWatch = ::openPartyMedia,
                        )
                    }
                }
                entry<AccountSettingsRoute> { route ->
                    SettingsDestination(route, navController) { onBack ->
                        AccountSettingsScreen(onBack = onBack)
                    }
                }
                entry<SupportersContributorsSettingsRoute> { route ->
                    SettingsDestination(route, navController) { onBack ->
                        if (AppFeaturePolicy.supportersContributorsPageEnabled) {
                            SupportersContributorsSettingsScreen(onBack = onBack)
                        } else {
                            LaunchedEffect(Unit) { onBack() }
                        }
                    }
                }
                entry<LicensesAttributionsSettingsRoute> { route ->
                    SettingsDestination(route, navController) { onBack ->
                        LicensesAttributionsSettingsScreen(onBack = onBack)
                    }
                }
                entry<CollectionsRoute> { route ->
                    CollectionsDestination(
                        route = route,
                        navController = navController,
                        newCollectionTitle = newCollectionTitle,
                    )
                }
                entry<CollectionEditorRoute> { route ->
                    CollectionEditorDestination(
                        route = route,
                        navController = navController,
                        useNativeNavigation = useNativeNavigation,
                    )
                }
                entry<CollectionEditorPageRoute> { route ->
                    CollectionEditorPageDestination(
                        route = route,
                        navController = navController,
                    )
                }
                entry<FolderDetailRoute> { route ->
                    FolderDestination(
                        route = route,
                        navController = navController,
                        onCatalogClick = onCatalogClick,
                    )
                }
                    }.let { provider ->
                        { key ->
                            routeDisposalDecorator.register(
                                key = key,
                                entry = if (posterNavigationEnabled) {
                                    posterNavigationEntry(key, provider(key), posterNavigation)
                                } else {
                                    provider(key)
                                },
                            )
                        }
                    },
                )
                if (showHtpcChrome) {
                    TvModernSidebar(
                        selectedTab = htpcRootTab,
                        onSelectTab = {
                            val enterSearch = it == HtpcTab.Search && htpcTab != HtpcTab.Search
                            selectHtpcTab(it)
                            if (enterSearch) searchFocusRequestCount++
                        },
                        hazeState = dockHaze,
                        dockSearch = dockSearch,
                        searchFocusRequestCount = searchFocusRequestCount,
                    )
                }
                if (initialHomeReady && !profileSwitchLoading) {
                    RoomOverlay(::openPartyMedia)
                    if (showHtpcChrome && socialRooms != null) InboxOverlay(socialRooms)
                }
                }
            }
            }

            selectedPosterActionTarget?.let { posterActionTarget ->
                key(posterActionTarget) {
                    val preview = posterActionTarget.preview
                    val isSaved = LibraryRepository.isSaved(preview.id, preview.type)
                    val isWatched = WatchingState.isPosterWatched(
                        watchedKeys = watchedUiState.watchedKeys,
                        item = preview,
                        fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                    )
                    val savedTitle = posterActionTarget.libraryItem ?: if (isSaved) {
                        LibraryRepository.savedItem(preview.id)?.takeIf { it.type == preview.type }
                    } else null
                    val actionProfile = activeProfileIndex ?: ProfileRepository.activeProfileId
                    val hiddenMessage = htpcText("Título ocultado das recomendações", "Hidden from recommendations")
                    val preferences = if (LocalApexBrand.current) personalHomeStore.state(actionProfile).value else null
                    val resumeCard = if (preferences != null) {
                        val history = com.apex.app.features.library.rememberLibraryHistory(
                            actionProfile, watchedUiState, fullyWatchedSeriesKeys)
                        history.card(savedTitle ?: preview.toLibraryItem(0L)).resume
                            ?.takeIf { canPlayContinueWatching(it) }
                    } else null
                    val removesFromLibrary = isSaved &&
                        (posterActionTarget.libraryItem != null || !isRemoteLibrarySource)
                    ApexPosterZoomActionOverlay(
                        imageUrl = selectedPosterAnchor?.imageUrl ?: preview.poster,
                        title = preview.name,
                        subtitle = preview.releaseInfo
                            ?.takeIf { it.isNotBlank() }
                            ?.let { formatReleaseDateForDisplay(it) }
                            ?: preview.type.replaceFirstChar { char ->
                                if (char.isLowerCase()) char.titlecase() else char.toString()
                            },
                        isWatched = isWatched,
                        anchor = selectedPosterAnchor,
                        actions = listOfNotNull(
                            resumeCard?.let { card ->
                                PosterZoomOverlayAction(
                                    icon = Icons.Default.PlayArrow,
                                    label = if (card.isNextUp) htpcText("Próximo episódio", "Next episode")
                                        else htpcText("Continuar assistindo", "Resume watching"),
                                    onSelected = { openContinueWatching(card, false, false) },
                                )
                            },
                            PosterZoomOverlayAction(
                                icon = if (isSaved) Icons.Default.DeleteOutline else Icons.Default.Add,
                                label = if (isRemoteLibrarySource && posterActionTarget.libraryItem == null) {
                                    htpcText("Gerenciar listas", "Manage lists")
                                } else if (isSaved) {
                                    stringResource(Res.string.hero_remove_from_library)
                                } else {
                                    stringResource(Res.string.hero_add_to_library)
                                },
                                isDestructive = removesFromLibrary,
                                exitAnimation = if (removesFromLibrary && !isRemoteLibrarySource) {
                                    PosterZoomOverlayExitAnimation.DISINTEGRATE
                                } else {
                                    PosterZoomOverlayExitAnimation.COLLAPSE
                                },
                                onSelected = {
                                    val libraryItem = savedTitle ?: preview.toLibraryItem(savedAtEpochMs = 0L)
                                    if (posterActionTarget.libraryItem != null) {
                                        val animationKey = posterActionTarget.libraryListKey
                                            ?.let { listKey -> librarySectionItemKey(listKey, libraryItem) }
                                        if (isRemoteLibrarySource) {
                                            coroutineScope.launch {
                                                val listKey = posterActionTarget.libraryListKey
                                                val removeMembership: suspend (Set<TrackingProviderId>) ->
                                                    TrackingMembershipApplyResult = { confirmedProviders ->
                                                    if (listKey.isNullOrBlank()) {
                                                        val currentMembership = LibraryRepository.getMembershipSnapshot(libraryItem)
                                                        LibraryRepository.applyMembershipChanges(
                                                            item = libraryItem,
                                                            desiredMembership = currentMembership.mapValues { false },
                                                            confirmedRemovalProviders = confirmedProviders,
                                                        )
                                                    } else {
                                                        LibraryRepository.removeFromList(
                                                            item = libraryItem,
                                                            listKey = listKey,
                                                            confirmedRemovalProviders = confirmedProviders,
                                                        )
                                                    }
                                                }
                                                val removeMembershipWithAnimation:
                                                    suspend (Set<TrackingProviderId>) -> TrackingMembershipApplyResult =
                                                    { confirmedProviders ->
                                                        val request = if (removesFromLibrary) {
                                                            animationKey?.let(libraryDisintegrationRequests::arm)
                                                        } else {
                                                            null
                                                        }
                                                        try {
                                                            removeMembership(confirmedProviders).also { result ->
                                                                if (result.requiresRemovalConfirmation && request != null) {
                                                                    libraryDisintegrationRequests.cancel(request)
                                                                }
                                                            }
                                                        } catch (error: Throwable) {
                                                            request?.let(libraryDisintegrationRequests::cancel)
                                                            throw error
                                                        }
                                                    }
                                                executeTrackingMembershipOperation(
                                                    operation = { removeMembershipWithAnimation(emptySet()) },
                                                    onSuccess = { result ->
                                                        if (result.requiresRemovalConfirmation) {
                                                            pendingTrackingRemoval = PendingTrackingMembershipRemoval(
                                                                itemTitle = libraryItem.name,
                                                                confirmations = result.requiredRemovalConfirmations,
                                                                retry = removeMembershipWithAnimation,
                                                                onApplied = {},
                                                                onFailure = { error ->
                                                                    ApexToastController.show(
                                                                        error.message
                                                                            ?: trackingListsUpdateFailedMessage,
                                                                    )
                                                                },
                                                            )
                                                        }
                                                    },
                                                    onFailure = { error ->
                                                        ApexToastController.show(
                                                            error.message ?: trackingListsUpdateFailedMessage,
                                                        )
                                                    },
                                                )
                                            }
                                        } else {
                                            if (removesFromLibrary) {
                                                animationKey?.let(libraryDisintegrationRequests::arm)
                                            }
                                            LibraryRepository.remove(libraryItem.id)
                                        }
                                    } else {
                                        if (!isRemoteLibrarySource) {
                                            LibraryRepository.toggleLocalSaved(libraryItem)
                                        } else {
                                            pickerItem = libraryItem
                                            pickerTitle = preview.name
                                            pickerTabs = LibraryRepository.libraryListTabs(libraryItem)
                                            pickerMembership = pickerTabs.associate { it.key to false }
                                            pickerPending = true
                                            pickerError = null
                                            showLibraryListPicker = true
                                            coroutineScope.launch {
                                                runCatching {
                                                    val snapshot = LibraryRepository.getMembershipSnapshot(libraryItem)
                                                    val tabs = LibraryRepository.libraryListTabs(libraryItem)
                                                    pickerTabs = tabs
                                                    pickerMembership = tabs.associate { tab ->
                                                        tab.key to (snapshot[tab.key] == true)
                                                    }
                                                }.onFailure { error ->
                                                    pickerError = error.message ?: getString(Res.string.trakt_lists_load_failed)
                                                }
                                                pickerPending = false
                                            }
                                        }
                                    }
                                },
                            ),
                            PosterZoomOverlayAction(
                                icon = if (isWatched) Icons.Default.CheckCircle else Icons.Default.CheckCircleOutline,
                                label = if (isWatched) {
                                    stringResource(Res.string.hero_mark_unwatched)
                                } else {
                                    stringResource(Res.string.hero_mark_watched)
                                },
                                onSelected = {
                                    coroutineScope.launch {
                                        WatchingActions.togglePosterWatched(preview)
                                    }
                                },
                            ),
                            preferences?.let { prefs ->
                                val hidden = preview.stableKey() in prefs.hiddenRecommendations
                                PosterZoomOverlayAction(
                                    icon = if (hidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    label = if (hidden) htpcText("Voltar a recomendar", "Recommend again")
                                        else htpcText("Ocultar das recomendações", "Hide from recommendations"),
                                    onSelected = {
                                        val key = preview.stableKey()
                                        val current = personalHomeStore.state(actionProfile).value
                                        if ((key in current.hiddenRecommendations) == hidden) {
                                            personalHomeStore.save(actionProfile, current.toggleTitle(key, false))
                                            if (!hidden) undoHiddenTitle(actionProfile, key, false, hiddenMessage)
                                        }
                                    },
                                )
                            },
                            preferences?.takeIf { preview.stableKey() in it.hiddenProgress }?.let { prefs ->
                                PosterZoomOverlayAction(
                                    icon = Icons.Default.Visibility,
                                    label = htpcText("Restaurar em andamento", "Restore continue watching"),
                                    onSelected = { personalHomeStore.save(actionProfile, prefs.toggleTitle(preview.stableKey(), true)) },
                                )
                            },
                        ),
                        hazeState = posterOverlayHazeState,
                        onDismissed = {
                            selectedPosterActionTarget = null
                            selectedPosterAnchor = null
                        },
                    )
                }
            }

            selectedContinueWatchingForActions?.let { item ->
                selectedContinueWatchingZoomAnchor?.let { anchor ->
                    key(item.videoId, anchor) {
                        val showManualPlayOption = streamAutoPlayEnabled && canSelectContinueWatchingStreams(item)
                        val showDetailsOption = !item.isCloudLibraryContinueWatchingItem()
                        val actionProfile = activeProfileIndex ?: ProfileRepository.activeProfileId
                        val localHide = LocalApexBrand.current && showDetailsOption
                        val hiddenMessage = htpcText("Título ocultado. Progresso mantido.", "Title hidden. Progress saved.")
                        ApexPosterZoomActionOverlay(
                            imageUrl = cloudLibraryDisplayArtworkUrl(anchor.imageUrl ?: item.poster ?: item.imageUrl),
                            title = rememberContinueWatchingTitle(item),
                            subtitle = localizedContinueWatchingSubtitle(item),
                            blurred = item.shouldBlurContinueWatchingArtwork(
                                blurUnwatchedEpisodes = continueWatchingPreferencesUiState.blurNextUp,
                                useEpisodeThumbnails = continueWatchingPreferencesUiState.useEpisodeThumbnails,
                                artworkUrl = anchor.imageUrl ?: item.poster ?: item.imageUrl,
                            ),
                            depthSurface = ApexCardDepthSurface.ContinueWatching,
                            anchor = anchor,
                            actions = buildList {
                                if (showDetailsOption) {
                                    add(
                                        PosterZoomOverlayAction(
                                            icon = Icons.Default.Info,
                                            label = stringResource(Res.string.cw_action_go_to_details),
                                            onSelected = {
                                                navController.navigate(item.toContinueWatchingDetailRoute())
                                            },
                                        ),
                                    )
                                }
                                if (showManualPlayOption) {
                                    add(
                                        PosterZoomOverlayAction(
                                            icon = Icons.Default.PlayArrow,
                                            label = stringResource(Res.string.play_manually),
                                            onSelected = { onContinueWatchingPlayManually(item) },
                                        ),
                                    )
                                }
                                if (!item.isNextUp && canPlayContinueWatching(item)) {
                                    add(
                                        PosterZoomOverlayAction(
                                            icon = Icons.Default.Replay,
                                            label = stringResource(Res.string.cw_action_start_from_beginning),
                                            onSelected = { onContinueWatchingStartFromBeginning(item) },
                                        ),
                                    )
                                }
                                if (item.canMarkWatched()) {
                                    add(
                                        PosterZoomOverlayAction(
                                            icon = Icons.Default.CheckCircle,
                                            label = stringResource(Res.string.hero_mark_watched),
                                            onSelected = { onContinueWatchingMarkWatched(item) },
                                        ),
                                    )
                                }
                                if (localHide) add(
                                    PosterZoomOverlayAction(
                                        icon = Icons.Default.VisibilityOff,
                                        label = htpcText("Ocultar sem apagar progresso", "Hide and keep progress"),
                                        onSelected = {
                                            val prefs = personalHomeStore.state(actionProfile).value
                                            val key = "${item.parentMetaType}:${item.parentMetaId}"
                                            personalHomeStore.save(actionProfile, prefs.copy(hiddenProgress = prefs.hiddenProgress + key))
                                            undoHiddenTitle(actionProfile, key, true, hiddenMessage)
                                        },
                                    ),
                                )
                                add(
                                    PosterZoomOverlayAction(
                                        icon = Icons.Default.DeleteOutline,
                                        label = stringResource(Res.string.cw_action_remove),
                                        isDestructive = true,
                                        onSelected = { onContinueWatchingRemove(item) },
                                    ),
                                )
                            },
                            hazeState = posterOverlayHazeState,
                            onDismissed = {
                                selectedContinueWatchingForActions = null
                                selectedContinueWatchingZoomAnchor = null
                            },
                        )
                    }
                }
            }

            ApexContinueWatchingActionSheet(
                item = selectedContinueWatchingForActions.takeIf { selectedContinueWatchingZoomAnchor == null },
                showManualPlayOption = streamAutoPlayEnabled &&
                    selectedContinueWatchingForActions?.let(::canSelectContinueWatchingStreams) == true,
                showDetailsOption = selectedContinueWatchingForActions?.isCloudLibraryContinueWatchingItem() != true,
                onDismiss = { selectedContinueWatchingForActions = null },
                onOpenDetails = {
                    selectedContinueWatchingForActions?.let { item ->
                        navController.navigate(item.toContinueWatchingDetailRoute())
                    }
                },
                onStartFromBeginning = selectedContinueWatchingForActions
                    ?.takeIf { !it.isNextUp && canPlayContinueWatching(it) }
                    ?.let { item -> { onContinueWatchingStartFromBeginning(item) } },
                onPlayManually = selectedContinueWatchingForActions
                    ?.let { item -> { onContinueWatchingPlayManually(item) } },
                onMarkWatched = selectedContinueWatchingForActions
                    ?.takeIf { it.canMarkWatched() }
                    ?.let { item -> { onContinueWatchingMarkWatched(item) } },
                onRemove = {
                    selectedContinueWatchingForActions?.let(onContinueWatchingRemove)
                },
            )

            TrackingListPickerDialog(
                visible = showLibraryListPicker,
                title = pickerTitle,
                tabs = pickerTabs,
                membership = pickerMembership,
                isPending = pickerPending,
                errorMessage = pickerError,
                onToggle = { listKey ->
                    pickerMembership = toggleTrackingLibraryMembership(
                        tabs = pickerTabs,
                        membership = pickerMembership,
                        key = listKey,
                    )
                },
                onDismiss = {
                    if (!pickerPending) {
                        showLibraryListPicker = false
                        pickerItem = null
                        pickerError = null
                    }
                },
                onSave = {
                    val item = pickerItem ?: return@TrackingListPickerDialog
                    coroutineScope.launch {
                        pickerPending = true
                        pickerError = null
                        val desiredMembership = pickerMembership.toMap()
                        val applyMembership: suspend (Set<TrackingProviderId>) ->
                            TrackingMembershipApplyResult = { confirmedProviders ->
                            LibraryRepository.applyMembershipChanges(
                                item = item,
                                desiredMembership = desiredMembership,
                                confirmedRemovalProviders = confirmedProviders,
                            )
                        }
                        val completeMembershipUpdate: suspend (TrackingMembershipApplyResult) -> Unit = { result ->
                            showTrackingMembershipRewriteFeedback(result)
                            showLibraryListPicker = false
                            pickerItem = null
                            pickerError = null
                        }
                        executeTrackingMembershipOperation(
                            operation = { applyMembership(emptySet()) },
                            onSuccess = { result ->
                                if (result.requiresRemovalConfirmation) {
                                    pendingTrackingRemoval = PendingTrackingMembershipRemoval(
                                        itemTitle = item.name,
                                        confirmations = result.requiredRemovalConfirmations,
                                        retry = applyMembership,
                                        onApplied = completeMembershipUpdate,
                                        onFailure = { error ->
                                            pickerError = error.message ?: trackingListsUpdateFailedMessage
                                        },
                                    )
                                } else {
                                    completeMembershipUpdate(result)
                                }
                            },
                            onFailure = { error ->
                                pickerError = error.message ?: trackingListsUpdateFailedMessage
                            },
                        )
                        pickerPending = false
                    }
                },
            )

            TrackingMembershipRemovalConfirmationHost(
                pending = pendingTrackingRemoval,
                onPendingChange = { pendingTrackingRemoval = it },
            )

            ApexStatusModal(
                title = stringResource(Res.string.app_exit_title),
                message = stringResource(Res.string.app_exit_message),
                isVisible = showExitConfirmation,
                confirmText = stringResource(Res.string.action_yes),
                dismissText = stringResource(Res.string.action_no),
                onConfirm = {
                    showExitConfirmation = false
                    platformExitApp()
                },
                onDismiss = {
                    showExitConfirmation = false
                },
            )

            ApexFloatingPrompt(
                visible = resumePromptItem != null,
                imageUrl = resumePromptItem?.poster ?: resumePromptItem?.imageUrl,
                title = resumePromptItem?.title.orEmpty(),
                subtitle = resumePromptItem?.let { localizedContinueWatchingSubtitle(it) }.orEmpty(),
                progressFraction = resumePromptItem?.progressFraction ?: 0f,
                actionLabel = stringResource(Res.string.resume_prompt_action),
                onAction = {
                    val item = resumePromptItem ?: return@ApexFloatingPrompt
                    resumePromptItem = null
                    openContinueWatching(item, false, false)
                },
                onDismiss = { resumePromptItem = null },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(15f),
            )

            sharedOpening?.Render(currentRoute is PlayerRoute, playerSettingsUiState.showPlayerLoadingStatus)

            val barVisible = LocalDesktopTvMode.current?.enabled == true && currentRoute !is PlayerRoute
            ApexToastHost(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .then(if (barVisible) Modifier.padding(top = HtpcChromeHeight) else Modifier)
                    .zIndex(20f),
            )

            if (!htpcOnly || !streamOpeningVisible) {
                ControllerMainOverlay(currentRoute, if (htpcOnly && selectedTab == htpcTab.appTab) htpcTab else null,
                    hazeState = dockHaze.takeIf { blurHints })
            }
            if (LocalDesktopTvMode.current?.enabled == true && currentRoute !is PlayerRoute &&
                currentRoute != null && !profileSwitchLoading
            ) {
                com.apex.app.features.cinema.PlatinumOverlay(
                    activePlaybackProfileId,
                    Modifier.align(Alignment.TopEnd).padding(24.dp).zIndex(25f),
                )
            }

            }
        }
}

private fun AppRoute?.drawsUnderVerticalBar(selectedTab: AppScreenTab): Boolean =
    when (this) {
        is DetailRoute, is StreamRoute, is PlayerRoute -> true
        is TabsRoute -> selectedTab == AppScreenTab.Home || selectedTab == AppScreenTab.Library
        else -> false
    }

internal fun ContinueWatchingItem.toContinueWatchingDetailRoute(): DetailRoute =
    DetailRoute(
        type = parentMetaType,
        id = parentMetaId,
        title = title,
        episodeFocus = if (isNextUp) DetailEpisodeFocus(videoId, seasonNumber, episodeNumber) else null,
    )
