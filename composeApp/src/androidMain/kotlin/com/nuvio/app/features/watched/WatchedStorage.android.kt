package com.nuvio.app.features.watched

import android.content.Context
import android.content.SharedPreferences

actual object WatchedStorage {
    actual fun loadPlatinums(profileId: Int): String? = preferences?.getString("platinums_$profileId", null)

    actual fun savePlatinums(profileId: Int, payload: String) {
        preferences?.edit()?.putString("platinums_$profileId", payload)?.apply()
    }

    actual fun loadCinema(profileId: Int): String? = preferences?.getString("cinema_$profileId", null)

    actual fun saveCinema(profileId: Int, payload: String) {
        preferences?.edit()?.putString("cinema_$profileId", payload)?.apply()
    }

    private const val preferencesName = "nuvio_watched"
    private fun payloadKey(profileId: Int) = "watched_payload_$profileId"

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    }

    actual fun loadPayload(profileId: Int): String? =
        preferences?.getString(payloadKey(profileId), null)

    actual fun savePayload(profileId: Int, payload: String) {
        preferences
            ?.edit()
            ?.putString(payloadKey(profileId), payload)
            ?.apply()
    }
}

