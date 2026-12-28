package com.nuvio.app

import com.nuvio.app.core.storage.DesktopStorage
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal object DesktopTvDockStorage {
    private const val preferencesKey = "preferences"
    private val store by lazy { DesktopStorage.store("nuvio_tv_dock") }
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    fun load(): TvDockPreferences {
        val stored = store.getString(preferencesKey) ?: return TvDockPreferences()
        return try {
            json.decodeFromString<TvDockPreferences>(stored)
        } catch (_: SerializationException) {
            TvDockPreferences()
        }
    }

    fun save(preferences: TvDockPreferences) {
        store.putString(preferencesKey, json.encodeToString(preferences))
    }

    fun loadInterfaceScale(): Int =
        (store.getString("interface_scale_percent")?.toIntOrNull() ?: 100).coerceIn(TvInterfaceScaleRange)

    fun saveInterfaceScale(percent: Int) {
        store.putString("interface_scale_percent", percent.coerceIn(TvInterfaceScaleRange).toString())
    }
}
