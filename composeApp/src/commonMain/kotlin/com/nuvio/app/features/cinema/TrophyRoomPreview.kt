package com.nuvio.app.features.cinema

import androidx.compose.runtime.Composable
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.LocalFriendshipDemo
import com.nuvio.app.core.build.AppVersionConfig

private val harryPotterPreview = FranchiseProgress(
    id = 1241,
    name = "Harry Potter",
    watched = (1..8).map { CinemaFilm(it, "Harry Potter", null) },
    remaining = emptyList(),
    verifiedLevel = MedalRank.Imperial.ordinal + 1,
)

@Composable
internal fun featuredTrophyPreview(): FranchiseProgress? =
    harryPotterPreview.takeIf {
        LocalFriendshipDemo.current != null ||
            (AppVersionConfig.TROPHY_ROOM_PREVIEW && LocalDesktopTvMode.current?.enabled == true)
    }

internal fun trophyRoomPreview(portuguese: Boolean): List<FranchiseProgress> {
    fun film(id: Int, name: String, complete: Int, total: Int) = FranchiseProgress(
        id = id,
        name = name,
        watched = (1..complete).map { CinemaFilm(it, name, null) },
        remaining = (complete + 1..total).map { CinemaFilm(it, name, null) },
    )

    fun show(type: String, imdb: String, name: String, complete: Int, total: Int): FranchiseProgress {
        val seasons = (1..total).map { season -> CinemaFilm(checkNotNull(episodeCode(season, 1)), name, null) }
        val watched = seasons.take(complete)
        return FranchiseProgress(
            id = seriesId("$type|$imdb"),
            name = name,
            watched = if (total == 1) watched + CinemaFilm(checkNotNull(episodeCode(1, 2)), name, null) else watched,
            remaining = seasons.drop(complete),
            series = CinemaSeries(type, imdb, name),
        )
    }

    val movieIds = mapOf(264 to "tt0088763", 328 to "tt0107290", 1241 to "tt0241527",
        645 to "tt0381061", 404609 to "tt2911666")
    return listOf(
        film(264, if (portuguese) "De Volta para o Futuro" else "Back to the Future", 2, 3),
        film(328, "Jurassic Park", 3, 6),
        harryPotterPreview,
        film(645, "James Bond", 21, 25),
        film(404609, "John Wick", 4, 4),
        show("series", "tt0460681", if (portuguese) "Sobrenatural" else "Supernatural", 7, 15),
        show("series", "tt0903747", "Breaking Bad", 4, 5),
        show("series", "tt0411008", "Lost", 6, 6),
        show("anime", "tt0409591", "Naruto", 3, 5),
        show("anime", "tt0877057", "Death Note", 1, 1),
        show("anime", "tt2560140", "Attack on Titan", 4, 4),
        show("cartoon", "tt0096697", if (portuguese) "Os Simpsons" else "The Simpsons", 17, 36),
        show("cartoon", "tt1305826", if (portuguese) "Hora de Aventura" else "Adventure Time", 7, 10),
        show("cartoon", "tt0417299", if (portuguese) "Avatar: A Lenda de Aang" else "Avatar: The Last Airbender", 3, 3),
    ).mapIndexed { index, award ->
        val imdb = award.series?.id ?: movieIds.getValue(award.id)
        award.copy(artworkPath = "https://images.metahub.space/background/medium/$imdb/img",
            earnedOn = "2026-12-${24 - index}")
    }
}
