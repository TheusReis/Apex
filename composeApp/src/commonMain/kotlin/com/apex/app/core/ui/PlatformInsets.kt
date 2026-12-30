package com.apex.app.core.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal expect val apexPlatformExtraTopPadding: Dp
internal expect val apexPlatformExtraBottomPadding: Dp
internal expect val apexBottomNavigationExtraVerticalPadding: Dp
@Composable
internal expect fun apexBottomNavigationBarInsets(): WindowInsets

/** Physical display-safe top inset, excluding any enclosing native toolbar. */
@Composable
internal expect fun platformPhysicalTopInset(): Dp

@Composable
internal expect fun ResizeForKeyboard()

internal val LocalApexBottomNavigationOverlayPadding = staticCompositionLocalOf { 0.dp }

internal val LocalBottomInsetsConsumed = staticCompositionLocalOf { false }

/** CompositionLocal providing the shared [ApexNavBarScrollState] so child screens can attach the nestedScrollConnection. */
val LocalApexNavBarScrollState = staticCompositionLocalOf<ApexNavBarScrollState?> { null }

@Composable
internal fun apexSafeBottomPadding(extra: Dp = 0.dp): Dp {
	if (LocalBottomInsetsConsumed.current) return extra
	val navigationBarBottom = apexBottomNavigationBarInsets()
		.asPaddingValues()
		.calculateBottomPadding()
	return navigationBarBottom.coerceAtLeast(apexPlatformExtraBottomPadding) +
		LocalApexBottomNavigationOverlayPadding.current +
		extra
}
