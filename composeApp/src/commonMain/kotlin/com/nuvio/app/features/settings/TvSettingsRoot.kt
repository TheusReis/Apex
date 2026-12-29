package com.nuvio.app.features.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import com.nuvio.app.features.home.personalHomeStore
import com.nuvio.app.features.profiles.ProfileRepository
import androidx.compose.ui.graphics.vector.ImageVector
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.htpcText
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun VisualControls(value: com.nuvio.app.ApexVisuals, save: (com.nuvio.app.ApexVisuals) -> Unit) {
    SettingsSection(htpcText("Aparência neste perfil", "Appearance for this profile"), true) {
        SettingsGroup(true) {
            SettingsSwitchRow(htpcText("Reduzir movimento", "Reduce motion"),
                htpcText("Reduz os deslocamentos e o zoom ao navegar.", "Limit sliding and zooming while browsing."),
                value.reduceMotion, isTablet = true) { save(value.copy(reduceMotion = it)) }
            SettingsGroupDivider(true)
            SettingsSwitchRow(htpcText("Barra de navegação opaca", "Opaque navigation bar"),
                htpcText("Mantém o fundo da barra sólido sobre as imagens.", "Keep a solid bar over artwork."),
                value.solidDock, isTablet = true) { save(value.copy(solidDock = it)) }
            SettingsGroupDivider(true)
            SettingsSwitchRow(htpcText("Prévias ao passar o mouse", "Hover previews"),
                htpcText("Mostra prévias flutuantes nos cartões compatíveis.", "Show floating previews on supported cards."),
                value.hoverPreviews, isTablet = true) { save(value.copy(hoverPreviews = it)) }
        }
    }
}

internal enum class TvSettingsCategory(val pt: String, val en: String, val icon: ImageVector) {
    Appearance("Interface", "Interface", Icons.Outlined.Tv),
    Playback("Reprodução", "Playback", Icons.Outlined.PlayCircleOutline),
    Addons("Complementos", "Add-ons", Icons.Outlined.Extension),
    Integrations("Integrações", "Integrations", Icons.Outlined.Link),
    Account("Conta", "Account", Icons.Outlined.Person),
    System("Sistema", "System", Icons.Outlined.Settings);

    @Composable fun label(): String = htpcText(pt, en)

    companion object {
        fun forPage(page: SettingsPage): TvSettingsCategory {
            if (generateSequence(page) { it.previousPage() }.any { it == SettingsPage.ContentDiscovery }) {
                return Addons
            }
            return when (page.category) {
                SettingsCategory.Look -> Appearance
                SettingsCategory.Watch -> Playback
                SettingsCategory.Services -> Integrations
                SettingsCategory.You -> Account
                SettingsCategory.System -> System
            }
        }
    }
}

internal fun LazyListScope.tvSettingsRoot(
    category: TvSettingsCategory,
    language: AppLanguage,
    onLanguageClick: () -> Unit,
    onPageClick: (SettingsPage) -> Unit,
    onSwitchProfile: (() -> Unit)?,
) {
    fun page(page: SettingsPage, description: StringResource? = null, label: Pair<String, String>? = null) {
        if (!page.isEnabledByPolicy()) return
        item(page.name) {
            SettingsGroup(isTablet = true) {
                SettingsNavigationRow(
                    title = label?.let { htpcText(it.first, it.second) } ?: stringResource(page.titleRes),
                    description = description?.let { stringResource(it) },
                    icon = page.icon,
                    isTablet = true,
                    onClick = { onPageClick(page) },
                )
            }
        }
    }

    when (category) {
        TvSettingsCategory.Appearance -> {
            item("tv_interface") {
                SettingsGroup(isTablet = true) {
                    TvLanguageRow(language, onLanguageClick)
                    SettingsGroupDivider(isTablet = true)
                    TvInterfaceScaleRow()
                }
            }
            page(SettingsPage.Homescreen, label = "Tela inicial" to "Home screen")
            item("apex_visuals") {
                if (com.nuvio.app.LocalApexBrand.current) {
                    val state by ProfileRepository.state.collectAsState()
                    val profile = state.activeProfile?.profileIndex ?: ProfileRepository.activeProfileId
                    val settings by personalHomeStore.state(profile)
                    VisualControls(settings.visuals) { updated ->
                        personalHomeStore.save(profile, settings.copy(visuals = updated))
                    }
                }
            }
        }
        TvSettingsCategory.Playback -> {
            apexPlaybackSections.forEach { section ->
                if (section != PlaybackSection.P2p || com.nuvio.app.features.p2p.P2pSettingsRepository.isVisible) {
                    page(section.page, section.descriptionRes)
                }
            }
        }
        TvSettingsCategory.Addons -> {
            page(SettingsPage.Addons, Res.string.settings_content_discovery_addons_description)
            if (AppFeaturePolicy.pluginsEnabled) page(SettingsPage.Plugins, Res.string.settings_content_discovery_plugins_description)
            page(SettingsPage.MediaServers)
            page(SettingsPage.ContentDiscovery, Res.string.compose_settings_root_content_discovery_description)
        }
        TvSettingsCategory.Integrations -> {
            page(SettingsPage.TraktAuthentication, Res.string.compose_settings_root_tracking_description)
            page(SettingsPage.Integrations, Res.string.compose_settings_root_integrations_description)
        }
        TvSettingsCategory.Account -> {
            page(SettingsPage.Account, Res.string.compose_settings_root_account_description)
            if (onSwitchProfile != null) item("switch_profile") {
                SettingsGroup(isTablet = true) {
                    SettingsNavigationRow(
                        title = stringResource(Res.string.compose_settings_root_switch_profile_title),
                        description = stringResource(Res.string.compose_settings_root_switch_profile_description),
                        isTablet = true, onClick = onSwitchProfile,
                    )
                }
            }
        }
        TvSettingsCategory.System -> {
            if (AppFeaturePolicy.notificationsEnabled) {
                page(SettingsPage.Notifications, Res.string.compose_settings_root_notifications_description)
            }
            page(SettingsPage.Advanced, Res.string.compose_settings_root_advanced_description)
            page(SettingsPage.About, Res.string.compose_settings_root_about_description)
        }
    }
}
