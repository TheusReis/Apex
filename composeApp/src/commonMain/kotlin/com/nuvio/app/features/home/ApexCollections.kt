package com.nuvio.app.features.home

import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.collection.CollectionSource
import com.nuvio.app.features.trakt.ApexFeed

// Virtual folders never enter the profile's editable or synchronized collection list.
// Only route IDs are passed to catalog navigation. Requests come from this fixed registry.
internal object ApexCollections {
    private val feeds = mutableMapOf<String, ApexFeed>()
    fun feed(id: String?): ApexFeed? = feeds[id]

    private fun shelf(name: String, id: String, folders: List<CollectionFolder>) =
        Collection("apex-$id", name, viewMode = "ROWS", showAllTab = false, folders = folders)

    private fun folder(key: String, title: String, art: Int, series: Boolean, path: String, second: String? = null): CollectionFolder {
        val id = "apex-$key"
        val sources = listOfNotNull(path, second).mapIndexed { i, route ->
            val tv = if (i == 0) series else !series
            val feed = ApexFeed(route, tv)
            val routeId = "$id-${feed.type}"
            feeds[routeId] = feed
            CollectionSource(provider = "apex", catalogId = routeId, type = feed.type,
                mediaType = if (tv) "tv" else "movie", title = if (tv) "Séries" else "Filmes")
        }
        val category = if (series) "shows" else "movies"
        return CollectionFolder(id, title, coverImageUrl = "https://media.trakt.tv/$category/$art/medium/fanart.webp",
            tileShape = "landscape", hideTitle = true, sources = sources)
    }

    private fun network(slug: String, title: String, art: Int) =
        folder("network-$slug", title, art, true, "shows/watched/all?networks=$slug")
    private fun studio(slug: String, title: String, art: Int) =
        folder("studio-$slug", title, art, false, "movies/watched/all?studios=$slug")
    private fun genre(slug: String, title: String, art: Int, query: String = "genres=$slug") =
        folder("genre-$slug", title, art, false, "movies/watched/all?$query", "shows/watched/all?$query")

    val rows = listOf(
        shelf("Streaming", "streaming", listOf(
            network("netflix", "Netflix", 104439),
            network("amazon", "Prime Video", 139960),
            network("Disney%2B", "Disney+", 146535),
            network("HBO%20Max", "HBO Max", 232884),
            network("Apple%20TV%2B", "Apple TV+", 154997),
            network("Paramount%2B", "Paramount+", 228595),
            network("Hulu", "Hulu", 189717),
            network("Peacock", "Peacock", 187032),
            network("Shudder", "Shudder", 148560),
            network("Crunchyroll", "Crunchyroll", 201357),
            network("MGM%2B", "MGM+", 188205),
            network("discovery%2B", "Discovery+", 17856),
        )),
        shelf("Gêneros", "genres", listOf(
            genre("horror", "Terror", 264623), genre("action", "Ação", 190430),
            genre("comedy", "Comédia", 181312), genre("drama", "Drama", 75735),
            genre("science-fiction", "Ficção científica", 102156), genre("crime", "Crime", 120),
            genre("fantasy", "Fantasia", 545), genre("mystery", "Mistério", 396788),
            genre("romance", "Romance", 475), genre("thriller", "Suspense", 149640),
            genre("documentary", "Documentários", 535487), genre("animation", "Animação", 98998),
            genre("western", "Faroeste", 50131), genre("sports", "Esportes", 762, "subgenres=sports"),
            genre("musical", "Musicais", 497),
            folder("k-drama", "K-Drama", 162712, true, "shows/watched/all?genres=drama&countries=kr"),
            genre("anime", "Anime", 97), genre("spy", "Espionagem", 16662, "subgenres=spy"),
            genre("war", "Guerra", 10322), genre("adventure", "Aventura", 82405),
            genre("family", "Família", 614), genre("history", "História", 127828),
            genre("romcom", "Comédia romântica", 652, "subgenres=romcom"),
        )),
        shelf("Estúdios", "studios", listOf(
            studio("marvel-studios", "Marvel", 191798), studio("dc-entertainment", "DC", 205398),
            studio("a24", "A24", 396092), studio("pixar", "Pixar", 705),
            studio("walt-disney-animation-studios", "Disney Animation", 77349),
            studio("studio-ghibli", "Studio Ghibli", 2870), studio("lucasfilm", "Lucasfilm", 7),
            studio("warner-bros-pictures", "Warner Bros.", 16662),
            studio("blumhouse-productions", "Blumhouse", 254263),
            studio("universal-pictures", "Universal Pictures", 276),
            studio("sony-pictures", "Sony Pictures", 364601), studio("paramount", "Paramount Pictures", 9),
        )),
        shelf("Anime", "anime", listOf(
            folder("rated", "Mais bem avaliados", 198225, true, "shows/popular?genres=anime&ratings=85-100"),
            folder("new", "Lançamentos", 250204, true, "shows/popular?genres=anime&years=${com.nuvio.app.features.watchprogress.CurrentDateProvider.todayIsoDate().take(4)}"),
            folder("trending", "Em alta", 121959, true, "shows/trending?genres=anime"),
            folder("popular", "Mais populares", 1420, true, "shows/watched/all?genres=anime"),
            folder("upcoming", "Em breve", 217761, true, "shows/anticipated?genres=anime"),
            folder("airing", "Destaques da semana", 37696, true, "shows/watched/weekly?genres=anime"),
            folder("ghibli", "Studio Ghibli", 97, false, "movies/watched/all?studios=studio-ghibli"),
            folder("crunchyroll", "Crunchyroll", 145687, true, "shows/watched/all?networks=Crunchyroll&genres=anime"),
            folder("hidive", "HIDIVE", 192267, true, "shows/watched/all?networks=HIDIVE&genres=anime"),
        )),
    )
}
