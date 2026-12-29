package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.time.isEpisodeReleaseAired
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.details.isRecentRelease
import nuvio.composeapp.generated.resources.cw_new_episode
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.episodes_unavailable
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun EpisodeAvailabilityBadge(
    video: MetaVideo,
    watched: Boolean,
    modifier: Modifier = Modifier,
) {
    val now = com.nuvio.app.core.time.EpisodeReleaseDatePlatform.nowEpochMs()
    val recent = video.isRecentRelease(now, watched)
    if (!recent && video.available && isEpisodeReleaseAired(video.released, now) != false) return

    Text(
        text = stringResource(if (recent) Res.string.cw_new_episode else Res.string.episodes_unavailable),
        modifier = modifier
            .background(if (recent) Color(0xE6225148) else Color(0xCC5D4037), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
