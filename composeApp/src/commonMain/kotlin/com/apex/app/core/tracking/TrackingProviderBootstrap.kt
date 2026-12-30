package com.apex.app.core.tracking

import com.apex.app.features.simkl.SimklAuthRepository
import com.apex.app.features.simkl.SimklMutationRepository
import com.apex.app.features.simkl.SimklLibraryRepository
import com.apex.app.features.simkl.SimklProgressRepository
import com.apex.app.features.simkl.SimklRatings
import com.apex.app.features.simkl.SimklTrackingLibraryProvider
import com.apex.app.features.simkl.SimklTrackingProgressProvider
import com.apex.app.features.simkl.SimklWatchedSyncAdapter
import com.apex.app.features.simkl.SimklSyncRepository
import com.apex.app.features.tracking.TrackingProviderRegistry
import com.apex.app.features.mdblist.MdbListTracker
import com.apex.app.features.trakt.TraktAuthRepository
import com.apex.app.features.trakt.TraktScrobbleRepository
import com.apex.app.features.trakt.TraktTrackingLibraryProvider
import com.apex.app.features.trakt.TraktTrackingProgressProvider
import com.apex.app.features.watching.sync.TraktWatchedSyncAdapter

fun ensureTrackingProvidersRegistered() {
    MdbListTracker.register()
    TraktAuthRepository.descriptor
    TraktScrobbleRepository.ensureRegistered()
    SimklAuthRepository.descriptor
    SimklSyncRepository.state
    SimklLibraryRepository.uiState
    SimklProgressRepository.uiState
    SimklMutationRepository.ensureRegistered()
    TrackingProviderRegistry.registerLibraryProvider(TraktTrackingLibraryProvider)
    TrackingProviderRegistry.registerLibraryProvider(SimklTrackingLibraryProvider)
    TrackingProviderRegistry.registerWatchedProvider(TraktWatchedSyncAdapter)
    TrackingProviderRegistry.registerWatchedProvider(SimklWatchedSyncAdapter)
    TrackingProviderRegistry.registerProgressProvider(TraktTrackingProgressProvider)
    TrackingProviderRegistry.registerProgressProvider(SimklTrackingProgressProvider)
    TrackingProviderRegistry.registerRatingProvider(SimklRatings)
}
