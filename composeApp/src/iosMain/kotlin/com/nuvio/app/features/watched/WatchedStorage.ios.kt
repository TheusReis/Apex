package com.nuvio.app.features.watched

import platform.Foundation.NSUserDefaults

actual object WatchedStorage {
    actual fun loadPlatinums(profileId: Int): String? =
        NSUserDefaults.standardUserDefaults.stringForKey("watched_payload_platinums_$profileId")

    actual fun savePlatinums(profileId: Int, payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = "watched_payload_platinums_$profileId")
    }

    actual fun loadCinema(profileId: Int): String? =
        NSUserDefaults.standardUserDefaults.stringForKey("watched_payload_cinema_$profileId")

    actual fun saveCinema(profileId: Int, payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = "watched_payload_cinema_$profileId")
    }

    private fun payloadKey(profileId: Int) = "watched_payload_$profileId"

    actual fun loadPayload(profileId: Int): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(payloadKey(profileId))

    actual fun savePayload(profileId: Int, payload: String) {
        NSUserDefaults.standardUserDefaults.setObject(payload, forKey = payloadKey(profileId))
    }
}

