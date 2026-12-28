package com.nuvio.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

internal enum class HtpcTab(val appTab: AppScreenTab) {
    Search(AppScreenTab.Search),
    Home(AppScreenTab.Home),
    Library(AppScreenTab.Library),
    Achievements(AppScreenTab.Home),
    Social(AppScreenTab.Home),
    Profile(AppScreenTab.Home);

    fun move(step: Int): HtpcTab = entries[(ordinal + step).mod(entries.size)]
}

private data class HtpcScreen(val appTab: AppScreenTab, val tab: HtpcTab?)

@Composable
internal fun HtpcTabHost(
    appTab: AppScreenTab,
    tab: HtpcTab?,
    direction: Int,
    active: Boolean,
    profileId: Int?,
    modifier: Modifier = Modifier,
    content: @Composable (AppScreenTab, HtpcTab?) -> Unit,
) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val target = HtpcScreen(appTab, tab)

    key(profileId) {
        val states = rememberSaveableStateHolder()
        AnimatedContent(
            targetState = target,
            modifier = modifier.clipToBounds(),
            label = "htpc_tab",
            transitionSpec = {
                if (initialState.tab == null || targetState.tab == null) {
                    (EnterTransition.None togetherWith ExitTransition.None).using(null)
                } else {
                    val enter = slideInHorizontally(tween(345, delayMillis = 30, easing = FastOutSlowInEasing)) {
                        direction * (it * .16f).toInt()
                    } + fadeIn(tween(240, delayMillis = 35, easing = LinearOutSlowInEasing), initialAlpha = .14f)
                    val exit = slideOutHorizontally(tween(245, easing = FastOutLinearInEasing)) {
                        -direction * (it * .13f).toInt()
                    } + fadeOut(tween(220, easing = FastOutLinearInEasing))
                    (enter togetherWith exit).using(null)
                }
            },
        ) { screen ->
            RootTabPane(
                stateKey = screen.tab?.name ?: screen.appTab.name,
                active = active && screen == target && lifecycle.isAtLeast(Lifecycle.State.STARTED),
                stateHolder = states,
            ) {
                content(screen.appTab, screen.tab)
            }
        }
    }
}
