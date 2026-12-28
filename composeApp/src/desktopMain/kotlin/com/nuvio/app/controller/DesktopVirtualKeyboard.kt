package com.nuvio.app.controller

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.settings.ThemeSettingsRepository
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.text.input.CommitTextCommand
import androidx.compose.ui.text.input.DeleteSurroundingTextInCodePointsCommand
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.SetSelectionCommand
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.core.ui.ComposePopupFocus
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_done
import nuvio.composeapp.generated.resources.keyboard_space_key
import org.jetbrains.compose.resources.stringResource

internal fun moveTvKeyboardFocus(
    row: Int,
    column: Int,
    rowSizes: List<Int>,
    direction: ControllerDirection,
): Pair<Int, Int> = when (direction) {
    ControllerDirection.Up -> (row - 1).coerceAtLeast(0).let { it to column.coerceAtMost(rowSizes[it] - 1) }
    ControllerDirection.Down -> (row + 1).coerceAtMost(rowSizes.lastIndex).let { it to column.coerceAtMost(rowSizes[it] - 1) }
    ControllerDirection.Left -> row to (column - 1).coerceAtLeast(0)
    ControllerDirection.Right -> row to (column + 1).coerceAtMost(rowSizes[row] - 1)
}

@OptIn(ExperimentalComposeUiApi::class)
private class DesktopVirtualKeyboard : PlatformVirtualKeyboard.Delegate {
    private val letterRows = listOf("1234567890", "qwertyuiop", "asdfghjkl", "zxcvbnmçãõ")
    private val symbolRows = listOf("@#\$%&*-_+=", "áàâéêíóôúü", "/\\:;!?.,~|", "[]{}()<>'\"")
    private val controls = listOf("⇧", "#+=", "␣", "←", "→", "⌫", "✓")
    private var input: PlatformTextInputMethodRequest? = null
    override val hasActiveTextInput: Boolean get() = input != null
    private var pendingUntil = 0L
    private var symbols by mutableStateOf(false)
    private var shifted by mutableStateOf(false)
    private var selection by mutableStateOf(0 to 0)
    override var isKeyboardActive by mutableStateOf(false)
        private set

    val interceptor = PlatformTextInputInterceptor { request, next ->
        input = request
        if (System.nanoTime() < pendingUntil) show(fromAutoFocus = true)
        try {
            next.startInputMethod(request)
        } finally {
            if (input === request) {
                input = null
                hide()
            }
        }
    }

    override fun show(fromAutoFocus: Boolean) {
        if (input == null) {
            pendingUntil = System.nanoTime() + 500_000_000L
            return
        }
        pendingUntil = 0
        symbols = false
        shifted = false
        selection = 1 to 0
        isKeyboardActive = true
    }

    override fun hide() {
        pendingUntil = 0
        isKeyboardActive = false
    }

    override fun handleEvent(event: ControllerEvent): Boolean {
        if (!isKeyboardActive) {
            val button = (event as? ControllerEvent.ButtonPressed)?.button
            if (input == null || button != XboxButton.A) return false
            if (ComposePopupFocus.active == null &&
                ControllerFocusEngine.focusedNodeSnapshot.value?.isTextInput == false
            ) return false
            show(fromAutoFocus = false)
            return true
        }
        when (event) {
            is ControllerEvent.Navigate -> {
                val (row, column) = selection
                selection = moveTvKeyboardFocus(row, column, keys().map { it.size }, event.direction)
            }
            is ControllerEvent.ButtonPressed -> when (event.button) {
                XboxButton.A -> activate(keys()[selection.first][selection.second])
                XboxButton.B -> hide()
                XboxButton.X -> activate("⌫")
                XboxButton.Y -> activate("⇧")
                else -> Unit
            }
            else -> Unit
        }
        return true
    }

    private fun keys(): List<List<String>> {
        val rows = if (symbols) symbolRows else letterRows
        return rows.map { line ->
            line.map { char -> if (shifted) char.uppercase() else char.toString() }
        } + listOf(controls)
    }

    private fun activate(key: String) {
        val field = input ?: return
        when (key) {
            "⇧" -> shifted = !shifted
            "#+=" -> symbols = !symbols
            "✓" -> {
                hide()
                val action = field.imeOptions.imeAction
                if (action != ImeAction.Default && action != ImeAction.None) field.onImeAction?.invoke(action)
            }
            "⌫" -> {
                val command = if (field.value().selection.collapsed) {
                    DeleteSurroundingTextInCodePointsCommand(1, 0)
                } else CommitTextCommand("", 1)
                field.onEditCommand(listOf(command))
            }
            "←", "→" -> {
                val value = field.value()
                val anchor = if (key == "←") value.selection.min else value.selection.max
                val index = if (!value.selection.collapsed) anchor else if (key == "←" && anchor > 0) {
                    value.text.offsetByCodePoints(anchor, -1)
                } else if (key == "→" && anchor < value.text.length) {
                    value.text.offsetByCodePoints(anchor, 1)
                } else anchor
                field.onEditCommand(listOf(SetSelectionCommand(index, index)))
            }
            else -> {
                field.onEditCommand(listOf(CommitTextCommand(if (key == "␣") " " else key, 1)))
                shifted = false
            }
        }
    }

    @Composable
    fun Content() {
        if (!isKeyboardActive) return
        val tvMode = LocalDesktopTvMode.current?.enabled == true
        val windowSize = LocalWindowInfo.current.containerSize
        val scale = if (tvMode && windowSize.width > 0 && windowSize.height > 0) {
            with(LocalDensity.current) {
                minOf(windowSize.width.toDp() / 1600.dp, windowSize.height.toDp() / 900.dp).coerceIn(0.5f, 2.4f)
            }
        } else 1f
        val panelWidth = if (tvMode) 1040.dp * scale else 760.dp
        val keyHeight = if (tvMode) 60.dp * scale else 44.dp
        val gap = if (tvMode) 8.dp * scale else 6.dp
        Popup(
            alignment = Alignment.BottomCenter,
            properties = PopupProperties(focusable = false, dismissOnClickOutside = false),
        ) {
            val theme by ThemeSettingsRepository.selectedTheme.collectAsState()
            val custom by ThemeSettingsRepository.customThemeColors.collectAsState()
            NuvioTheme(appTheme = theme, customThemeColors = custom, darkTheme = true, desktopUiScale = 1f) {
                val colors = MaterialTheme.colorScheme
                val panel = lerp(colors.background, Color.White, .055f)
                Surface(
                    modifier = Modifier.padding(16.dp * scale).widthIn(max = panelWidth).fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp * scale),
                    color = panel,
                    contentColor = colors.onSurface,
                    border = BorderStroke(1.dp, colors.onSurface.copy(alpha = .13f)),
                    shadowElevation = 10.dp,
                ) {
                    Column(Modifier.padding(14.dp * scale), verticalArrangement = Arrangement.spacedBy(gap)) {
                        keys().forEachIndexed { row, keys ->
                            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                keys.forEachIndexed { column, key ->
                                    val focused = selection == (row to column)
                                    val control = row == letterRows.size
                                    val toggled = (key == "⇧" && shifted) || (key == "#+=" && symbols)
                                    val shape = RoundedCornerShape(if (control) 28.dp * scale else 14.dp * scale)
                                    val accent = colors.primary
                                    val fill = when {
                                        focused -> accent
                                        toggled || key == "✓" -> lerp(panel, accent, .19f)
                                        control -> lerp(panel, Color.White, .12f)
                                        else -> lerp(panel, Color.White, .065f)
                                    }
                                    Surface(
                                        modifier = Modifier.weight(if (key == "␣") 2f else if (key == "✓") 1.45f else 1f)
                                            .heightIn(min = keyHeight).drawBehind {
                                                if (focused) {
                                                    val radius = size.maxDimension * .72f
                                                    drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .28f),
                                                        Color.Transparent), radius = radius), radius)
                                                }
                                            },
                                        color = fill,
                                        contentColor = if (focused) colors.onPrimary else colors.onSurface,
                                        shape = shape,
                                        border = if (toggled && !focused) BorderStroke(1.dp, accent) else null,
                                    ) {
                                        Box(
                                            modifier = Modifier.clickable { activate(key) }.padding(6.dp * scale),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = when {
                                                    key == "✓" -> stringResource(Res.string.action_done)
                                                    key == "#+=" && symbols -> "ABC"
                                                    key == "␣" -> stringResource(Res.string.keyboard_space_key)
                                                    else -> key
                                                },
                                                fontWeight = if (focused || control) FontWeight.SemiBold else FontWeight.Medium,
                                                fontSize = if (tvMode) ((if (control) 19 else 22) * scale).sp else TextUnit.Unspecified,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DesktopVirtualKeyboardHost(content: @Composable () -> Unit) {
    val keyboard = remember { DesktopVirtualKeyboard() }
    DisposableEffect(keyboard) {
        PlatformVirtualKeyboard.delegate = keyboard
        onDispose { PlatformVirtualKeyboard.delegate = null }
    }
    InterceptPlatformTextInput(keyboard.interceptor) { content() }
    keyboard.Content()
}
