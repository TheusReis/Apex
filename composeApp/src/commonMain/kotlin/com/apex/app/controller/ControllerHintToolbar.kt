/*
 * Ported from NuvioDeck (https://github.com/kllakm/NuvioDeck), GPLv3.
 * Spatial focus engine and controller hint UI for 10-foot navigation.
 */
package com.apex.app.controller

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import com.apex.app.LocalDesktopTvMode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import com.apex.app.tvDockSurface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apex.app.core.ui.apex
import apex.composeapp.generated.resources.Res
import apex.composeapp.generated.resources.action_cancel
import apex.composeapp.generated.resources.action_delete
import org.jetbrains.compose.resources.stringResource

private val KeyFill = Color(0xFFE0E1E4)
private val KeyInk = Color(0xFF292B31)
internal val TvControllerHintSafeArea = 12.dp
// One row of hints, its bottom offset and clearance for the poster outline.
internal val TvFullHintInset = 56.dp

/**
 * Contextual controls for the active gamepad, anchored to the bottom right.
 * Appears with a smooth fade/slide animation only when [ControllerManager.isControllerActive] is true,
 * and hides immediately when switching back to mouse or keyboard.
 */
@Composable
fun ControllerHintToolbar(
    modifier: Modifier = Modifier,
    hideForNativePlayer: Boolean = false,
    hazeState: dev.chrisbanes.haze.HazeState? = null,
) {
    val isControllerActive by ControllerManager.isControllerActive.collectAsState()
    val screenContext by ControllerManager.screenContext.collectAsState()
    val focusedSnapshot by ControllerFocusEngine.focusedNodeSnapshot.collectAsState()

    val tvMode = LocalDesktopTvMode.current?.enabled == true
    val hints = if (tvMode) {
        if (focusedSnapshot?.id?.startsWith("pin_key_") == true) {
            listOf(
                ControllerHintItem(XboxGlyph.X, stringResource(Res.string.action_delete)),
                ControllerHintItem(XboxGlyph.B, stringResource(Res.string.action_cancel)),
            )
        } else {
            val select = com.apex.app.htpcText("Selecionar", "Select")
            val back = com.apex.app.htpcText("Voltar", "Back")
            val navigation = com.apex.app.htpcText("Navegação", "Navigation")
            val sections = com.apex.app.htpcText("Alternar abas", "Switch tabs")
            buildList {
                add(ControllerHintItem(XboxGlyph.A, select))
                focusedSnapshot?.secondaryActionLabel?.takeIf { focusedSnapshot?.hasSecondaryAction == true && it.isNotBlank() }
                    ?.let { add(ControllerHintItem(XboxGlyph.X, it)) }
                if (screenContext.screenType == ControllerScreenType.Search) {
                    add(ControllerHintItem(XboxGlyph.LB_RB, sections))
                    add(ControllerHintItem(XboxGlyph.Menu, navigation))
                }
                if (screenContext.canNavigateBack || screenContext.backLabel != null || focusedSnapshot?.zone == ControllerFocusZone.Navigation ||
                    focusedSnapshot?.zone == ControllerFocusZone.Overlay) add(ControllerHintItem(XboxGlyph.B, back))
            }
        }
    } else remember(screenContext, focusedSnapshot) {
        buildContextHints(screenContext, focusedSnapshot)
            .filter { it.glyph != XboxGlyph.A && it.glyph != XboxGlyph.DPad && it.glyph != XboxGlyph.LS }
    }

    val reduced = com.apex.app.LocalApexVisuals.current.reduceMotion
    AnimatedVisibility(
        // Hints follow the screen context, so they also appear on Compose-driven screens
        // (details, streams, settings, profile picker) where the spatial engine has no node.
        visible = isControllerActive && !hideForNativePlayer && hints.isNotEmpty(),
        enter = if (reduced) fadeIn(tween(85)) else fadeIn(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
            slideInVertically(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)) { it / 2 },
        exit = if (reduced) fadeOut(tween(75)) else fadeOut(animationSpec = tween(durationMillis = 120)) +
            slideOutVertically(animationSpec = tween(durationMillis = 140)) { it / 2 },
        modifier = modifier,
    ) {
        AnimatedContent(
            targetState = hints,
            contentAlignment = Alignment.BottomEnd,
            transitionSpec = com.apex.app.apexTransition {
                fadeIn(tween(140, delayMillis = 55)) togetherWith fadeOut(tween(85))
            },
            label = "controller_hints_content",
        ) { currentHints -> ControllerHintBar(currentHints, hazeState = hazeState) }
    }
}

private val LocalLightHints = androidx.compose.runtime.compositionLocalOf { false }

@Composable
internal fun ControllerHintBar(
    hints: List<ControllerHintItem>,
    modifier: Modifier = Modifier,
    hazeState: dev.chrisbanes.haze.HazeState? = null,
) {
    if (hints.isEmpty()) return
    val light = com.apex.app.LocalTvDockConfiguration.current.preferences.style == com.apex.app.TvDockStyle.Frosted
    FlowRow(
        modifier = modifier.tvDockSurface(hazeState).padding(horizontal = 14.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalLightHints provides light) {
            hints.forEach { item -> ControllerHintChip(item) }
        }
    }
}

internal fun buildContextHints(
    context: ControllerScreenContext,
    focused: ControllerFocusNodeSnapshot?,
): List<ControllerHintItem> {
    if (context.customHints != null && context.customHints.isNotEmpty()) {
        return context.customHints.filter { it.glyph != XboxGlyph.A && it.glyph != XboxGlyph.DPad && it.glyph != XboxGlyph.LS }
    }

    // 1. Active modal / overlay / sheet / dialog
    if (focused?.zone == ControllerFocusZone.Overlay ||
        context.screenType == ControllerScreenType.Modal ||
        context.screenType == ControllerScreenType.ModalOverlay
    ) {
        val isPinModal = focused?.id?.startsWith("pin_key_") == true || context.customHints?.any { it.actionLabel == "Enter Digit" } == true
        if (isPinModal) {
            return listOf(
                ControllerHintItem(XboxGlyph.X, "Delete"),
                ControllerHintItem(XboxGlyph.B, "Cancel"),
            )
        }
        return buildList {
            if (focused?.hasSecondaryAction == true && !focused.secondaryActionLabel.isNullOrBlank()) {
                add(ControllerHintItem(XboxGlyph.X, focused.secondaryActionLabel))
            }
            add(ControllerHintItem(XboxGlyph.B, context.backLabel ?: "Close"))
        }
    }

    // 2. Active Text Input (Search bar, URL input, etc.)
    if (focused?.isTextInput == true) {
        val keyboardOpen = PlatformVirtualKeyboard.isKeyboardActive
        return buildList {
            if (focused.hasSecondaryAction && !focused.secondaryActionLabel.isNullOrBlank()) {
                add(ControllerHintItem(XboxGlyph.X, focused.secondaryActionLabel))
            }
            add(ControllerHintItem(XboxGlyph.B, if (keyboardOpen) "Close Keyboard" else (context.backLabel ?: "Home")))
        }
    }

    // 3. Navigation Zone (Sidebar / TopBar)
    if (focused?.zone == ControllerFocusZone.Navigation) {
        return listOf(
            ControllerHintItem(XboxGlyph.LB_RB, "Tabs"),
            ControllerHintItem(XboxGlyph.B, "Content"),
        )
    }

    // 3. Screen-specific action button hints
    val xLabel = focused?.secondaryActionLabel?.takeIf { focused.hasSecondaryAction && it.isNotBlank() }
    val yLabel = focused?.tertiaryActionLabel?.takeIf { focused.hasTertiaryAction && it.isNotBlank() }

    return when (context.screenType) {
        ControllerScreenType.ProfileSelection -> buildList {
            if (xLabel != null) add(ControllerHintItem(XboxGlyph.X, xLabel))
            if (context.canNavigateBack) add(ControllerHintItem(XboxGlyph.B, "Back"))
        }

        ControllerScreenType.Home -> buildList {
            if (xLabel != null) {
                add(ControllerHintItem(XboxGlyph.X, xLabel))
            }
            add(ControllerHintItem(XboxGlyph.Y, yLabel ?: "Search"))
            add(ControllerHintItem(XboxGlyph.LB_RB, "Tabs"))
            add(ControllerHintItem(XboxGlyph.Menu, "Navigation"))
        }

        ControllerScreenType.Search -> buildList {
            add(ControllerHintItem(XboxGlyph.X, xLabel ?: "Clear Search"))
            add(ControllerHintItem(XboxGlyph.Y, yLabel ?: "Focus Search"))
            add(ControllerHintItem(XboxGlyph.LB_RB, "Tabs"))
            add(ControllerHintItem(XboxGlyph.Menu, "Navigation"))
            add(ControllerHintItem(XboxGlyph.B, "Back"))
        }

        ControllerScreenType.Library -> buildList {
            if (xLabel != null) {
                add(ControllerHintItem(XboxGlyph.X, xLabel))
            }
            add(ControllerHintItem(XboxGlyph.Y, yLabel ?: "Search"))
            add(ControllerHintItem(XboxGlyph.LB_RB, context.seasonsOrTabsLabel ?: "Tabs"))
            add(ControllerHintItem(XboxGlyph.Menu, "Navigation"))
        }

        ControllerScreenType.Settings -> buildList {
            if (xLabel != null) add(ControllerHintItem(XboxGlyph.X, xLabel))
            add(ControllerHintItem(XboxGlyph.LB_RB, "Tabs"))
            add(ControllerHintItem(XboxGlyph.Menu, "Navigation"))
            add(ControllerHintItem(XboxGlyph.B, if (context.canNavigateBack) "Back" else "Menu"))
        }

        ControllerScreenType.Catalog -> buildList {
            if (xLabel != null) add(ControllerHintItem(XboxGlyph.X, xLabel))
            if (context.hasSeasonsOrTabs) {
                add(ControllerHintItem(XboxGlyph.LB_RB, context.seasonsOrTabsLabel ?: "Switch Folder"))
            }
            add(ControllerHintItem(XboxGlyph.Menu, "Navigation"))
            add(ControllerHintItem(XboxGlyph.B, "Back"))
        }

        ControllerScreenType.Details -> buildList {
            if (xLabel != null) {
                add(ControllerHintItem(XboxGlyph.X, xLabel))
            }
            if (yLabel != null) {
                add(ControllerHintItem(XboxGlyph.Y, yLabel))
            }
            if (context.hasSeasonsOrTabs) {
                add(ControllerHintItem(XboxGlyph.LB_RB, context.seasonsOrTabsLabel ?: "Season"))
            }
            add(ControllerHintItem(XboxGlyph.B, "Back"))
        }

        ControllerScreenType.Streams -> buildList {
            add(ControllerHintItem(XboxGlyph.X, xLabel ?: "Options"))
            add(ControllerHintItem(XboxGlyph.Y, yLabel ?: "Reload"))
            if (context.hasSeasonsOrTabs) {
                add(ControllerHintItem(XboxGlyph.LB_RB, "Addon Filter"))
            }
            add(ControllerHintItem(XboxGlyph.B, "Back"))
        }

        ControllerScreenType.Player -> listOf(
            ControllerHintItem(XboxGlyph.LB_RB, "Seek 10s"),
            ControllerHintItem(XboxGlyph.X, "Audio"),
            ControllerHintItem(XboxGlyph.Y, "Subtitles"),
            ControllerHintItem(XboxGlyph.Menu, "Episodes / Info"),
            ControllerHintItem(XboxGlyph.B, "Back"),
        )

        ControllerScreenType.Modal,
        ControllerScreenType.ModalOverlay -> listOf(
            ControllerHintItem(XboxGlyph.B, "Close"),
        )
    }
}

@Composable
private fun ControllerHintChip(
    item: ControllerHintItem,
    modifier: Modifier = Modifier,
) {
    val tvMode = LocalDesktopTvMode.current?.enabled == true
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        XboxButtonGlyphBadge(glyph = item.glyph, followController = tvMode)
        Text(
            text = item.actionLabel,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.1.sp,
            ),
            color = if (LocalLightHints.current) KeyInk else Color(0xFFF2F2F5),
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
        )
    }
}

@Composable
internal fun TvControllerBackHint(
    label: String,
    modifier: Modifier = Modifier,
    hazeState: dev.chrisbanes.haze.HazeState? = null,
) {
    ControllerHintBar(listOf(ControllerHintItem(XboxGlyph.B, label)), modifier, hazeState)
}

@Composable
private fun DualSenseFaceSymbol(glyph: XboxGlyph, color: Color, modifier: Modifier) {
    val symbol = when (glyph) {
        XboxGlyph.A -> "✕"
        XboxGlyph.B -> "○"
        XboxGlyph.X -> "□"
        XboxGlyph.Y -> "△"
        else -> return
    }
    Canvas(modifier.semantics { contentDescription = symbol }) {
        val line = size.minDimension * .095f
        val radius = size.minDimension * when (glyph) {
            XboxGlyph.B -> .32f
            XboxGlyph.Y -> .30f
            else -> .26f
        }
        val stroke = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val low = center - Offset(radius, radius)
        val high = center + Offset(radius, radius)
        when (glyph) {
            XboxGlyph.A -> {
                drawLine(color, low, high, line, StrokeCap.Round)
                drawLine(color, Offset(high.x, low.y), Offset(low.x, high.y), line, StrokeCap.Round)
            }
            XboxGlyph.B -> drawCircle(color, radius = radius, style = stroke)
            XboxGlyph.X -> drawRect(color, low, Size(radius * 2f, radius * 2f), style = stroke)
            XboxGlyph.Y -> {
                val halfHeight = radius * .8660254f
                val middle = center.y
                drawPath(Path().apply {
                    moveTo(center.x, middle - halfHeight)
                    lineTo(center.x + radius, middle + halfHeight)
                    lineTo(center.x - radius, middle + halfHeight)
                    close()
                }, color, style = stroke)
            }
            else -> Unit
        }
    }
}

@Composable
private fun ControllerKey(glyph: XboxGlyph, modifier: Modifier, playStation: Boolean) {
    if (glyph == XboxGlyph.LB_RB || glyph == XboxGlyph.LT_RT) {
        val left = if (glyph == XboxGlyph.LB_RB) XboxGlyph.LB else XboxGlyph.LT
        val right = if (glyph == XboxGlyph.LB_RB) XboxGlyph.RB else XboxGlyph.RT
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            ControllerKey(left, Modifier, playStation)
            ControllerKey(right, Modifier, playStation)
        }
        return
    }

    val fill = if (LocalLightHints.current) KeyInk else KeyFill
    val ink = if (LocalLightHints.current) KeyFill else KeyInk
    if (glyph in XboxGlyph.A..XboxGlyph.Y) {
        val face = modifier.size(20.dp).background(fill, CircleShape)
        if (playStation) DualSenseFaceSymbol(glyph, ink, face)
        else Box(face, contentAlignment = Alignment.Center) {
            // Center the cap height instead of the line box, which reserves room for descenders.
            Text(glyph.label, Modifier.offset(x = if (glyph == XboxGlyph.B) (-.5).dp else 0.dp, y = (-1).dp),
                fontSize = 13.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp, color = ink, maxLines = 1)
        }
        return
    }
    val label = if (!playStation) glyph.label else when (glyph) {
        XboxGlyph.LB -> "L1"
        XboxGlyph.RB -> "R1"
        XboxGlyph.LT -> "L2"
        XboxGlyph.RT -> "R2"
        XboxGlyph.LS -> "L3"
        XboxGlyph.RS -> "R3"
        XboxGlyph.View -> "Create"
        XboxGlyph.Menu -> "Options"
        XboxGlyph.DPad -> "D-Pad"
        else -> return
    }
    val textKey = glyph in XboxGlyph.LB..XboxGlyph.RS
    Box(modifier.size(if (textKey) 24.dp else 21.dp, 20.dp), contentAlignment = Alignment.Center) {
        val key = Modifier.fillMaxSize().padding(vertical = 1.dp)
            .background(fill, RoundedCornerShape(4.dp))
        if (textKey) {
            Box(key, contentAlignment = Alignment.Center) {
                val bearing = when (label.last()) {
                    '1' -> .5.dp
                    'T', 'S' -> (-.5).dp
                    else -> 0.dp
                }
                Text(label, Modifier.offset(x = bearing, y = (-.5).dp),
                    fontSize = 11.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 0.sp, color = ink, maxLines = 1)
            }
        } else Canvas(key.semantics { contentDescription = label }) {
            val unit = size.minDimension / 18f
            fun line(x: Float, y: Float, endX: Float, endY: Float) {
                drawLine(ink, center + Offset(x, y) * unit,
                    center + Offset(endX, endY) * unit, 1.8f * unit, StrokeCap.Round)
            }
            when (glyph) {
                XboxGlyph.Menu -> for (y in listOf(-4f, 0f, 4f)) line(-6f, y, 6f, y)
                XboxGlyph.View -> if (!playStation) {
                    val box = Size(9f * unit, 7f * unit)
                    val edge = Stroke(width = 1.5f * unit)
                    drawRect(ink, center + Offset(-6.5f, -5.5f) * unit, box, style = edge)
                    val front = center + Offset(-2.5f, -1.5f) * unit
                    drawRect(fill, front, box)
                    drawRect(ink, front, box, style = edge)
                } else {
                    line(-6f, -2.5f, -3f, 2.5f)
                    line(0f, -5.5f, 0f, 1.5f)
                    line(6f, -2.5f, 3f, 2.5f)
                    line(-4f, 5.5f, 4f, 5.5f)
                }
                XboxGlyph.DPad -> repeat(4) { i ->
                    rotate(90f * i) {
                        drawPath(Path().apply {
                            moveTo(center.x, center.y - 7.5f * unit)
                            lineTo(center.x + 3.4f * unit, center.y - 3f * unit)
                            lineTo(center.x - 3.4f * unit, center.y - 3f * unit)
                            close()
                        }, ink)
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
fun XboxButtonGlyphBadge(
    glyph: XboxGlyph,
    modifier: Modifier = Modifier,
    followController: Boolean = false,
) {
    val detectedDualSense by ControllerManager.isDualSenseActive.collectAsState()
    val playStation = detectedDualSense || (!followController && LocalDesktopTvMode.current?.enabled == true)
    ControllerKey(glyph, modifier, playStation)
}
