package com.nuvio.app

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.*
import com.nuvio.app.features.home.personalHomeStore
import com.nuvio.app.features.profiles.ProfileRepository
import kotlinx.serialization.Serializable

@Serializable
internal data class ApexVisuals(
    val reduceMotion: Boolean = false,
    val solidDock: Boolean = false,
    val hoverPreviews: Boolean = true,
)

internal val LocalApexVisuals = compositionLocalOf { ApexVisuals() }

internal fun undoHiddenTitle(profile: Int, key: String, progress: Boolean, message: String) {
    com.nuvio.app.core.ui.NuvioToastController.showUndo(message) {
        if (ProfileRepository.activeProfileId == profile) {
            val prefs = personalHomeStore.state(profile).value
            personalHomeStore.save(profile, if (progress) prefs.copy(hiddenProgress = prefs.hiddenProgress - key)
                else prefs.copy(hiddenRecommendations = prefs.hiddenRecommendations - key))
        }
    }
}

@Composable
internal fun <S> apexTransition(
    normal: AnimatedContentTransitionScope<S>.() -> ContentTransform,
): AnimatedContentTransitionScope<S>.() -> ContentTransform {
    if (!LocalApexVisuals.current.reduceMotion) return normal
    return { (fadeIn(tween(90)) togetherWith fadeOut(tween(75))).using(null) }
}

@Composable
internal fun ProvideApexVisuals(content: @Composable () -> Unit) {
    if (!LocalApexBrand.current) {
        content()
        return
    }
    val state by ProfileRepository.state.collectAsState()
    val profile = state.activeProfile?.profileIndex ?: ProfileRepository.activeProfileId
    val prefs by personalHomeStore.state(profile)
    CompositionLocalProvider(LocalApexVisuals provides prefs.visuals, content = content)
}
