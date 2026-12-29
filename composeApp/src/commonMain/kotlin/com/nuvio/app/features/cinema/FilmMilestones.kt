package com.nuvio.app.features.cinema

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.format.formatCompactReleaseDate
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.profiles.ProfileRepository
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun MovieCompletionSeal(meta: MetaDetails) {
    if (meta.type.lowercase() !in movieTypes) return
    val state = com.nuvio.app.cinemaAchievementState()
    val profile by ProfileRepository.state.collectAsStateWithLifecycle()
    if (state.profileId != (profile.activeProfile?.profileIndex ?: ProfileRepository.activeProfileId)) return
    val seal = state.films.find(meta.type, meta.id, meta.imdbId) ?: return
    val modifier = Modifier.padding(top = 8.dp)
    if (com.nuvio.app.LocalDesktopTvMode.current?.enabled == true) {
        VerifiedWatchBadge(modifier, seal.date)
    } else FilmBadge(seal, modifier)
}

@Composable
internal fun FilmBadge(seal: FilmSeal, modifier: Modifier = Modifier, verified: Boolean = false) {
    val tint = Color(0xFFB8ECD7)
    Row(modifier.clip(CircleShape).background(Color(0xEB13302C))
        .border(1.dp, tint.copy(alpha = .23f), CircleShape).padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.CheckCircle, null, Modifier.size(15.dp), tint = tint)
        Text(when {
            verified -> stringResource(Res.string.cinema_verified)
            seal.date == null -> stringResource(Res.string.cinema_finished)
            else -> stringResource(Res.string.cinema_finished_date, formatCompactReleaseDate(seal.date))
        },
            style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
    }
}

@Composable
internal fun VerifiedWatchBadge(modifier: Modifier = Modifier, date: String? = null) {
    val label = stringResource(Res.string.cinema_verified)
    val description = if (date == null) label else "$label · ${formatCompactReleaseDate(date)}"
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visibility,
        modifier = modifier,
        enter = if (com.nuvio.app.LocalApexVisuals.current.reduceMotion) fadeIn(tween(80)) else fadeIn(tween(160)) + scaleIn(tween(190), initialScale = .86f),
    ) {
        Box(
            Modifier.size(NuvioTokens.Icon.md).drawWithCache {
                val center = size.width / 2f
                val seal = Path().apply {
                    for (point in 0 until 96) {
                        val angle = point * (2.0 * PI / 96)
                        val radius = center * (.86 + .065 * cos(8 * angle))
                        val x = center + (radius * cos(angle)).toFloat()
                        val y = center + (radius * sin(angle)).toFloat()
                        if (point == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                val fill = Brush.verticalGradient(listOf(Color(0xFFC35461), Color(0xFF761C34)))
                val rim = Brush.verticalGradient(listOf(Color(0xB3F6A4AA), Color(0x408E3A4C)))
                onDrawBehind {
                    drawPath(seal, fill)
                    drawPath(seal, rim, style = Stroke(.65.dp.toPx()))
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Check, description, Modifier.size(13.dp), tint = Color(0xFFFFF0EF))
        }
    }
}

@Composable
internal fun FilmMilestones(films: FilmCompletions, inset: Dp) {
    val colors = MaterialTheme.nuvio.colors
    val current = filmGoals.lastOrNull { it <= films.count }
    val next = filmGoals.firstOrNull { it > films.count }
    Row(Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (current != null) FilmSculpture(current, true, Modifier.size(44.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (current != null) Text(stringResource(filmTitle(current)), color = colors.accent,
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(stringResource(Res.string.cinema_seen_count, films.count),
                    color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
            if (next != null) {
                val left = next - films.count
                val label = if (left == 1) Res.string.cinema_level_one else Res.string.cinema_level_left
                Text(stringResource(label, left, stringResource(filmTitle(next))),
                    color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            } else {
                Text(stringResource(Res.string.cinema_level_max), color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun filmTitle(goal: Int) = when (goal) {
    5 -> Res.string.cinema_goal_5
    10 -> Res.string.cinema_goal_10
    25 -> Res.string.cinema_goal_25
    50 -> Res.string.cinema_goal_50
    100 -> Res.string.cinema_goal_100
    250 -> Res.string.cinema_goal_250
    500 -> Res.string.cinema_goal_500
    1000 -> Res.string.cinema_goal_1000
    else -> error("Unknown film goal $goal")
}
