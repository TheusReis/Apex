package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.format.formatReleaseDateForDisplay
import com.nuvio.app.core.i18n.localizedMediaStatusLabel
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.controller.ControllerDirection
import com.nuvio.app.controller.ControllerEvent
import com.nuvio.app.controller.TvControllerBackHint
import com.nuvio.app.core.ui.DialogSurface
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioFocusBorder
import com.nuvio.app.core.ui.tvFocusAboveHints
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.formatRuntimeForDisplay
import com.nuvio.app.isDesktop
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.launch

@Composable
fun DetailAdditionalInfoSection(
    meta: MetaDetails,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
) {
    val isSeriesLike = meta.type == "series" || meta.videos.any { it.season != null || it.episode != null }
    val title = if (isSeriesLike) {
        stringResource(Res.string.details_show_details)
    } else {
        stringResource(Res.string.details_movie_details)
    }
    val rows = buildList {
        meta.status?.let {
            add(stringResource(Res.string.details_status) to localizedMediaStatusLabel(it, isSeriesLike))
        }
        meta.releaseInfo?.let {
            add(stringResource(Res.string.details_release_info) to formatReleaseDateForDisplay(it))
        }
        formatRuntimeForDisplay(meta.runtime)?.let {
            add(stringResource(Res.string.details_runtime) to it)
        }
        meta.ageRating?.let { add(stringResource(Res.string.details_certification) to it) }
        meta.country?.let { add(stringResource(Res.string.details_origin_country) to it) }
        meta.language?.let {
            add(stringResource(Res.string.details_original_language) to it.uppercase())
        }
    }
    if (rows.isEmpty()) return

    if (LocalDesktopTvMode.current?.enabled == true) {
        TvAdditionalInfo(title, rows, modifier)
        return
    }

    DetailSection(
        title = title,
        modifier = modifier,
        showHeader = showHeader,
    ) {
        Column(
            modifier = if (isDesktop) Modifier.widthIn(max = 720.dp) else Modifier,
        ) {
            rows.forEachIndexed { index, (label, value) ->
                DetailInfoRow(
                    label = label,
                    value = value,
                    showDivider = index < rows.lastIndex,
                )
            }
        }
    }
}

@Composable
private fun TvAdditionalInfo(title: String, rows: List<Pair<String, String>>, modifier: Modifier) {
    val trigger = remember { FocusRequester() }
    var showPanel by remember { mutableStateOf(false) }
    var restoreTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(restoreTrigger) {
        if (restoreTrigger) {
            trigger.requestFocus()
            restoreTrigger = false
        }
    }
    val shape = MaterialTheme.nuvio.shapes.button
    Surface(
        onClick = { showPanel = true },
        modifier = modifier.widthIn(max = 380.dp).fillMaxWidth()
            .focusRequester(trigger).tvFocusAboveHints().nuvioFocusBorder(shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Text(
            title,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
    if (!showPanel) return

    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val panelFocus = remember { FocusRequester() }
    val scrollStep = with(LocalDensity.current) { 56.dp.toPx() }
    val closePanel = {
        showPanel = false
        restoreTrigger = true
    }
    DialogSurface(
        title = title,
        onDismissRequest = closePanel,
        onControllerEvent = { _, event ->
            when (val direction = (event as? ControllerEvent.Navigate)?.direction) {
                ControllerDirection.Up, ControllerDirection.Down -> {
                    val delta = if (direction == ControllerDirection.Up) -scrollStep else scrollStep
                    scope.launch { scroll.scrollTo((scroll.value + delta).toInt().coerceIn(0, scroll.maxValue)) }
                    true
                }
                else -> false
            }
        },
    ) {
        LaunchedEffect(panelFocus) { panelFocus.requestFocus() }
        Column(
            modifier = Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 260.dp)
                .focusRequester(panelFocus).focusable().verticalScroll(scroll),
        ) {
            rows.forEachIndexed { index, (label, value) ->
                DetailInfoRow(label, value, showDivider = index < rows.lastIndex)
            }
        }
        TvControllerBackHint(
            label = stringResource(Res.string.action_back),
            modifier = Modifier.align(Alignment.End).clickable(onClick = closePanel),
        )
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String,
    showDivider: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = if (isDesktop) {
                Arrangement.Start
            } else {
                Arrangement.SpaceBetween
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                modifier = if (isDesktop) Modifier.width(176.dp) else Modifier,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = value,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                textAlign = if (isDesktop) TextAlign.Start else TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
            )
        }
    }
}
