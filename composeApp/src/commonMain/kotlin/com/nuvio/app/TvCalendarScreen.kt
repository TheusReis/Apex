/*
 * Month and agenda views adapted from NuvioMedia/NuvioTV CalendarScreen
 * and companion views, GPL-3.0, commit 68ef290.
 */
package com.nuvio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.controller.controllerFocusable
import com.nuvio.app.core.ui.NuvioScreen
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.library.LibraryRepository
import com.nuvio.app.features.watchprogress.CurrentDateProvider
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.isoDayNumber
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.cw_new_season
import nuvio.composeapp.generated.resources.tv_calendar
import nuvio.composeapp.generated.resources.tv_calendar_agenda
import nuvio.composeapp.generated.resources.tv_calendar_empty
import nuvio.composeapp.generated.resources.tv_calendar_month
import nuvio.composeapp.generated.resources.tv_calendar_next
import nuvio.composeapp.generated.resources.tv_calendar_previous
import nuvio.composeapp.generated.resources.tv_calendar_updating
import org.jetbrains.compose.resources.stringResource

internal data class TvCalendarEpisode(
    val seriesId: String,
    val seriesType: String,
    val seriesTitle: String,
    val videoId: String,
    val title: String,
    val releaseDate: LocalDate,
    val season: Int?,
    val episode: Int?,
    val thumbnail: String?,
    val poster: String?,
    val backdrop: String?,
    val logo: String?,
    val available: Boolean,
)

internal fun tvCalendarMonthCells(firstDay: LocalDate, dayCount: Int): List<Int?> =
    List(firstDay.dayOfWeek.isoDayNumber - 1) { null } + (1..dayCount).toList()

@Composable
internal fun TvCalendarScreen(onEpisode: (TvCalendarEpisode) -> Unit) {
    val library by LibraryRepository.uiState.collectAsStateWithLifecycle()
    val progress by WatchProgressRepository.uiState.collectAsStateWithLifecycle()
    val current = LocalDate.parse(CurrentDateProvider.todayIsoDate())
    val series = remember(library.items, progress.entries) {
        (library.items.map { it.type to it.id } + progress.entries.map { it.parentMetaType to it.parentMetaId })
            .filter { (type, id) -> id.isNotBlank() && type.lowercase() in setOf("series", "tv", "anime", "show") }
            .distinct()
    }
    var agenda by rememberSaveable { mutableStateOf(true) }
    var selectedDate by rememberSaveable { mutableStateOf(current.toString()) }
    val day = LocalDate.parse(selectedDate)
    val month = YearMonth(day.year, day.month)
    var loading by remember { mutableStateOf(false) }
    var episodes by remember { mutableStateOf(emptyList<TvCalendarEpisode>()) }
    LaunchedEffect(series) {
        loading = true
        try {
            episodes = coroutineScope {
                val requests = Semaphore(4)
                series.map { (type, id) ->
                    async {
                        requests.withPermit {
                            val meta = try {
                                MetaDetailsRepository.fetch(type, id)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            }
                            meta?.videos.orEmpty().mapNotNull { video ->
                                val date = runCatching { LocalDate.parse(video.released.orEmpty().take(10)) }.getOrNull()
                                    ?: return@mapNotNull null
                                TvCalendarEpisode(
                                    id, type, meta?.name.orEmpty(), video.id, video.title, date,
                                    video.season, video.episode, video.thumbnail,
                                    meta?.poster, meta?.background, meta?.logo,
                                    available = video.available && date <= current,
                                )
                            }
                        }
                    }
                }.awaitAll().flatten().sortedBy { it.releaseDate }
            }
        } finally {
            loading = false
        }
    }
    val byDay = remember(episodes) { episodes.groupBy { it.releaseDate } }
    val visibleDays = if (agenda) byDay.keys.filter { it >= current } else listOf(day).filter(byDay::containsKey)
    val title = stringResource(Res.string.tv_calendar)
    val monthLabel = stringResource(Res.string.tv_calendar_month)
    val agendaLabel = stringResource(Res.string.tv_calendar_agenda)
    val updatingLabel = stringResource(Res.string.tv_calendar_updating)
    val emptyLabel = stringResource(Res.string.tv_calendar_empty)
    val previous = stringResource(Res.string.tv_calendar_previous)
    val next = stringResource(Res.string.tv_calendar_next)

    NuvioScreen(horizontalPadding = 36.dp, topPadding = 28.dp, showDesktopScrollbar = false) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.weight(1f))
                if (loading) Text(updatingLabel, style = MaterialTheme.typography.labelMedium)
                TvCalendarButton("calendar_month", monthLabel, !agenda) { agenda = false }
                TvCalendarButton("calendar_agenda", agendaLabel, agenda) { agenda = true }
            }
        }
        if (!agenda) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvCalendarButton("calendar_previous", "‹", false, label = previous) {
                            val year = if (day.monthNumber == 1) day.year - 1 else day.year
                            val number = if (day.monthNumber == 1) 12 else day.monthNumber - 1
                            selectedDate = LocalDate(year, number, 1).toString()
                        }
                        Text(month.toString(), style = MaterialTheme.typography.titleLarge)
                        TvCalendarButton("calendar_next", "›", false, label = next) {
                            val year = if (day.monthNumber == 12) day.year + 1 else day.year
                            val number = if (day.monthNumber == 12) 1 else day.monthNumber + 1
                            selectedDate = LocalDate(year, number, 1).toString()
                        }
                    }
                    val first = LocalDate(day.year, day.month, 1)
                    val cells = tvCalendarMonthCells(first, month.numberOfDays)
                    cells.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(7) { index ->
                                val number = week.getOrNull(index)
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    if (number != null) {
                                        val date = LocalDate(day.year, day.month, number)
                                        val count = byDay[date].orEmpty().size
                                        val caption = if (count > 0) "$number • $count" else number.toString()
                                        TvCalendarButton("calendar_day_$date", caption, date == day) {
                                            selectedDate = date.toString()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (visibleDays.isEmpty() && !loading) item { Text(emptyLabel) }
        visibleDays.forEach { date ->
            item(key = "day_$date") { Text(date.toString(), style = MaterialTheme.typography.titleLarge) }
            items(byDay[date].orEmpty(), key = { "${it.seriesId}:${it.videoId}:$date" }) { episode ->
                TvCalendarButton(
                    id = "calendar_episode_${episode.seriesType}:${episode.seriesId}:${episode.videoId}",
                    text = (if (episode.episode == 1 && (episode.season ?: 0) > 1) stringResource(Res.string.cw_new_season) + "  •  " else "") +
                        "${episode.seriesTitle}  •  ${episode.title}",
                    selected = false,
                    modifier = Modifier.fillMaxWidth(),
                ) { onEpisode(episode) }
            }
        }
    }
}

@Composable
private fun TvCalendarButton(
    id: String,
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    label: String = text,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.height(44.dp)
            .controllerFocusable(id = id, shape = shape, selectLabel = label, onSelect = onClick),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = shape,
    ) {
        Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
