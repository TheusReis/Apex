package com.nuvio.app.features.watched

import com.nuvio.app.core.storage.DesktopStorage

actual object WatchedStorage {
    private val awards = DesktopStorage.store("nuvio_platinums")

    actual fun loadPlatinums(profileId: Int): String? = awards.getString("profile_$profileId")

    actual fun savePlatinums(profileId: Int, payload: String) {
        awards.putString("profile_$profileId", payload)
    }

    private val cinemaStore = DesktopStorage.store("nuvio_cinema")

    actual fun loadCinema(profileId: Int): String? = cinemaStore.getString("cinema_$profileId")

    actual fun saveCinema(profileId: Int, payload: String) {
        cinemaStore.putString("cinema_$profileId", payload)
    }

    private val store = DesktopStorage.store("nuvio_watched")

    actual fun loadPayload(profileId: Int): String? =
        store.getString("watched_$profileId")

    actual fun savePayload(profileId: Int, payload: String) {
        store.putString("watched_$profileId", payload)
    }
}
