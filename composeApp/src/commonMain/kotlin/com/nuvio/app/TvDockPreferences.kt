package com.nuvio.app

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.Serializable

@Serializable
internal enum class TvDockStyle { Glass, DarkAcrylic, Graphite, Frosted }

@Serializable
internal enum class TvDockSize(val scale: Float) { Small(.84f), Medium(1f), Large(1.2f) }

@Serializable
internal enum class TvDockPosition { Left, Center, Right }

@Serializable
internal enum class TvDockIdleBehavior {
    Adaptive, AlwaysVisible, Minimize, Hide;

    fun showsHandle(usingController: Boolean): Boolean =
        this == Minimize || (this == Adaptive && !usingController)
}

@Serializable
internal data class TvDockPreferences(
    val style: TvDockStyle = TvDockStyle.Glass,
    val size: TvDockSize = TvDockSize.Medium,
    val position: TvDockPosition = TvDockPosition.Center,
    val idleBehavior: TvDockIdleBehavior = TvDockIdleBehavior.Adaptive,
)

internal data class TvDockConfiguration(
    val preferences: TvDockPreferences = TvDockPreferences(),
    val update: (TvDockPreferences) -> Unit = {},
)

internal val LocalTvDockConfiguration = staticCompositionLocalOf { TvDockConfiguration() }
