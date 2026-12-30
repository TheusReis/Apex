package com.apex.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apex.app.controller.ControllerFocusEngine
import com.apex.app.controller.ControllerFocusZone
import com.apex.app.controller.ControllerManager
import com.apex.app.controller.RegisterControllerHandler
import com.apex.app.controller.controllerFocusable
import com.apex.app.isDesktop
import com.apex.app.ProfileAction
import com.apex.app.ProfileActionBackground
import com.apex.app.ProfileDrawerShape
import com.apex.app.ProfileDrawerSurface
import com.apex.app.ProfileWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ApexDropdownOption(
    val key: String,
    val label: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApexDropdownChip(
    title: String,
    label: String,
    selectedKey: String?,
    options: List<ApexDropdownOption>,
    enabled: Boolean = true,
    onSelected: (ApexDropdownOption) -> Unit,
    modifier: Modifier = Modifier,
    focusId: String? = null,
    fillWidth: Boolean = false,
    profileStyle: Boolean = false,
) {
    val tokens = MaterialTheme.apex
    val desktopMenu = isDesktop && !com.apex.app.controller.ControllerFocusEngine.tvSettingsActive
    var isSheetVisible by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()

    Box(modifier = modifier) {
        if (profileStyle) {
            ProfileAction(
                id = focusId ?: "dropdown_chip_$title",
                label = label,
                modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
                trailingIcon = Icons.Rounded.KeyboardArrowDown,
                enabled = enabled,
                background = ProfileActionBackground.Subtle,
                groupKey = "discover_filters",
            ) { isSheetVisible = true }
        } else Row(
            modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(tokens.shapes.compactCard)
                .background(tokens.colors.surface)
                .then(
                    if (enabled) {
                        Modifier
                            .tvPadAction { isSheetVisible = true }
                            .clickable { isSheetVisible = true }
                            .controllerFocusable(
                                id = focusId ?: "dropdown_chip_$title",
                                zone = ControllerFocusZone.Content,
                                groupKey = "discover_filters",
                                enabled = enabled,
                                selectLabel = label,
                                onSelect = { isSheetVisible = true },
                            )
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = ApexTokens.Space.s12, vertical = tokens.components.chipVerticalPadding),
            horizontalArrangement = Arrangement.spacedBy(ApexTokens.Space.s6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) tokens.colors.textPrimary else tokens.colors.textDisabled,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (fillWidth) Modifier.weight(1f) else Modifier,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(ApexTokens.Icon.sm + ApexTokens.Space.s2),
                tint = if (enabled) tokens.colors.textMuted else tokens.colors.borderDefault,
            )
        }

        if (desktopMenu) {
            DropdownMenu(
                expanded = isSheetVisible,
                onDismissRequest = { isSheetVisible = false },
                modifier = Modifier.platformTouchScroll().widthIn(min = 180.dp, max = 360.dp),
                containerColor = if (profileStyle) ProfileDrawerSurface else tokens.colors.surfacePopover,
                shape = if (profileStyle) ProfileDrawerShape else tokens.shapes.compactCard,
                tonalElevation = if (profileStyle) 0.dp else MenuDefaults.TonalElevation,
                border = if (profileStyle) BorderStroke(1.dp, ProfileWhite.copy(alpha = .11f)) else null,
            ) {
                options.forEachIndexed { index, option ->
                    DropdownMenuItem(
                        modifier = Modifier.controllerFocusable(
                            id = "dropdown_item_$index",
                            zone = ControllerFocusZone.Overlay,
                            groupKey = "dropdown_items",
                            selectLabel = option.label,
                            onSelect = {
                                onSelected(option)
                                isSheetVisible = false
                            },
                        ),
                        text = {
                            Text(
                                text = option.label,
                                style = if (profileStyle) MaterialTheme.typography.bodyMedium else LocalTextStyle.current,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingIcon = {
                            if (option.key == selectedKey) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = tokens.colors.accent,
                                    modifier = Modifier.size(tokens.icons.md),
                                )
                            }
                        },
                        onClick = {
                            onSelected(option)
                            isSheetVisible = false
                        },
                    )
                }
            }

            if (isSheetVisible) {
                // B closes the popup and returns to the chip.
                RegisterControllerHandler(
                    key = "dropdown_menu",
                    onBack = {
                        isSheetVisible = false
                        true
                    },
                )
                LaunchedEffect(isSheetVisible, options) {
                    if (!ControllerManager.isNavigationActive.value) return@LaunchedEffect
                    delay(120)
                    val selectedIndex = options.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
                    ControllerFocusEngine.requestFocus("dropdown_item_$selectedIndex", triggerScroll = false)
                }
            }
        }
    }

    if (isSheetVisible && !desktopMenu) {
        ApexDropdownOptionsSheet(
            title = title,
            options = options,
            selectedKey = selectedKey,
            sheetState = sheetState,
            onDismiss = {
                coroutineScope.launch {
                    dismissApexBottomSheet(
                        sheetState = sheetState,
                        onDismiss = { isSheetVisible = false },
                    )
                }
            },
            onSelected = { option ->
                onSelected(option)
                coroutineScope.launch {
                    dismissApexBottomSheet(
                        sheetState = sheetState,
                        onDismiss = { isSheetVisible = false },
                    )
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApexDropdownOptionsSheet(
    title: String,
    options: List<ApexDropdownOption>,
    selectedKey: String?,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onSelected: (ApexDropdownOption) -> Unit,
) {
    val tokens = MaterialTheme.apex
    ApexModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = apexSafeBottomPadding(tokens.spacing.screenHorizontal)),
        ) {
            Text(
                text = title,
                modifier = Modifier.padding(horizontal = tokens.spacing.screenHorizontal, vertical = ApexTokens.Space.s14),
                style = MaterialTheme.typography.titleLarge,
                color = tokens.colors.textPrimary,
            )
            ApexBottomSheetDivider()
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = tokens.breakpoints.largePhone)
                    .apexDesktopDragScroll(listState, Orientation.Vertical),
            ) {
                items(options) { option ->
                    ApexBottomSheetActionRow(
                        title = option.label,
                        onClick = { onSelected(option) },
                        selected = option.key == selectedKey,
                        trailingContent = {
                            if (option.key == selectedKey) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = tokens.colors.accent,
                                    modifier = Modifier.size(tokens.icons.md),
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}
