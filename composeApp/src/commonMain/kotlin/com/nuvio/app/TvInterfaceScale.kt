package com.nuvio.app

import androidx.compose.runtime.staticCompositionLocalOf

internal val TvInterfaceScaleRange = 80..130

internal data class TvInterfaceScale(
    val percent: Int = 100,
    val update: (Int) -> Unit = {},
)

internal val LocalTvInterfaceScale = staticCompositionLocalOf { TvInterfaceScale() }
