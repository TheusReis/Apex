package com.nuvio.app.features.profiles

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nuvio.app.controller.ControllerDirection
import com.nuvio.app.controller.ControllerEvent
import com.nuvio.app.controller.XboxButton
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.ProfileActionBackground
import com.nuvio.app.ProfileAction
import com.nuvio.app.ProfileCardShape
import com.nuvio.app.ProfileControlFill
import com.nuvio.app.ProfileDrawerSurface
import com.nuvio.app.ProfileMuted
import com.nuvio.app.ProfileWhite
import com.nuvio.app.core.ui.DialogSurface
import com.nuvio.app.core.ui.nuvioFocusBorder
import com.nuvio.app.isDesktop
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinEntryDialog(
    profileName: String,
    onVerify: suspend (String) -> PinVerifyResult,
    onDismiss: () -> Unit,
    onVerified: ((String) -> Unit)? = null,
    onForgotPin: (() -> Unit)? = null,
) {
    val tv = LocalDesktopTvMode.current?.enabled == true
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    var focusedAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun submitDigit(digit: String) {
        if (pin.length < 4 && !isVerifying) {
            error = null
            pin += digit
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (pin.length == 4) {
                isVerifying = true
                scope.launch {
                    val result = onVerify(pin)
                    if (result.unlocked) {
                        onVerified?.invoke(pin)
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        error = result.message ?: if (result.retryAfterSeconds > 0) {
                            getString(
                                Res.string.pin_locked_try_again,
                                result.retryAfterSeconds,
                            )
                        } else {
                            getString(Res.string.pin_incorrect)
                        }
                        pin = ""
                    }
                    isVerifying = false
                }
            }
        }
    }

    fun deleteDigit() {
        if (pin.isNotEmpty() && !isVerifying) {
            pin = pin.dropLast(1)
            error = null
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    DialogSurface(
        onDismissRequest = onDismiss,
        modifier = if (tv) Modifier.widthIn(max = 340.dp) else Modifier,
        containerColor = if (tv) ProfileDrawerSurface else null,
        onControllerEvent = { focusManager, event ->
            when (event) {
                is ControllerEvent.Navigate -> {
                    val direction = when (event.direction) {
                        ControllerDirection.Left -> FocusDirection.Left
                        ControllerDirection.Right -> FocusDirection.Right
                        ControllerDirection.Up -> FocusDirection.Up
                        ControllerDirection.Down -> FocusDirection.Down
                    }
                    focusManager.moveFocus(direction)
                    true
                }
                is ControllerEvent.ButtonPressed -> when (event.button) {
                    XboxButton.A -> {
                        focusedAction?.invoke()
                        true
                    }
                    XboxButton.X -> {
                        deleteDigit()
                        true
                    }
                    XboxButton.B -> {
                        onDismiss()
                        true
                    }
                    else -> false
                }
                else -> false
            }
        },
    ) {
        LaunchedEffect(focusRequester) {
            focusRequester.requestFocus()
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val digit = event.utf16CodePoint.takeIf { it in '0'.code..'9'.code }?.toChar()?.toString()
                    when {
                        digit != null -> {
                            submitDigit(digit)
                            true
                        }
                        event.key == Key.Backspace || event.key == Key.Delete -> {
                            deleteDigit()
                            true
                        }
                        event.key == Key.Escape -> {
                            onDismiss()
                            true
                        }
                        else -> false
                    }
                }
                .then(if (isDesktop) Modifier else Modifier.focusRequester(focusRequester).focusable()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(Res.string.pin_enter),
                style = if (tv) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge,
                color = if (tv) ProfileWhite else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (tv) FontWeight.SemiBold else FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = profileName,
                style = MaterialTheme.typography.bodyLarge,
                color = if (tv) ProfileMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(if (tv) 18.dp else 28.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                repeat(4) { index ->
                    PinDot(filled = index < pin.length, hasError = error != null, tv = tv)
                }
            }

            AnimatedVisibility(
                visible = error != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Text(
                    text = error.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            Spacer(modifier = Modifier.height(if (tv) 18.dp else 28.dp))

            PinKeypad(
                initialFocusRequester = if (isDesktop) focusRequester else null,
                onFocused = { focusedAction = it },
                onDigit = ::submitDigit,
                onBackspace = ::deleteDigit,
                tv = tv,
            )

            if (tv) {
                Spacer(Modifier.height(12.dp))
                ProfileAction("tv_pin_cancel", stringResource(Res.string.action_cancel),
                    modifier = Modifier.onFocusChanged { if (it.isFocused) focusedAction = onDismiss },
                    background = ProfileActionBackground.Subtle, action = onDismiss)
            }
            if (onForgotPin != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(Res.string.pin_forgot),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .nuvioFocusBorder(RoundedCornerShape(8.dp))
                        .onFocusChanged { if (it.isFocused) focusedAction = onForgotPin }
                        .clickable(onClick = onForgotPin)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun PinDot(filled: Boolean, hasError: Boolean, tv: Boolean) {
    val color = when {
        hasError -> MaterialTheme.colorScheme.error
        tv && filled -> ProfileWhite
        tv -> ProfileMuted.copy(alpha = .65f)
        filled -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    val dotScale = remember { Animatable(1f) }
    LaunchedEffect(filled) {
        if (filled) {
            dotScale.snapTo(1.5f)
            dotScale.animateTo(
                1f,
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessHigh,
                ),
            )
        }
    }
    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = dotScale.value
                scaleY = dotScale.value
            }
            .size(if (tv) 11.dp else 16.dp)
            .clip(CircleShape)
            .then(
                if (filled) Modifier.background(color)
                else Modifier.border(2.dp, color, CircleShape)
            ),
    )
}

@Composable
private fun PinKeypad(
    initialFocusRequester: FocusRequester?,
    onFocused: (() -> Unit) -> Unit,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    tv: Boolean,
) {
    val keys = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "⌫"),
    )

    val navigating = com.nuvio.app.controller.rememberIsControllerNavigationActive()
    val keySize = if (tv) 45.dp else 64.dp
    val gap = if (tv) 8.dp else 12.dp
    val shape = if (tv) ProfileCardShape else CircleShape
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        keys.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            ) {
                row.forEach { key ->
                    if (key.isEmpty()) {
                        Spacer(modifier = Modifier.size(keySize))
                    } else {
                        val activate = if (key == "⌫") onBackspace else { { onDigit(key) } }
                        val interaction = remember { MutableInteractionSource() }
                        val hovered by interaction.collectIsHoveredAsState()
                        var focused by remember { mutableStateOf(false) }
                        val fill = when {
                            !tv -> MaterialTheme.colorScheme.surfaceVariant
                            focused && navigating -> ProfileWhite
                            hovered -> ProfileWhite.copy(alpha = .15f)
                            else -> ProfileControlFill
                        }
                        val ink = when {
                            !tv -> MaterialTheme.colorScheme.onSurface
                            focused && navigating -> ProfileDrawerSurface
                            else -> ProfileWhite
                        }
                        Box(
                            modifier = Modifier
                                .size(keySize)
                                .clip(shape)
                                .background(fill)
                                .then(if (tv) Modifier else Modifier.nuvioFocusBorder(shape))
                                .then(
                                    if (key == "5" && initialFocusRequester != null) {
                                        Modifier.focusRequester(initialFocusRequester)
                                    } else Modifier,
                                )
                                .onFocusChanged {
                                    focused = it.isFocused
                                    if (it.isFocused) onFocused(activate)
                                }
                                .clickable(interactionSource = interaction,
                                    indication = if (tv) null else LocalIndication.current, onClick = activate),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (key == "⌫") {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = stringResource(Res.string.pin_backspace),
                                    tint = ink,
                                    modifier = Modifier.size(if (tv) 19.dp else 24.dp),
                                )
                            } else {
                                Text(
                                    text = key,
                                    style = if (tv) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,
                                    color = ink,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
