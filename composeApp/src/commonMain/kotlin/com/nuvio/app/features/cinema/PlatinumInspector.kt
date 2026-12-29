package com.nuvio.app.features.cinema

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.controller.*
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.htpcText
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlatinumInspector(
    items: List<FranchiseProgress>,
    start: Int,
    sampleIds: Set<Int>,
    onOpenCollection: (Int) -> Unit,
    close: () -> Unit,
) {
    var current by remember(start) { mutableStateOf(start) }
    val index = items.indexOfFirst { it.id == current }
    if (index < 0 || items.none { it.id == start }) {
        LaunchedEffect(Unit) { close() }
        return
    }
    val item = items[index]
    val rank = remember(item) { item.medalRank ?: MedalRank.Silver }
    val art = remember(item.id) { inspectionArt(item.id) }
    val hasCollection = item.id !in sampleIds
    val openCollection = { onOpenCollection(item.id) }
    fun step(delta: Int): Boolean {
        current = items[(index + delta + items.size) % items.size].id
        return true
    }
    RegisterControllerHandler(key = "inspect_platinum", onBack = { close(); true },
        onActionX = { true }, onActionY = { if (hasCollection) openCollection(); true })
    PlatformBackHandler(enabled = true) { close() }
    LaunchedEffect(Unit) {
        repeat(8) {
            withFrameNanos { }
            if (ControllerFocusEngine.requestFocus("platinum_viewer")) return@LaunchedEffect
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().testTag("inspector")
        .background(Color(0xFF0B0B0D))
        .background(Brush.radialGradient(listOf(art.color.copy(alpha = .17f), Color.Transparent)))
        .controllerFocusable(id = "platinum_viewer", zone = ControllerFocusZone.Overlay,
            isDefaultFocus = true, hideFocusRing = true,
            onMoveLeft = { step(-1) }, onMoveRight = { step(1) },
            onMoveUp = { true }, onMoveDown = {
                if (hasCollection) ControllerFocusEngine.requestFocus("platinum_collection", triggerScroll = false)
                true
            },
            onAnalogMotion = { _, _ -> }, // Keep the shelf behind this overlay stationary.
            selectLabel = stringResource(Res.string.inspect_back), onSelect = close), contentAlignment = Alignment.Center) {
        val chromeHeight = if (hasCollection) 180.dp else 136.dp
        val diameter = minOf(maxWidth * .74f, maxHeight * .64f, (maxHeight - chromeHeight).coerceAtLeast(80.dp))
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TrophyAction(XboxGlyph.B, stringResource(Res.string.inspect_back), onClick = close)
            Text("${index + 1}   /   ${items.size}", color = Color.LightGray)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            key(item.id) {
                val cycle = if (com.nuvio.app.LocalApexVisuals.current.reduceMotion) null else rememberInfiniteTransition(label = "inspection").animateFloat(0f, 1f,
                    infiniteRepeatable(tween(12000, easing = LinearEasing)), label = "art")
                if (hasLivingScene(item.id)) {
                    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
                        CollectionMedal(item.id, Modifier.size(diameter * .94f), 1f, 1f, cycle, rank)
                    }
                } else {
                    PlatinumEmblem(item, Modifier.size(diameter).drawWithContent {
                        drawContent()
                        if (cycle != null) drawInspection(art, cycle.value, rank)
                    })
                }
            }
            Text(item.name, Modifier.padding(horizontal = 30.dp), color = Color.White,
                style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.medalCaption(), color = Color.LightGray, style = MaterialTheme.typography.bodyMedium)
            if (hasCollection) {
                Spacer(Modifier.height(10.dp))
                val collectionLabel = htpcText("Ver conteúdo", "View content")
                TrophyAction(XboxGlyph.Y, collectionLabel, Modifier.controllerFocusable(
                    id = "platinum_collection",
                    zone = ControllerFocusZone.Overlay,
                    shape = CircleShape,
                    selectLabel = collectionLabel,
                    onSelect = openCollection,
                    onMoveUp = { ControllerFocusEngine.requestFocus("platinum_viewer", triggerScroll = false) },
                ), onClick = openCollection)
            }
        }
        if (items.size > 1) {
            listOf(-1, 1).forEach { delta ->
                val left = delta < 0
                Icon(if (left) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    stringResource(if (left) Res.string.inspect_previous else Res.string.inspect_next),
                    Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal = 16.dp).size(48.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = .08f)).clickable { step(delta) }.padding(9.dp),
                    tint = Color.White)
            }
        }
    }
}
