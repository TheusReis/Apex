package com.nuvio.app

import androidx.compose.runtime.staticCompositionLocalOf

internal class DesktopTvMode(
    val enabled: Boolean,
    val setEnabled: (Boolean) -> Unit,
)

internal val LocalDesktopTvMode = staticCompositionLocalOf<DesktopTvMode?> { null }
