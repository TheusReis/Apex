package com.nuvio.app.features.search

import com.nuvio.app.core.ui.tvDirectionalFocus
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.TvDockIcons
import com.nuvio.app.htpcText
import com.nuvio.app.isDesktop
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.controller.ControllerFocusZone
import com.nuvio.app.controller.ControllerManager
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.ui.NuvioToastController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_search_clear
import nuvio.composeapp.generated.resources.compose_search_placeholder
import org.jetbrains.compose.resources.stringResource

internal const val DockSearchInputId = "search_input_field"
internal const val DockSearchClearId = "tv_search_clear"
internal const val DockSearchVoiceId = "tv_search_voice"

internal class DockSearchState(queryState: MutableState<String>) {
    var query by queryState
    var submission by mutableStateOf<String?>(null)
        private set
    var handledFocusRequests = 0

    fun submit() {
        submission = query.trim().takeIf { it.isNotEmpty() }
    }

    fun consumeSubmission() {
        submission = null
    }
}

@Composable
internal fun rememberDockSearchState(profileId: Int?): DockSearchState {
    val queryState = rememberSaveable(profileId) { mutableStateOf("") }
    return remember(queryState) { DockSearchState(queryState) }
}

@Composable
internal fun TvSearchInput(
    state: DockSearchState,
    width: Dp,
    scale: Float,
    ink: Color,
    edge: Color,
    focusRing: Color,
    focusRequestCount: Int,
) {
    val requester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val focusedNode by ControllerFocusEngine.focusedNodeId.collectAsState()
    var hasTextFocus by remember { mutableStateOf(false) }
    val voiceScope = rememberCoroutineScope()
    val voicePhase = remember { MutableStateFlow<DockVoicePhase?>(null) }
    val voiceLevel = remember { MutableStateFlow(0f) }
    val stopVoice = remember { MutableStateFlow(false) }
    val phase by voicePhase.collectAsState()
    var voiceJob by remember { mutableStateOf<Job?>(null) }
    val language = Locale.current.language
    val placeholder = stringResource(Res.string.compose_search_placeholder)
    val voicePlaceholder = when (phase) {
        DockVoicePhase.Preparing -> htpcText("Preparando a voz…", "Getting voice search ready…")
        DockVoicePhase.Listening -> htpcText("Ouvindo…", "Listening…")
        DockVoicePhase.Recognizing -> htpcText("Reconhecendo…", "Recognizing…")
        null -> placeholder
    }
    val voiceLabel = when (phase) {
        DockVoicePhase.Listening -> htpcText("Concluir fala", "Finish speaking")
        null -> htpcText("Buscar por voz", "Search by voice")
        else -> htpcText("Cancelar busca por voz", "Cancel voice search")
    }
    val noSpeech = htpcText("Não consegui identificar a fala. Tente novamente.", "Couldn't identify speech. Try again.")
    val micUnavailable = htpcText("Microfone indisponível.", "Microphone unavailable.")
    val voiceUnavailable = htpcText("Busca por voz indisponível. Tente novamente.", "Voice search is unavailable. Try again.")
    val textStyle = MaterialTheme.typography.bodyMedium.copy(color = ink.copy(alpha = .92f), textDirection = TextDirection.Content)
    val shape = CircleShape
    val submit = {
        state.submit()
        focusManager.clearFocus()
    }
    val toggleVoice: () -> Unit = {
        val current = voiceJob
        when {
            current != null && voicePhase.value == DockVoicePhase.Listening -> stopVoice.value = true
            current != null -> current.cancel()
            else -> {
                stopVoice.value = false
                voicePhase.value = DockVoicePhase.Preparing
                voiceJob = voiceScope.launch {
                    try {
                        val phrase = recognizeDockVoice(
                            language,
                            onPhase = { voicePhase.value = it },
                            onLevel = { voiceLevel.value = it },
                            shouldStop = { stopVoice.value },
                        ).trim().trimEnd('.', '!', '?').trimEnd()
                        if (phrase.isBlank()) {
                            NuvioToastController.show(noSpeech)
                        } else {
                            state.query = phrase
                            submit()
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: DockVoiceMicrophoneUnavailable) {
                        NuvioToastController.show(micUnavailable)
                    } catch (_: Exception) {
                        NuvioToastController.show(voiceUnavailable)
                    } finally {
                        voiceLevel.value = 0f
                        voicePhase.value = null
                        voiceJob = null
                    }
                }
            }
        }
    }
    LaunchedEffect(state, focusRequestCount) {
        if (focusRequestCount <= state.handledFocusRequests) return@LaunchedEffect
        if (ControllerManager.isControllerActive.value) {
            repeat(8) {
                withFrameNanos { }
                if (ControllerFocusEngine.requestFocus(DockSearchInputId, triggerScroll = false)) {
                    state.handledFocusRequests = focusRequestCount
                    return@LaunchedEffect
                }
            }
        } else if (requester.requestFocus()) {
            state.handledFocusRequests = focusRequestCount
        }
    }
    Row(
        modifier = Modifier.size(width, 33.dp * scale)
            .then(if (com.nuvio.app.controller.rememberIsControllerNavigationActive())
                Modifier.tvDirectionalFocus(shape, focusedNode == DockSearchInputId ||
                    (focusedNode == null && hasTextFocus), inside = true) else Modifier)
            .clip(shape)
            .border(.6.dp, if (hasTextFocus || focusedNode == DockSearchInputId) {
                focusRing.copy(alpha = minOf(focusRing.alpha, .40f))
            } else edge, shape)
            .padding(end = 2.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = state.query,
            onValueChange = {
                if (it != state.query) voiceJob?.cancel()
                state.query = it
            },
            modifier = Modifier.weight(1f)
                .testTag(DockSearchInputId)
                .focusRequester(requester)
                .onFocusChanged { hasTextFocus = it.isFocused }
                .controllerFocusable(
                    id = DockSearchInputId,
                    zone = ControllerFocusZone.Navigation,
                    groupKey = "top_nav",
                    shape = shape,
                    isTextInput = true,
                    isDefaultFocus = true,
                    hideFocusRing = true,
                    selectLabel = placeholder,
                    onMoveDown = { ControllerFocusEngine.focusFirstWithPrefix("search_card_") },
                    onSelect = { requester.requestFocus() },
                )
                .semantics { contentDescription = placeholder }
                .onPreviewKeyEvent {
                    if (it.type == KeyEventType.KeyDown && it.key == Key.Enter) {
                        voiceJob?.cancel()
                        submit()
                        true
                    } else false
                },
            singleLine = true,
            textStyle = textStyle,
            cursorBrush = SolidColor(ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = {
                voiceJob?.cancel()
                submit()
            }),
            decorationBox = { field ->
                Row(
                    Modifier.fillMaxWidth().padding(start = 10.dp * scale, end = 3.dp * scale),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp * scale),
                ) {
                    Icon(TvDockIcons.searchActive, null, Modifier.size(16.dp * scale), tint = ink.copy(alpha = .8f))
                    Box(Modifier.weight(1f)) {
                        if (state.query.isEmpty()) {
                            Text(voicePlaceholder, color = ink.copy(alpha = .66f), style = textStyle,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        field()
                    }
                }
            },
        )
        if (state.query.isNotEmpty()) {
            val label = stringResource(Res.string.compose_search_clear)
            val clear = {
                voiceJob?.cancel()
                state.query = ""
                state.consumeSubmission()
                if (ControllerManager.isNavigationActive.value) {
                    ControllerFocusEngine.requestFocus(DockSearchInputId, triggerScroll = false)
                } else {
                    requester.requestFocus()
                }
                Unit
            }
            Box(
                Modifier.size(27.dp * scale)
                    .controllerFocusable(DockSearchClearId, zone = ControllerFocusZone.Navigation,
                        groupKey = "top_nav", shape = shape, focusInside = true, selectLabel = label, onSelect = clear)
                    .clip(shape)
                    .semantics { contentDescription = label }
                    .clickable(onClick = clear),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, null, Modifier.size(14.dp * scale), tint = ink.copy(alpha = .74f))
            }
        }
        if (isDesktop) {
            Box(
                Modifier.size(29.dp * scale)
                    .controllerFocusable(DockSearchVoiceId, zone = ControllerFocusZone.Navigation,
                        groupKey = "top_nav", shape = shape, focusInside = true, selectLabel = voiceLabel, onSelect = toggleVoice)
                    .clip(shape)
                    .clickable(role = Role.Button, onClick = toggleVoice)
                    .semantics { contentDescription = voiceLabel },
                contentAlignment = Alignment.Center,
            ) {
                if (phase == DockVoicePhase.Listening) {
                    DockVoiceWaveform(voiceLevel, ink, Modifier.size(17.dp * scale))
                } else {
                    Icon(Icons.Rounded.Mic, null, Modifier.size(16.dp * scale), tint = ink.copy(alpha = .84f))
                }
            }
        }
    }
}

@Composable
private fun DockVoiceWaveform(level: StateFlow<Float>, ink: Color, modifier: Modifier) {
    val peak by level.collectAsState()
    val heightMultiplier by animateFloatAsState(peak, tween(90), label = "dock_voice_level")
    Canvas(modifier) {
        for (bar in 0..4) {
            val x = size.width * (.1f + bar * .2f)
            val profile = 1f - .24f * kotlin.math.abs(bar - 2)
            val halfHeight = size.height * (.09f + .36f * heightMultiplier * profile)
            drawLine(ink, Offset(x, center.y - halfHeight), Offset(x, center.y + halfHeight),
                strokeWidth = size.width * .085f, cap = StrokeCap.Round)
        }
    }
}
