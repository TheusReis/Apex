package com.nuvio.app.features.profiles

import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import com.nuvio.app.controller.rememberIsControllerNavigationActive
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.nuvio.app.LocalApexBrand
import com.nuvio.app.ApexSetupFrame
import com.nuvio.app.apexBackdrop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.HtpcAvatar
import com.nuvio.app.ProfileAction
import com.nuvio.app.ProfileBackground
import com.nuvio.app.ProfileCardShape
import com.nuvio.app.ProfileControlFill
import com.nuvio.app.ProfileMuted
import com.nuvio.app.ProfileWhite
import com.nuvio.app.controller.ControllerManager
import com.nuvio.app.controller.RegisterControllerHandler
import com.nuvio.app.controller.XboxButtonGlyphBadge
import com.nuvio.app.controller.XboxGlyph
import com.nuvio.app.core.ui.TvPad
import com.nuvio.app.core.ui.TvScreenBackButton
import com.nuvio.app.core.ui.tvPadAction
import com.nuvio.app.htpcText
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TvProfilePicker(
    profiles: List<NuvioProfile>,
    editMode: Boolean,
    enabled: Boolean,
    pinVisible: Boolean,
    onProfileClick: (NuvioProfile) -> Unit,
    onAdd: () -> Unit,
    onManage: () -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val addLabel = htpcText("Adicionar", "Add")
    val manageLabel = if (editMode) stringResource(Res.string.action_done) else htpcText("Gerenciar", "Manage")
    val usingController by ControllerManager.isControllerActive.collectAsState()
    val manager = LocalFocusManager.current
    val first = remember { FocusRequester() }
    val manage = remember { FocusRequester() }
    var seeded by remember { mutableStateOf(false) }
    val canAdd = profiles.size < MAX_PROFILES
    val editable = profiles.isNotEmpty()

    LaunchedEffect(enabled, pinVisible) {
        if (!enabled || pinVisible || seeded) return@LaunchedEffect
        repeat(8) {
            if (first.requestFocus()) {
                seeded = true
                return@LaunchedEffect
            }
            withFrameNanos { }
        }
    }
    if (enabled && !pinVisible) RegisterControllerHandler(
        key = "tv_profile_picker",
        onSelect = { TvPad.actions[manager]?.let { it(); true } ?: false },
        onActionX = { if (editable) { onManage(); true } else false },
        onBack = onBack?.let { back -> { back(); true } },
    )

    if (LocalApexBrand.current && profiles.isEmpty()) {
        ApexSetupFrame(0) {
            Text(htpcText("Quem está assistindo?", "Who’s watching?"),
                color = ProfileWhite, style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold)
            Text(htpcText("Crie seu primeiro perfil para salvar o que você assiste.",
                "Create your first profile to save what you watch."), color = Color(0xFFA5A5AC))
            ProfilePickerTile(addLabel, null, false, enabled, 136.dp, 104.dp, onAdd,
                Modifier.align(Alignment.CenterHorizontally).padding(top = 18.dp)
                    .testTag("tv_picker_add").focusRequester(first))
        }
        return
    }

    BoxWithConstraints(modifier.fillMaxSize().background(ProfileBackground).testTag("tv_profile_picker")) {
        if (LocalApexBrand.current) Box(Modifier.matchParentSize().apexBackdrop())
        else Box(Modifier.matchParentSize().drawBehind {
            drawRect(Brush.radialGradient(
                0f to Color(0xFF1C1C25),
                .32f to Color(0xFF191A22),
                .72f to Color(0xFF101219),
                1f to Color(0xFF0B0E13),
                radius = size.minDimension * .72f,
            ))
        })
        val frame = minOf(maxWidth, maxHeight * (16f / 9f))
        val inset = (frame * .055f).coerceIn(16.dp, 48.dp)
        val count = (profiles.size + if (canAdd) 1 else 0).coerceAtLeast(1)
        val gap = (frame * .016f).coerceIn(8.dp, 22.dp)
        val cardWidth = ((frame - inset * 2 - gap * (count - 1)) / count).coerceIn(84.dp, 136.dp)
        val avatarSize = minOf(cardWidth - 12.dp, (maxHeight * .185f).coerceIn(48.dp, 122.dp))
        val spacing = (maxHeight * .064f).coerceIn(14.dp, 46.dp)

        Column(Modifier.align(Alignment.Center).width(frame).padding(horizontal = inset)
            .padding(vertical = 64.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            Column(Modifier.width(minOf(frame - inset * 2, maxOf(430.dp, cardWidth * count + gap * (count - 1)))),
                verticalArrangement = Arrangement.spacedBy(spacing)) {
                Text(if (editMode) stringResource(Res.string.profile_manage_profiles) else htpcText("Quem está assistindo?", "Who’s watching?"),
                    modifier = Modifier.align(Alignment.CenterHorizontally), textAlign = TextAlign.Center,
                    color = ProfileWhite, style = if (frame < 650.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold)

                Row(Modifier.align(Alignment.CenterHorizontally).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(gap)) {
                    profiles.forEachIndexed { index, profile ->
                        key(profile.profileIndex) {
                            ProfilePickerTile(
                                name = profile.name.ifBlank { stringResource(Res.string.profile_label_number, profile.profileIndex) },
                                profile = profile, editing = editMode, enabled = enabled, width = cardWidth,
                                avatarSize = avatarSize, onClick = { onProfileClick(profile) },
                                modifier = Modifier.testTag("tv_picker_profile_${profile.profileIndex}")
                                    .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                                    .focusProperties { up = manage },
                            )
                        }
                    }
                    if (canAdd) {
                        ProfilePickerTile(addLabel, null, false, enabled, cardWidth, avatarSize, onAdd,
                            Modifier.testTag("tv_picker_add")
                                .then(if (profiles.isEmpty()) Modifier.focusRequester(first) else Modifier)
                                .then(if (editable) Modifier.focusProperties { up = manage } else Modifier))
                    }
                }
            }
        }
        if (editable) {
            ProfileAction("tv_picker_manage", manageLabel,
                Modifier.align(Alignment.TopEnd).padding(horizontal = 24.dp, vertical = 16.dp)
                    .focusRequester(manage).focusProperties { down = first }.tvPadAction(enabled, onManage),
                icon = Icons.Rounded.Tune, enabled = enabled, action = onManage)
        }
        if (onBack != null && enabled) {
            TvScreenBackButton(onBack, Modifier.align(Alignment.TopStart).padding(16.dp))
        }
        if (usingController && enabled && !pinVisible) {
            Row(Modifier.align(Alignment.BottomEnd).padding(horizontal = 20.dp, vertical = 12.dp)
                .background(ProfileBackground.copy(alpha = .86f), ProfileCardShape).padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfilePickerHint(XboxGlyph.A, htpcText("Selecionar", "Select"))
                if (onBack != null) ProfilePickerHint(XboxGlyph.B, stringResource(Res.string.action_back))
                if (editable) ProfilePickerHint(XboxGlyph.X, if (editMode) manageLabel else htpcText("Gerenciar", "Manage"))
            }
        }
    }
}

@Composable
private fun ProfilePickerTile(
    name: String, profile: NuvioProfile?, editing: Boolean, enabled: Boolean,
    width: Dp, avatarSize: Dp, onClick: () -> Unit, modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier.width(width).focusProperties { canFocus = enabled }.onFocusChanged { focused = it.isFocused }
            .tvPadAction(enabled, onClick)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled,
                role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val highlighted = enabled && (hovered || (focused && rememberIsControllerNavigationActive()))
        Box(Modifier.size(avatarSize + 8.dp), contentAlignment = Alignment.Center) {
            if (highlighted) Box(Modifier.matchParentSize().border(2.dp, Color(0xFFFF9959), CircleShape))
            if (profile == null) {
                Box(Modifier.size(avatarSize).background(ProfileWhite.copy(alpha = .04f), CircleShape)
                    .drawBehind {
                        val stroke = 1.dp.toPx()
                        drawCircle(ProfileMuted.copy(alpha = .42f), radius = size.minDimension / 2 - stroke,
                            style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(3.dp.toPx(), 3.dp.toPx()))))
                    }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(avatarSize / 4), tint = ProfileMuted)
                }
            } else {
                HtpcAvatar(profile, avatarSize, describe = false)
                if (editing || profile.pinEnabled) {
                    Box(Modifier.align(Alignment.BottomEnd).size(26.dp).background(ProfileBackground, CircleShape)
                        .border(1.dp, ProfileWhite.copy(alpha = .30f), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(if (editing) Icons.Rounded.Edit else Icons.Rounded.Lock,
                            if (editing) htpcText("Editar", "Edit") else htpcText("Protegido por PIN", "PIN required"), Modifier.size(14.dp), tint = ProfileWhite)
                    }
                }
            }
        }
        Text(name, color = if (highlighted) ProfileWhite else ProfileMuted,
            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProfilePickerHint(glyph: XboxGlyph, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        XboxButtonGlyphBadge(glyph, Modifier.size(16.dp), followController = true)
        Text(label, color = ProfileWhite, style = MaterialTheme.typography.bodySmall)
    }
}
