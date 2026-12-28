package com.nuvio.app.features.settings

import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import com.nuvio.app.LocalDesktopTvMode
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.ProfileBackground
import com.nuvio.app.ProfileCardSurface
import com.nuvio.app.ProfileMuted
import com.nuvio.app.ProfileWhite
import com.nuvio.app.core.ui.TvScreenBackButton
import com.nuvio.app.core.ui.LocalNuvioThemeTokens
import com.nuvio.app.core.ui.LocalTvFocusRingOwner
import com.nuvio.app.core.ui.nuvio
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_settings_page_root
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun Modifier.tvCategoryRail(enabled: Boolean): Modifier {
    if (!enabled) return this
    return verticalScroll(rememberScrollState())
}

@Composable
internal fun SettingsWorkspace(
    tv: Boolean,
    topOffset: Dp,
    onBack: (() -> Unit)?,
    backButtonModifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    if (!tv) {
        Row(Modifier.fillMaxSize(), content = content)
        return
    }
    val tokens = MaterialTheme.nuvio
    val profileTokens = tokens.copy(colors = tokens.colors.copy(
        background = ProfileBackground,
        surface = ProfileCardSurface,
        surfaceCard = ProfileCardSurface,
        textPrimary = ProfileWhite,
        textSecondary = ProfileMuted,
        textMuted = ProfileMuted,
        accent = ProfileWhite,
        onAccent = ProfileBackground,
        borderSubtle = ProfileWhite.copy(alpha = .08f),
    ))
    val focusOwner = remember { mutableStateOf<Any?>(null) }
    CompositionLocalProvider(
        LocalNuvioThemeTokens provides profileTokens,
        LocalTvFocusRingOwner provides focusOwner,
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(ProfileBackground),
            contentAlignment = Alignment.TopCenter,
        ) {
            val width = minOf(maxWidth, maxHeight * (16f / 9f))
            val inset = (width * .05f).coerceIn(14.dp, 54.dp)
            val compact = maxHeight < 480.dp
            Column(Modifier.width(width).fillMaxHeight()
                .padding(start = inset, end = inset, top = if (compact) 14.dp else topOffset.coerceIn(26.dp, 36.dp), bottom = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (onBack != null) TvScreenBackButton(onBack, backButtonModifier)
                    Text(stringResource(Res.string.compose_settings_page_root),
                        color = ProfileWhite, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(if (compact) 16.dp else 32.dp))
                Row(Modifier.fillMaxWidth().weight(1f), content = content)
            }
        }
    }
}

@Composable
internal fun TvSettingsPaneHeader(title: String) {
    Text(
        title, color = ProfileWhite, style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth().padding(start = 2.dp, top = 3.dp, bottom = 9.dp),
    )
}

// Keep Right on the last choice instead of jumping diagonally to an unrelated row.
// Left remains available at the beginning of a row to return to categories.
@Composable
internal fun Modifier.tvChoiceRow(): Modifier {
    if (LocalDesktopTvMode.current?.enabled != true) return this
    return focusProperties {
        onExit = { if (requestedFocusDirection == FocusDirection.Right) cancelFocusChange() }
    }.focusGroup()
}
