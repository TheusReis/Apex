package com.apex.app.features.settings

import apex.composeapp.generated.resources.Res
import apex.composeapp.generated.resources.settings_nav_bar_style_adaptive
import apex.composeapp.generated.resources.settings_nav_bar_style_expanded
import apex.composeapp.generated.resources.settings_nav_bar_style_compact
import apex.composeapp.generated.resources.settings_nav_bar_style_classic
import org.jetbrains.compose.resources.StringResource

enum class NavBarStyle(
    val key: String,
    val labelRes: StringResource,
) {
    ADAPTIVE("adaptive", Res.string.settings_nav_bar_style_adaptive),
    EXPANDED("expanded", Res.string.settings_nav_bar_style_expanded),
    COMPACT("compact", Res.string.settings_nav_bar_style_compact),
    CLASSIC("classic", Res.string.settings_nav_bar_style_classic),
    ;

    companion object {
        fun fromKey(key: String?): NavBarStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: ADAPTIVE
    }
}
