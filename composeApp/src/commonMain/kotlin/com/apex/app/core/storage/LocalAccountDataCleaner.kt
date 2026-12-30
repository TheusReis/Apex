package com.apex.app.core.storage

import com.apex.app.core.build.AppFeaturePolicy
import com.apex.app.core.sync.SyncManager
import com.apex.app.core.sync.ProfileSettingsSync
import com.apex.app.core.tracking.ensureTrackingProvidersRegistered
import com.apex.app.features.addons.AddonRepository
import com.apex.app.features.catalog.CatalogRepository
import com.apex.app.features.collection.CollectionMobileSettingsRepository
import com.apex.app.features.collection.CollectionRepository
import com.apex.app.features.details.MetaDetailsRepository
import com.apex.app.features.details.MetaScreenSettingsRepository
import com.apex.app.features.home.HomeCatalogSettingsRepository
import com.apex.app.features.home.HomeRepository
import com.apex.app.features.library.LibraryRepository
import com.apex.app.features.membership.MemberAccessRepository
import com.apex.app.features.library.LibraryDisplaySettingsRepository
import com.apex.app.features.notifications.EpisodeReleaseNotificationsRepository
import com.apex.app.features.player.PlayerLaunchStore
import com.apex.app.features.player.PlayerSettingsRepository
import com.apex.app.features.p2p.P2pSettingsRepository
import com.apex.app.features.plugins.PluginRepository
import com.apex.app.features.player.SubtitleRepository
import com.apex.app.features.profiles.ProfileRepository
import com.apex.app.features.profiles.MAX_PROFILES
import com.apex.app.features.search.SearchRepository
import com.apex.app.features.servers.ServerRepository
import com.apex.app.features.settings.ThemeSettingsRepository
import com.apex.app.features.streams.StreamContextStore
import com.apex.app.features.streams.StreamBadgeSettingsRepository
import com.apex.app.features.streams.StreamLaunchStore
import com.apex.app.features.streams.StreamsRepository
import com.apex.app.features.tracking.TrackingProviderRegistry
import com.apex.app.features.tracking.TrackingSettingsRepository
import com.apex.app.core.ui.CardDepthStyleRepository
import com.apex.app.core.ui.PosterCardStyleRepository
import com.apex.app.features.usenet.UsenetRepository
import com.apex.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.apex.app.features.watchprogress.ContinueWatchingEnrichmentCache
import com.apex.app.features.watchprogress.WatchProgressRepository
import com.apex.app.features.watchprogress.WatchProgressSourceCoordinator
import com.apex.app.features.watched.WatchedRepository

internal object LocalAccountDataCleaner {
    fun wipe() {
        ensureTrackingProvidersRegistered()
        TrackingProviderRegistry.removeStoredProfiles(1..MAX_PROFILES)
        SyncManager.cancelAccountSync()
        WatchProgressSourceCoordinator.clearLocalState()
        ProfileSettingsSync.clearAccountState()
        ContinueWatchingEnrichmentCache.clearLocalState()
        WatchProgressRepository.clearLocalState()
        WatchedRepository.clearLocalState()
        LibraryRepository.runAccountStorageWipe {
            wipePlatformStorage()
        }

        ProfileRepository.clearInMemory()
        MemberAccessRepository.clearLocalState()
        AddonRepository.clearLocalState()
        ServerRepository.clearLocalState()
        if (AppFeaturePolicy.pluginsEnabled) {
            PluginRepository.clearLocalState()
        }
        HomeRepository.clear()
        HomeCatalogSettingsRepository.clearLocalState()
        MetaScreenSettingsRepository.clearLocalState()
        com.apex.app.features.shuffle.EpisodeShuffleRepository.clearLocalState()
        LibraryRepository.clearLocalState()
        LibraryDisplaySettingsRepository.clearLocalState()
        ContinueWatchingPreferencesRepository.clearLocalState()
        EpisodeReleaseNotificationsRepository.clearLocalState()
        CollectionMobileSettingsRepository.clearLocalState()
        CollectionRepository.clearLocalState()
        ThemeSettingsRepository.clearLocalState()
        PosterCardStyleRepository.clearLocalState()
        CardDepthStyleRepository.clearLocalState()
        TrackingProviderRegistry.clearLocalState()
        TrackingSettingsRepository.clearLocalState()
        PlayerSettingsRepository.clearLocalState()
        StreamBadgeSettingsRepository.clearLocalState()
        P2pSettingsRepository.clearLocalState()
        UsenetRepository.clearLocalState()
        CatalogRepository.clear()
        StreamsRepository.clear()
        MetaDetailsRepository.clear()
        SearchRepository.reset()
        SubtitleRepository.clear()
        PlayerLaunchStore.clear()
        StreamLaunchStore.clear()
        StreamContextStore.clear()
    }

    internal fun wipePlatformStorage(wipeStorage: () -> Unit = PlatformLocalAccountDataCleaner::wipe) {
        try {
            wipeStorage()
        } finally {
            ContinueWatchingEnrichmentCache.clearLocalState()
        }
    }
}

internal expect object PlatformLocalAccountDataCleaner {
    fun wipe()
}
