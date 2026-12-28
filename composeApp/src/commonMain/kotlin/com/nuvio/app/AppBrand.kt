package com.nuvio.app

import androidx.compose.runtime.staticCompositionLocalOf

internal const val ApexName = "Apex"
internal val LocalApexBrand = staticCompositionLocalOf { false }

/** Present only while a fresh Windows installation is being set up. */
internal val LocalFinishApexSetup = staticCompositionLocalOf<(() -> Unit)?> { null }
