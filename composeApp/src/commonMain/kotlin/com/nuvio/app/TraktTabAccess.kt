package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.trakt.TraktConnectionMode

@Composable
internal fun TraktTabAccess(
    tab: HtpcTab,
    onSettings: () -> Unit,
    onManageProfiles: () -> Unit,
    content: @Composable () -> Unit,
) {
    val auth = TraktAuthRepository
    LaunchedEffect(Unit) { auth.ensureLoaded() }
    val state by auth.uiState.collectAsStateWithLifecycle()
    if (state.mode == TraktConnectionMode.CONNECTED) {
        content()
        return
    }

    val browser = LocalUriHandler.current
    var failed by remember(state.mode) { mutableStateOf(false) }
    val pending = state.mode == TraktConnectionMode.AWAITING_APPROVAL
    val label = if (pending) htpcText("Abrir Trakt", "Open Trakt")
        else htpcText("Entrar no Trakt", "Sign in to Trakt")
    val login: () -> Unit = {
        if (!state.isLoading) {
            failed = false
            val url = auth.pendingAuthorizationUrl() ?: auth.onConnectRequested()
            if (!url.isNullOrBlank()) failed = runCatching { browser.openUri(url) }.isFailure
        }
    }
    Box(Modifier.fillMaxSize().background(ProfileBackground).padding(top = HtpcChromeHeight),
        contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(if (tab == HtpcTab.Profile) htpcText("Entre no Trakt para ver seu perfil social.", "Sign in to Trakt to view your social profile.")
                else htpcText("Entre no Trakt para acessar esta aba.", "Sign in to Trakt to access this tab."),
                style = MaterialTheme.typography.titleMedium, color = ProfileWhite, textAlign = TextAlign.Center)
            if (pending) {
                state.pendingDeviceVerificationUrl?.let { Text(it, color = ProfileWhite) }
                state.pendingDeviceUserCode?.let {
                    Text(it, style = MaterialTheme.typography.headlineMedium, color = ProfileWhite)
                }
            }
            Button(onClick = login, enabled = !state.isLoading,
                modifier = Modifier.controllerFocusable(id = "trakt_login_$tab", shape = CircleShape,
                    selectLabel = label, onSelect = login)) {
                Text(label)
            }
            if (pending) {
                TextButton(onClick = { auth.onCancelAuthorization() }) { Text(htpcText("Cancelar", "Cancel")) }
            }
            val error = if (failed) htpcText("Não foi possível abrir o navegador.", "Could not open browser.")
                else state.errorMessage
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
            if (tab == HtpcTab.Profile) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileAction("profile_settings", htpcText("Configurações", "Settings"),
                        icon = Icons.Outlined.Settings, background = ProfileActionBackground.Subtle, action = onSettings)
                    ProfileAction("profile_manage", htpcText("Gerenciar perfis", "Manage profiles"),
                        icon = Icons.Outlined.ManageAccounts, background = ProfileActionBackground.Subtle, action = onManageProfiles)
                }
            }
        }
    }
}
