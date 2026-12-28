package com.nuvio.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.auth.AuthTextPrimary
import com.nuvio.app.features.auth.AuthTextSecondary
import com.nuvio.app.features.settings.TraktProviderCard
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.trakt.TraktConnectionMode
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ApexSetupScreen(guest: Boolean, onFinish: () -> Unit) {
    var artwork by rememberSaveable { mutableStateOf(false) }
    val trakt by TraktAuthRepository.uiState.collectAsStateWithLifecycle()
    key(artwork) {
        ApexSetupFrame(if (artwork) 2 else 1) {
            Text(
                stringResource(if (artwork) Res.string.apex_recommended else Res.string.apex_optional),
                color = Color(0xFFFF8252), style = MaterialTheme.typography.labelLarge,
            )
            Text(
                stringResource(if (artwork) Res.string.apex_art else Res.string.apex_history),
                color = AuthTextPrimary, style = MaterialTheme.typography.headlineLarge,
            )
            if (artwork) {
                ArtworkSetup(onBack = { artwork = false }, onFinish = onFinish)
            } else {
                val connected = trakt.mode == TraktConnectionMode.CONNECTED
                if (guest) Text(stringResource(Res.string.apex_guest), color = AuthTextSecondary)
                if (trakt.credentialsConfigured || connected) {
                    if (!connected) Text(stringResource(Res.string.apex_trakt_help), color = AuthTextSecondary)
                    TraktProviderCard(trakt, Modifier.fillMaxWidth(), setup = true)
                } else {
                    Text(stringResource(Res.string.apex_unavailable), color = AuthTextPrimary)
                }
                Button(
                    onClick = {
                        if (trakt.mode == TraktConnectionMode.AWAITING_APPROVAL) {
                            TraktAuthRepository.onCancelAuthorization()
                        }
                        artwork = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(if (connected) Res.string.apex_next else Res.string.apex_later))
                }
            }
        }
    }
}

@Composable
private fun ArtworkSetup(onBack: () -> Unit, onFinish: () -> Unit) {
    val settings by TmdbSettingsRepository.uiState.collectAsStateWithLifecycle()
    val existing = remember(settings.apiKey) { TmdbSettingsRepository.effectiveApiKey() }
    val active = settings.enabled && existing.isNotBlank()
    val scope = rememberCoroutineScope()
    val browser = LocalUriHandler.current
    val language = Locale.current.language
    var draft by remember { mutableStateOf("") }
    var customize by remember { mutableStateOf(existing.isNotBlank()) }
    var checking by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var browserFailed by remember { mutableStateOf(false) }
    Text(stringResource(Res.string.apex_tmdb), color = AuthTextSecondary)
    if (active) {
        Text(stringResource(Res.string.apex_active), color = AuthTextPrimary)
    } else if (!customize) {
        OutlinedButton(onClick = { customize = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.settings_tmdb_personal_api_key))
        }
    } else {
        if (existing.isBlank() || failed || draft.isNotEmpty()) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.trim() },
                enabled = !checking,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                label = { Text(stringResource(Res.string.apex_key)) },
            )
            TextButton(onClick = {
                browserFailed = runCatching { browser.openUri("https://www.themoviedb.org/settings/api") }.isFailure
            }) { Text(stringResource(Res.string.apex_obtain)) }
            if (browserFailed) Text(stringResource(Res.string.apex_browser), color = AuthTextPrimary)
        }
        val candidate = draft.ifBlank { existing }
        Button(
            enabled = !checking && candidate.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                checking = true
                scope.launch {
                    try {
                        failed = !TmdbService.validateApiKey(candidate)
                        if (!failed) {
                            if (draft.isNotBlank()) TmdbSettingsRepository.setApiKey(candidate)
                            if (existing.isBlank() && language == "pt" && settings.language == "en") {
                                TmdbSettingsRepository.setLanguage("pt-BR")
                            }
                            TmdbSettingsRepository.setEnabled(true)
                        }
                    } finally {
                        checking = false
                    }
                }
            },
        ) {
            Text(stringResource(if (checking) Res.string.apex_testing else Res.string.apex_test))
        }
        if (failed) Text(stringResource(Res.string.apex_invalid), color = MaterialTheme.colorScheme.error)
    }
    HorizontalDivider()
    Text(stringResource(Res.string.apex_sources), color = AuthTextSecondary)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = onBack, enabled = !checking) { Text(stringResource(Res.string.apex_back)) }
        Button(onClick = onFinish, enabled = !checking) {
            Text(stringResource(if (active) Res.string.apex_finish else Res.string.apex_skip))
        }
    }
}
