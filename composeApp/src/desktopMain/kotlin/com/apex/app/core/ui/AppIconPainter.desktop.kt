package com.apex.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import apex.composeapp.generated.resources.Res
import apex.composeapp.generated.resources.ic_player_aspect_ratio
import apex.composeapp.generated.resources.ic_player_audio_filled
import apex.composeapp.generated.resources.ic_player_episodes
import apex.composeapp.generated.resources.ic_player_pause
import apex.composeapp.generated.resources.ic_player_play
import apex.composeapp.generated.resources.ic_player_source
import apex.composeapp.generated.resources.ic_player_subtitles
import apex.composeapp.generated.resources.library_add_plus
import org.jetbrains.compose.resources.painterResource

@Composable
actual fun appIconPainter(icon: AppIconResource): Painter =
    painterResource(
        when (icon) {
            AppIconResource.PlayerPlay -> Res.drawable.ic_player_play
            AppIconResource.PlayerPause -> Res.drawable.ic_player_pause
            AppIconResource.PlayerAspectRatio -> Res.drawable.ic_player_aspect_ratio
            AppIconResource.PlayerSubtitles -> Res.drawable.ic_player_subtitles
            AppIconResource.PlayerAudioFilled -> Res.drawable.ic_player_audio_filled
            AppIconResource.PlayerSource -> Res.drawable.ic_player_source
            AppIconResource.PlayerEpisodes -> Res.drawable.ic_player_episodes
            AppIconResource.LibraryAddPlus -> Res.drawable.library_add_plus
        },
    )
