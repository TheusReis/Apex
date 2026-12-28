package com.nuvio.app.features.watched

expect object WatchedStorage {
    fun loadPlatinums(profileId: Int): String?
    fun savePlatinums(profileId: Int, payload: String)
    fun loadCinema(profileId: Int): String?
    fun saveCinema(profileId: Int, payload: String)
    fun loadPayload(profileId: Int): String?
    fun savePayload(profileId: Int, payload: String)
}

