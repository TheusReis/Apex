package com.apex.app.core.ui

import androidx.compose.ui.Modifier
import com.apex.app.windowsTouchScroll

internal actual fun Modifier.platformTouchScroll(): Modifier = windowsTouchScroll()
