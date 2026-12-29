package com.nuvio.app

import com.nuvio.app.core.ui.tvDirectionalFocus
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.app.controller.ControllerFocusEngine
import com.nuvio.app.controller.isControllerNodeFocused
import com.nuvio.app.controller.rememberIsControllerNavigationActive
import com.nuvio.app.controller.RegisterControllerHandler
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.ui.LocalScreenActive
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.features.cinema.cinemaImageUrl
import androidx.compose.animation.core.*
import androidx.compose.ui.draw.alpha
import com.nuvio.app.features.cinema.FranchiseProgress
import com.nuvio.app.features.cinema.PlatinumEmblem
import com.nuvio.app.features.profiles.AvatarRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_back
import nuvio.composeapp.generated.resources.compose_nav_settings
import org.jetbrains.compose.resources.stringResource

internal val ProfileBackground = Color(0xFF0D0F11)
internal val ProfileCardSurface = Color(0xFF161617)
internal val ProfilePanelBrush = Brush.linearGradient(listOf(Color(0xFF201F23), Color(0xFF111216)))
internal val ProfileMuted = Color(0xFFBDBABD)
internal val ProfileWhite = Color(0xFFF5F2F0)
internal val ProfileCardShape = RoundedCornerShape(12.dp)
internal val ProfileFieldShape = RoundedCornerShape(24.dp)
internal val ProfileActionShape = RoundedCornerShape(16.dp)
internal val ProfileControlFill = Color.White.copy(alpha = .075f)
internal val ProfileDrawerSurface = Color(0xFF222124)
internal val ProfileDrawerShape = RoundedCornerShape(19.dp)

@Composable
internal fun SocialProfilePage(
    data: JsonObject?,
    username: String,
    name: String,
    traktAvatar: String,
    about: String,
    counts: SocialProfileCounts,
    loading: Boolean,
    message: String,
    onBack: () -> Unit,
    onTitle: (String, String, String) -> Unit,
    onSave: (suspend (ProfileDraft, ProfileDraft) -> Unit)?,
    fetchTitles: suspend (String) -> List<ProfileFavorite> = { emptyList() },
    fetchCovers: suspend (ProfileFavorite) -> List<String> = { emptyList() },
    fetchFavoriteLogo: suspend (ProfileFavorite, String) -> String? = { _, _ -> null },
    localAwards: List<FranchiseProgress> = emptyList(),
    previewAward: FranchiseProgress? = null,
    onDrawerVisibilityChanged: ((Boolean) -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
    visitorActions: (@Composable () -> Unit)? = null,
    comparison: (@Composable ColumnScope.() -> Unit)? = null,
    topChromePadding: Dp = 0.dp,
    showVisitorBack: Boolean = false,
    friendshipRanking: List<FriendshipRankEntry>? = null,
    onRankProfile: ((String) -> Unit)? = null,
    genreTimes: List<GenreTime> = emptyList(),
    cachedPhoto: SocialProfileAvatar? = null,
) {
    val demo = LocalFriendshipDemo.current
    var section by rememberSaveable { mutableStateOf(SocialProfileSection.Overview) }
    var draft by remember { mutableStateOf<ProfileDraft?>(null) }
    var original by remember { mutableStateOf<ProfileDraft?>(null) }
    var picker by remember { mutableStateOf<ProfilePicker?>(null) }
    var pickerBaseline by remember { mutableStateOf<ProfileDraft?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val prefs = data?.obj("prefs") ?: JsonObject(emptyMap())
    val current = draft ?: ProfileDraft.read(prefs)
    val editing = draft != null
    val screenActive = LocalScreenActive.current
    val drawerVisible = editing && picker != null
    val reportDrawerVisibility by rememberUpdatedState(onDrawerVisibilityChanged)
    if (drawerVisible && screenActive) {
        DisposableEffect(Unit) {
            reportDrawerVisibility?.invoke(true)
            onDispose { reportDrawerVisibility?.invoke(false) }
        }
    }
    val scope = rememberCoroutineScope()
    val avatars by AvatarRepository.avatars.collectAsState()
    val photo = (cachedPhoto ?: SocialProfileAvatar()).withPreferences(prefs)
        .copy(traktUrl = traktAvatar).photo(avatars)
    val displayName = prefs.str("name").ifBlank { name }.ifBlank { username }.ifBlank { "Meu perfil" }
    val bio = if (editing || "bio" in prefs) current.bio else about
    val medals = data.socialProfileMedals()
    val featured = medals.firstOrNull { current.pinned.isNotBlank() && it.str("name") == current.pinned }
    val localFeatured = localAwards.firstOrNull { it.name == current.pinned }
    val cardAward = previewAward.takeUnless { editing } ?: localFeatured
    val cardAwardName = cardAward?.name ?: featured?.str("name")
    val focusManager = LocalFocusManager.current
    fun openPicker(value: ProfilePicker) {
        focusManager.clearFocus(force = true)
        pickerBaseline = draft
        picker = value
    }
    val closeOrBack = {
        when {
            saving -> Unit
            picker != null -> {
                draft = pickerBaseline
                pickerBaseline = null
                picker = null
                ControllerFocusEngine.clearFocus()
            }
            editing -> { draft = null; original = null; error = "" }
            section != SocialProfileSection.Overview -> section = SocialProfileSection.Overview
            else -> onBack()
        }
    }
    RegisterControllerHandler(key = "social_profile_page", onBack = { closeOrBack(); true })

    BoxWithConstraints(Modifier.fillMaxSize().background(ProfileBackground).testTag("social_profile_page")) {
        val contentWidth = minOf(maxWidth, maxHeight * (16f / 9f))
        val sideMargin = (maxWidth - contentWidth) / 2
        val inset = (contentWidth * .048f).coerceIn(16.dp, 88.dp)
        if (showVisitorBack && loading) {
            Column(Modifier.fillMaxWidth().padding(horizontal = sideMargin + inset)
                .padding(top = topChromePadding + 4.dp).testTag("visitor_loading")) {
                LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                ProfileNavigationButton(
                    modifier = Modifier.padding(top = 10.dp),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    label = stringResource(Res.string.action_back),
                    focusId = "profile_back",
                    action = closeOrBack,
                )
            }
            return@BoxWithConstraints
        }
        val compact = contentWidth < 710.dp
        val coverHeight = (maxHeight * .61f).coerceIn(250.dp, 550.dp)
        val headerHeight = (maxHeight * .41f).coerceIn(174.dp, 365.dp)
        val cardHeight = (contentWidth * .199f).coerceIn(190.dp, 320.dp)
        val cover = profileImagePath(current.banner)
            .takeUnless { section == SocialProfileSection.Achievements }
        if (cover != null) {
            ProfileBanner(cover, current.bannerFraming, Modifier.fillMaxWidth().height(coverHeight))
            Box(Modifier.fillMaxWidth().height(coverHeight).background(Brush.horizontalGradient(
                0f to ProfileBackground, .28f to ProfileBackground.copy(alpha = .85f),
                1f to ProfileBackground.copy(alpha = .08f),
            )).background(Brush.verticalGradient(
                0f to ProfileBackground.copy(alpha = .18f), .5f to Color.Transparent, 1f to ProfileBackground,
            )))
        }
        CompositionLocalProvider(LocalScreenActive provides (screenActive && picker == null)) {
            key(section) {
                NuvioScreen(
                    modifier = Modifier.fillMaxSize().testTag("profile_content"),
                    horizontalPadding = sideMargin + inset, topPadding = topChromePadding + 4.dp, bottomPadding = 40.dp,
                    transparentBackground = true, showDesktopScrollbar = false,
                ) {
                    if (section == SocialProfileSection.Overview) {
                        item {
                            Box(Modifier.fillMaxWidth().heightIn(min = headerHeight).testTag("profile_header")) {
                                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                                if (showVisitorBack) {
                                    ProfileNavigationButton(
                                        modifier = Modifier.align(Alignment.TopStart).padding(top = 10.dp),
                                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                                        label = stringResource(Res.string.action_back),
                                        focusId = "profile_back",
                                        action = closeOrBack,
                                    )
                                } else if (topChromePadding == 0.dp) {
                                    ProfileNavigationButton(
                                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp),
                                        icon = Icons.Filled.Close,
                                        label = "Fechar",
                                        focusId = "profile_close",
                                        action = closeOrBack,
                                    )
                                }
                                if (editing && !saving) {
                                    Box(Modifier.align(Alignment.TopEnd).padding(top = 58.dp)) {
                                        ProfileAction("profile_cover", "Trocar capa", icon = Icons.Outlined.Image,
                                            background = ProfileActionBackground.Subtle) { openPicker(ProfilePicker.Cover) }
                                    }
                                }
                                Row(
                                    Modifier.align(Alignment.CenterStart).fillMaxWidth(if (compact) .74f else .62f)
                                        .padding(top = if (compact) 66.dp else 18.dp, bottom = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    val openAvatar = { openPicker(ProfilePicker.Avatar) }
                                    val photoModifier = if (editing && !saving) Modifier
                                        .controllerFocusable(id = "profile_avatar", shape = CircleShape,
                                            selectLabel = "Trocar foto", onSelect = openAvatar)
                                        .clickable(onClick = openAvatar) else Modifier
                                    val avatarSize = (contentWidth * .108f).coerceIn(64.dp, 140.dp)
                                    Box(photoModifier.size(avatarSize), contentAlignment = Alignment.Center) {
                                        Box(Modifier.matchParentSize().clip(CircleShape).background(Color(0xFF353036)),
                                            contentAlignment = Alignment.Center) {
                                            if (current.pendingPhoto != null || photo != null) NuvioAsyncImage(current.pendingPhoto ?: photo, "Foto de perfil", Modifier.fillMaxSize(), contentScale = ContentScale.Crop, desktopAnimation = com.nuvio.app.core.ui.NuvioDesktopAnimation.Always)
                                            else Text(displayName.take(if (displayName.firstOrNull()?.isHighSurrogate() == true) 2 else 1), color = ProfileWhite, style = MaterialTheme.typography.headlineMedium)
                                        }
                                        if (editing && !saving) {
                                            Icon(Icons.Outlined.CameraAlt, null, Modifier.align(Alignment.BottomEnd)
                                                .size(34.dp).background(Color(0xFF272629), CircleShape)
                                                .border(1.dp, Color.White.copy(alpha = .18f), CircleShape).padding(8.dp), tint = ProfileWhite)
                                        }
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        val nameStyle = MaterialTheme.typography.headlineLarge.let { style ->
                                            style.copy(fontSize = (style.fontSize.value - 2).sp,
                                                lineHeight = (style.lineHeight.value - 2).sp,
                                                fontWeight = FontWeight.Bold, color = ProfileWhite)
                                        }
                                        if (editing) {
                                            var styles by remember { mutableStateOf(false) }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(Modifier.weight(1f, fill = false)) {
                                                    ProfileTextField("profile_name", "Nome de exibição", current.displayName,
                                                        enabled = !saving, inline = true, fieldStyle = nameStyle) { value ->
                                                        draft = draft?.copy(displayName = profileNameInput(value, current.displayName))
                                                    }
                                                }
                                                Box {
                                                    ProfileAction("profile_name_style", "Aa", enabled = !saving) { styles = true }
                                                    DropdownMenu(expanded = styles, onDismissRequest = { styles = false }) {
                                                        ProfileLetterStyle.entries.forEach { style ->
                                                            val styled = style.applyTo(current.displayName)
                                                            DropdownMenuItem(text = { Text(style.applyTo("Aa") + "  " + style.label) },
                                                                enabled = styled.length <= 120, onClick = {
                                                                    draft = draft?.copy(displayName = styled)
                                                                    styles = false
                                                                })
                                                        }
                                                    }
                                                }
                                            }
                                        } else Text(displayName, style = nameStyle,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val identityStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 20.sp)
                                        if (username.isNotBlank()) Text("@$username", color = ProfileWhite, style = identityStyle)
                                        if (editing) {
                                            ProfileTextField("profile_bio", "Biografia", bio, enabled = !saving, inline = true,
                                                fieldStyle = identityStyle.copy(color = ProfileWhite.copy(alpha = .87f)), lines = 2) { value ->
                                                draft = draft?.copy(bio = value.replace('\n', ' ').replace('\r', ' ').take(280))
                                            }
                                        } else if (bio.isNotBlank()) {
                                            Text(bio, color = ProfileWhite.copy(alpha = .87f), style = identityStyle,
                                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            if (visitorActions != null) {
                                if (contentWidth < 500.dp) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        ProfileOverviewTitle()
                                        visitorActions()
                                    }
                                } else {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        ProfileOverviewTitle(Modifier.weight(1f))
                                        visitorActions()
                                    }
                                }
                                return@item
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ProfileOverviewTitle(Modifier.weight(1f))
                                if (saving) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                                else if (editing) {
                                    ProfileAction("profile_cancel", "Cancelar", action = closeOrBack)
                                    ProfileAction("profile_save", "Salvar", background = ProfileActionBackground.Primary) {
                                        val pending = draft
                                        val baseline = original
                                        if (!saving && pending != null && baseline != null && onSave != null) {
                                            saving = true
                                            error = ""
                                            scope.launch {
                                                try {
                                                    onSave(pending, baseline)
                                                    draft = null
                                                    original = null
                                                } catch (cancelled: CancellationException) {
                                                    throw cancelled
                                                } catch (failure: ProfileSaveException) {
                                                    error = failure.message.orEmpty()
                                                } catch (_: Exception) {
                                                    error = "Não foi possível salvar. Tente novamente."
                                                } finally {
                                                    saving = false
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    if (onSettings != null) ProfileSettingsAction(onSettings)
                                    if (onSave != null) {
                                        ProfileAction("profile_edit", "Editar perfil", icon = Icons.Outlined.Edit,
                                            background = ProfileActionBackground.Subtle) {
                                            val initial = ProfileDraft.read(prefs).let { if ("bio" in prefs) it else it.copy(bio = bio) }
                                            val editable = initial.copy(displayName = displayName)
                                            original = editable
                                            draft = editable
                                        }
                                    }
                                }
                            }
                        }
                        if (message.isNotBlank() || error.isNotBlank()) item {
                            if (message.isNotBlank()) Text(message, color = Color.LightGray)
                            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                        }
                        if (comparison != null) item {
                            ProfilePanel(Modifier.fillMaxWidth(), content = comparison)
                        }
                        item {
                            val statsCard: @Composable (Modifier) -> Unit = { modifier ->
                                ProfilePanel(modifier.testTag("profile_stats"), arrangement = Arrangement.SpaceEvenly) {
                                    ProfileStat(counts.films, "Filmes")
                                    ProfileStat(counts.episodes, "Episódios")
                                    ProfileStat(medals.count { it.str("level") == "6" }.takeIf { onSave != null || medals.isNotEmpty() }, "Platinas")
                                }
                            }
                            val awardCard: @Composable (Modifier) -> Unit = { modifier ->
                                ProfilePanel(modifier.testTag("profile_achievement")) {
                                    Text("Destaque", color = ProfileWhite, style = MaterialTheme.typography.titleMedium)
                                    Column(Modifier.fillMaxWidth().weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center) {
                                        val emblemSize = (cardHeight * .45f).coerceIn(72.dp, 125.dp)
                                        if (cardAward != null) PlatinumEmblem(cardAward, Modifier.size(emblemSize))
                                        else Icon(Icons.Outlined.EmojiEvents, null, Modifier.size(emblemSize * .70f),
                                            tint = if (featured == null) ProfileMuted.copy(alpha = .32f) else Color(0xFFE9C895))
                                        Text(cardAwardName ?: "Sem destaque",
                                            color = if (cardAwardName == null) ProfileMuted else ProfileWhite,
                                            style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (!saving) ProfileAction("profile_achievements", if (editing) "Trocar destaque" else "Ver conquistas",
                                        modifier = Modifier.align(Alignment.CenterHorizontally), trailingIcon = Icons.Outlined.ChevronRight) {
                                        if (editing) openPicker(ProfilePicker.Achievement) else section = SocialProfileSection.Achievements
                                    }
                                }
                            }
                            val favoritesCard: @Composable (Modifier) -> Unit = { modifier ->
                                ProfilePanel(modifier.testTag("profile_favorites")) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Favoritos", Modifier.weight(1f), color = ProfileWhite, style = MaterialTheme.typography.titleMedium)
                                        if (editing && !saving) ProfileAction("profile_edit_favorites", "Editar favoritos", compactHeader = true,
                                            icon = Icons.Outlined.Edit) { openPicker(ProfilePicker.Favorites) }
                                        if (!editing && current.favorites.size > PROFILE_FAVORITE_PREVIEW) {
                                            ProfileAction("profile_more_favorites", "Ver mais", compactHeader = true, trailingIcon = Icons.Outlined.ChevronRight) {
                                                section = SocialProfileSection.Favorites
                                            }
                                        }
                                    }
                                    if (current.favorites.isEmpty()) Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                        Text("Nenhum favorito adicionado.", color = ProfileMuted)
                                    }
                                    else Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        val preview = current.favorites.take(PROFILE_FAVORITE_PREVIEW)
                                        val ready = remember(preview, Locale.current.language) { mutableStateMapOf<String, Boolean>() }
                                        val reveal = preview.all { ready[it.key] == true }
                                        for (favorite in preview) key(favorite) {
                                            ProfileFavoriteCard(favorite, Modifier.weight(1f), fetchFavoriteLogo,
                                                reveal = reveal, reportReady = { ready[favorite.key] = true }, open =
                                                if (editing) ({ openPicker(ProfilePicker.Favorites) }).takeUnless { saving }
                                                else favorite.tmdbId?.let { id -> { onTitle(favorite.appType, "tmdb:$id", favorite.title) } })
                                        }
                                        repeat((PROFILE_FAVORITE_PREVIEW - current.favorites.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                                    }
                                    ProfileGenres(genreTimes)
                                }
                            }
                            if (compact) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    statsCard(Modifier.weight(1f).height(cardHeight))
                                    awardCard(Modifier.weight(1.35f).height(cardHeight))
                                }
                                favoritesCard(Modifier.fillMaxWidth().height(cardHeight))
                            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                statsCard(Modifier.weight(.91f).height(cardHeight))
                                awardCard(Modifier.weight(1.12f).height(cardHeight))
                                favoritesCard(Modifier.weight(3.32f).height(cardHeight))
                            }
                        }
                        if ((demo != null || friendshipRanking != null) && !editing) item("profile_friendship") {
                            if (demo != null) demo() else ProfileFriendshipRanking(friendshipRanking.orEmpty(), avatars, onRankProfile)
                        }
                    } else {
                        item {
                            Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                SocialButton("Voltar", action = closeOrBack)
                                Text(section.label, color = Color.White, style = MaterialTheme.typography.headlineMedium)
                            }
                        }
                        when (section) {
                            SocialProfileSection.Favorites -> current.favorites.chunked(if (compact) 2 else 4).forEach { row ->
                                item {
                                    val columns = if (compact) 2 else 4
                                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        for (favorite in row) {
                                            ProfileFavoriteCard(favorite, Modifier.weight(1f), fetchFavoriteLogo,
                                                favorite.tmdbId?.let { id -> { onTitle(favorite.appType, "tmdb:$id", favorite.title) } })
                                        }
                                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                            SocialProfileSection.Achievements -> item {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { SocialProfileAchievements(data) }
                            }
                            SocialProfileSection.Overview -> Unit
                        }
                    }
                }
            }
        }
        val openPicker = picker
        if (openPicker != null && editing) {
            ProfileEditDrawer(
                openPicker, current, medals, fetchTitles, fetchCovers,
                coverAspectRatio = (maxWidth / coverHeight).coerceAtLeast(.01f),
                close = closeOrBack,
                change = { draft = it },
                apply = { pickerBaseline = null; picker = null; ControllerFocusEngine.clearFocus() },
            )
        }
    }
}

internal class ProfileSaveException(message: String) : Exception(message)

@Composable
private fun ProfileNavigationButton(modifier: Modifier, icon: ImageVector, label: String, focusId: String, action: () -> Unit) {
    Icon(icon, label, modifier.size(42.dp)
        .controllerFocusable(id = focusId, shape = CircleShape, selectLabel = label, onSelect = action)
        .clickable(onClick = action).padding(9.dp), tint = Color.White)
}

@Composable
private fun ProfilePanel(
    modifier: Modifier,
    arrangement: Arrangement.Vertical = Arrangement.spacedBy(8.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.background(ProfilePanelBrush, ProfileCardShape).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = arrangement, content = content)
}

@Composable
private fun ProfileStat(number: Int?, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(number?.toString() ?: "—", color = ProfileWhite, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(label, color = ProfileMuted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun ProfileFavoriteCard(
    item: ProfileFavorite,
    modifier: Modifier,
    fetchLogo: suspend (ProfileFavorite, String) -> String?,
    open: (() -> Unit)?,
    reveal: Boolean = true,
    reportReady: () -> Unit = {},
) = key(item, Locale.current.language) {
    val shape = RoundedCornerShape(10.dp)
    val interactive = if (open == null) Modifier else Modifier
        .controllerFocusable(id = "profile_favorite_${item.key}", shape = shape, selectLabel = item.title, onSelect = open)
        .clickable(onClick = open)
    val language = Locale.current.language
    var backdropReady by remember { mutableStateOf(item.image == null) }
    var logoReady by remember { mutableStateOf(item.tmdbId == null) }
    var logo by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var expired by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (item.tmdbId != null) {
            try { logo = fetchLogo(item, language) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* Use the title. */ }
            logoReady = logo == null
        }
    }
    val ready = backdropReady && logoReady
    if (!ready) LaunchedEffect(Unit) { kotlinx.coroutines.delay(6500); expired = true }
    if (ready || expired) SideEffect { reportReady() }
    val visible = reveal && (ready || expired)
    Box(modifier.then(interactive).aspectRatio(16f / 9f).clip(shape).background(Color(0xFF242328))) {
        Box(Modifier.matchParentSize().alpha(if (visible) 1f else 0f)) {
            item.image?.let { path ->
                NuvioAsyncImage(cinemaImageUrl(path, "w500"), null, Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop, onSuccess = { backdropReady = true }, onError = { backdropReady = true })
            }
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                .35f to Color.Transparent, 1f to Color.Black.copy(alpha = .68f))))
            logo?.let {
                NuvioAsyncImage(model = "https://image.tmdb.org/t/p/w300$it",
                    contentDescription = item.title.takeIf { loaded },
                    modifier = Modifier.align(Alignment.BottomStart).padding(9.dp)
                        .fillMaxWidth(.65f).fillMaxHeight(.34f), alignment = Alignment.BottomStart,
                    contentScale = ContentScale.Fit,
                    onSuccess = { loaded = true; logoReady = true },
                    onError = { logoReady = true })
            }
            if (!loaded && (logoReady || expired)) Text(item.title, Modifier.align(Alignment.BottomStart).padding(9.dp),
                color = ProfileWhite, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!visible && !LocalApexVisuals.current.reduceMotion) {
            val pulse = rememberInfiniteTransition()
            val strength by pulse.animateFloat(.03f, .10f, infiniteRepeatable(tween(750), RepeatMode.Reverse))
            Box(Modifier.matchParentSize().background(Color.White.copy(alpha = strength)))
        }
    }
}

@Composable
internal fun ProfileTextField(
    id: String,
    label: String,
    value: String,
    enabled: Boolean = true,
    inline: Boolean = false,
    fieldStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium.copy(color = ProfileWhite),
    lines: Int = 1,
    submit: (() -> Unit)? = null,
    change: (String) -> Unit,
) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val engineFocus = isControllerNodeFocused(id)
    var textFocus by remember { mutableStateOf(false) }
    val shape = if (inline) RoundedCornerShape(5.dp) else ProfileFieldShape
    BasicTextField(
        value = value, onValueChange = change, enabled = enabled, singleLine = lines == 1, maxLines = lines,
        textStyle = fieldStyle,
        cursorBrush = SolidColor(ProfileWhite),
        keyboardOptions = if (submit == null) KeyboardOptions.Default else KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus(); submit?.invoke() }),
        modifier = (if (inline) Modifier.width(IntrinsicSize.Max) else Modifier.fillMaxWidth()).testTag(id).focusRequester(focus).onFocusChanged { textFocus = it.isFocused }
            .controllerFocusable(id = id, enabled = enabled, isTextInput = true, hideFocusRing = true,
                selectLabel = label, onSelect = { focus.requestFocus() })
            .semantics { contentDescription = label },
        decorationBox = { field ->
            val effectiveFocus = textFocus || engineFocus
            val container = if (inline) {
                Modifier.then(if (effectiveFocus) Modifier.border(1.dp, ProfileWhite.copy(alpha = .45f), shape) else Modifier)
            } else Modifier.background(Color.White.copy(alpha = .075f), shape)
                .border(1.dp, ProfileWhite.copy(alpha = if (effectiveFocus) .70f else .10f), shape)
            Row(if (inline) container else container.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!inline) Icon(Icons.Outlined.Search, null, Modifier.size(19.dp), tint = ProfileMuted)
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(label, color = ProfileMuted, style = fieldStyle)
                    field()
                }
                if (inline) Icon(Icons.Outlined.Edit, null, Modifier.size(16.dp), tint = ProfileMuted)
            }
        },
    )
}

internal enum class ProfileActionBackground { Clear, Subtle, Primary }

@Composable
private fun ProfileOverviewTitle(modifier: Modifier = Modifier) {
    Text("Visão geral", modifier, color = ProfileWhite,
        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun ProfileSettingsAction(onSettings: () -> Unit) {
    ProfileAction("profile_settings", stringResource(Res.string.compose_nav_settings),
        icon = Icons.Outlined.Settings, iconOnly = true,
        background = ProfileActionBackground.Subtle, action = onSettings)
}

@Composable
internal fun ProfileAction(
    id: String,
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    iconOnly: Boolean = false,
    enabled: Boolean = true,
    background: ProfileActionBackground = ProfileActionBackground.Clear,
    groupKey: String? = null,
    compactHeader: Boolean = false,
    action: () -> Unit,
) {
    val shape = if (iconOnly) RoundedCornerShape(9.dp) else ProfileActionShape
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val gameFocus by ControllerFocusEngine.focusedNodeId.collectAsState()
    var keyboardFocus by remember { mutableStateOf(false) }
    val navigating = rememberIsControllerNavigationActive()
    val focused = enabled && navigating && (gameFocus == id || (gameFocus == null && keyboardFocus))
    val ink = if (background == ProfileActionBackground.Primary) ProfileBackground else ProfileWhite
    val fill = when {
        background == ProfileActionBackground.Primary -> ProfileWhite
        hovered && enabled -> Color.White.copy(alpha = .13f)
        background == ProfileActionBackground.Subtle -> ProfileControlFill
        else -> Color.Transparent
    }
    Box(modifier.heightIn(min = if (compactHeader) 0.dp else 32.dp)
        .controllerFocusable(id = id, enabled = enabled, shape = shape, hideFocusRing = true, selectLabel = label,
            groupKey = groupKey, onSelect = action)
        .onFocusChanged { keyboardFocus = it.isFocused }
        .then(if (navigating) Modifier.tvDirectionalFocus(shape, focused) else Modifier)
        .clip(shape).background(fill)
        .border(1.dp, ProfileWhite.copy(alpha = if (background == ProfileActionBackground.Subtle) .13f else 0f), shape)
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = action)
        .then(if (iconOnly) Modifier.semantics { contentDescription = label } else Modifier)
        .padding(horizontal = if (compactHeader) 0.dp else if (iconOnly) 7.dp else 9.dp, vertical = if (compactHeader) 0.dp else 5.dp), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (icon != null) Icon(icon, null, Modifier.size(17.dp), tint = ink)
            if (!iconOnly) Text(label, color = ink.copy(alpha = if (enabled) 1f else .55f),
                style = if (compactHeader) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (trailingIcon != null) Icon(trailingIcon, null, Modifier.size(16.dp), tint = ink)
        }
    }
}
