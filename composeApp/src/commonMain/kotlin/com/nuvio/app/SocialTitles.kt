package com.nuvio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.nuvio.app.core.ui.rememberPortugueseTitle
import kotlinx.datetime.LocalDate

// Social is a Portuguese surface even when the host OS uses another locale.
internal val LocalSocialTitle = staticCompositionLocalOf<@Composable (String, String, String) -> String> {
    { id, type, original -> rememberPortugueseTitle(id, type, original) }
}

private val mediaId = Regex("tt[0-9]{1,12}|tmdb:[0-9]{1,10}")
private val episodeSuffix = Regex(" · T[0-9]+ E[0-9]+$")

@Composable
internal fun SocialEvent.displayTitle(): String {
    if (type !in listOf("movie", "series") || !mediaId.matches(id)) return name
    return LocalSocialTitle.current(id, type, name).ifBlank { name }
}

@Composable
internal fun SocialPlayback.localized(): SocialPlayback {
    if (!mediaId.matches(media)) return this
    val suffix = if (series) episodeSuffix.find(title)?.value.orEmpty() else ""
    val original = title.removeSuffix(suffix)
    val translated = LocalSocialTitle.current(media, if (series) "series" else "movie", original)
    return copy(title = translated.ifBlank { original } + suffix)
}

private val months = listOf("jan.", "fev.", "mar.", "abr.", "mai.", "jun.",
    "jul.", "ago.", "set.", "out.", "nov.", "dez.")

internal fun socialDate(timestamp: String): String? {
    // Keep the same calendar day as the grouping key.
    val date = runCatching { LocalDate.parse(timestamp.take(10)) }.getOrNull() ?: return null
    return "${date.dayOfMonth} de ${months[date.month.ordinal]} de ${date.year}"
}
