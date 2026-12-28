package com.nuvio.app.features.cinema

import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.DrawableResource

internal data class WorldArt(
    val sheet: DrawableResource?,
    val index: Int,
    val category: TrophyCategory = TrophyCategory.Films,
    val illustration: (() -> LivingScene)? = null
)

internal val worldArt = buildMap<Int, WorldArt> {
    fun films(sheet: DrawableResource, vararg ids: Int) {
        ids.forEachIndexed { index, id -> if (id != 0) put(id, WorldArt(sheet, index)) }
    }

    films(Res.drawable.cinema_print_1, 0, 0, 0, 0, 737382, 8091, 399, 528, 553717, 5039, 531330, 8945)
    films(Res.drawable.cinema_print_2, 8650, 656, 2602, 8864, 477962, 91361, 8581, 313086, 402074, 968052, 228446, 17255)
    films(Res.drawable.cinema_print_3, 131292, 131295, 131296, 529892, 618529, 284433, 448150, 748, 453993, 558216, 8537)
    films(Res.drawable.cinema_illustrations, 1575, 87359, 87096, 9735, 422834)

    fun show(category: TrophyCategory, sheet: DrawableResource?, index: Int, tmdb: Int, imdb: String, illustration: (() -> LivingScene)? = null) {
        require((sheet == null) == (illustration != null))
        val art = WorldArt(sheet, index, category, illustration)
        for (kind in listOf("series", "anime", "cartoon")) {
            for (id in listOf(imdb, "$tmdb", "tmdb:$tmdb", "tmdb:tv:$tmdb", "tmdb:series:$tmdb")) {
                put(seriesId(requireNotNull(seriesKey(kind, id))), art)
            }
        }
    }

    show(TrophyCategory.Series, null, 0, 4607, "tt0411008", ::HatchMotion)
    show(TrophyCategory.Series, null, 0, 95396, "tt11280740", ::TerminalMotion)
    show(TrophyCategory.Series, null, 0, 1920, "tt0098936", ::CurtainMotion)
    show(TrophyCategory.Series, null, 0, 87108, "tt7366338", ::ReactorSkyMotion)
    show(TrophyCategory.Series, null, 0, 42009, "tt2085059", ::FractureMotion)
    show(TrophyCategory.Series, null, 0, 106379, "tt12637874", ::ShelterMotion)
    show(TrophyCategory.Series, Res.drawable.cinema_supernatural, 0, 1622, "tt0460681") // Supernatural
    show(TrophyCategory.Series, Res.drawable.cinema_print_3, 11, 1396, "tt0903747") // Breaking Bad
    show(TrophyCategory.Series, Res.drawable.cinema_illustrations, 5, 60059, "tt3032476") // Better Call Saul
    show(TrophyCategory.Series, Res.drawable.cinema_print_4, 0, 1399, "tt0944947") // Game of Thrones
    show(TrophyCategory.Series, Res.drawable.cinema_illustrations, 6, 94997, "tt11198330") // House of the Dragon
    show(TrophyCategory.Series, Res.drawable.cinema_print_4, 1, 66732, "tt4574334") // Stranger Things
    show(TrophyCategory.Series, Res.drawable.cinema_print_4, 2, 100088, "tt3581920") // The Last of Us
    show(TrophyCategory.Series, Res.drawable.cinema_print_4, 3, 1402, "tt1520211") // The Walking Dead
    show(TrophyCategory.Series, Res.drawable.cinema_illustrations, 7, 76479, "tt1190634") // The Boys
    show(TrophyCategory.Series, Res.drawable.cinema_print_4, 4, 119051, "tt13443470") // Wednesday
    show(TrophyCategory.Series, Res.drawable.cinema_print_4, 5, 70523, "tt5753856") // Dark
    show(TrophyCategory.Series, Res.drawable.cinema_print_4, 6, 60574, "tt2442560") // Peaky Blinders
    show(TrophyCategory.Series, Res.drawable.cinema_print_4, 7, 71912, "tt5180504") // The Witcher
    show(TrophyCategory.Anime, Res.drawable.cinema_print_4, 8, 37854, "tt0388629") // One Piece
    show(TrophyCategory.Anime, Res.drawable.cinema_print_4, 9, 46260, "tt0409591") // Naruto
    show(TrophyCategory.Anime, Res.drawable.cinema_print_4, 10, 31910, "tt0988824") // Naruto Shippuden
    show(TrophyCategory.Anime, Res.drawable.cinema_print_4, 11, 12609, "tt0088509") // Dragon Ball
    show(TrophyCategory.Anime, Res.drawable.cinema_illustrations, 8, 12971, "tt0214341") // Dragon Ball Z
    show(TrophyCategory.Anime, Res.drawable.cinema_illustrations, 9, 62715, "tt4644488") // Dragon Ball Super
    show(TrophyCategory.Anime, Res.drawable.cinema_print_5, 0, 30984, "tt0434665") // Bleach
    show(TrophyCategory.Anime, Res.drawable.cinema_print_5, 1, 13916, "tt0877057") // Death Note
    show(TrophyCategory.Anime, Res.drawable.cinema_print_5, 2, 1429, "tt2560140") // Attack on Titan
    show(TrophyCategory.Anime, Res.drawable.cinema_print_5, 3, 85937, "tt9335498") // Demon Slayer
    show(TrophyCategory.Anime, Res.drawable.cinema_illustrations, 10, 95479, "tt12343534") // Jujutsu Kaisen
    show(TrophyCategory.Anime, Res.drawable.cinema_illustrations, 11, 65930, "tt5626028") // My Hero Academia
    show(TrophyCategory.Cartoons, Res.drawable.cinema_print_5, 4, 456, "tt0096697") // The Simpsons
    show(TrophyCategory.Cartoons, Res.drawable.cinema_print_5, 5, 615, "tt0149460") // Futurama
    show(TrophyCategory.Cartoons, Res.drawable.cinema_print_5, 6, 60625, "tt2861424") // Rick and Morty
    show(TrophyCategory.Cartoons, Res.drawable.cinema_print_5, 7, 2190, "tt0121955") // South Park
    show(TrophyCategory.Cartoons, Res.drawable.cinema_illustrations, 12, 15260, "tt1305826") // Adventure Time
    show(TrophyCategory.Cartoons, Res.drawable.cinema_illustrations, 13, 31132, "tt1710308") // Regular Show
    show(TrophyCategory.Cartoons, Res.drawable.cinema_print_5, 8, 40075, "tt1865718") // Gravity Falls
    show(TrophyCategory.Cartoons, Res.drawable.cinema_print_5, 9, 61175, "tt3061046") // Steven Universe
    show(TrophyCategory.Cartoons, Res.drawable.cinema_print_5, 10, 246, "tt0417299") // Avatar
    show(TrophyCategory.Cartoons, Res.drawable.cinema_print_5, 11, 4686, "tt0760437") // Ben 10
    show(TrophyCategory.Cartoons, Res.drawable.cinema_print_6, 0, 926, "tt0063950") // Scooby Doo
    show(TrophyCategory.Cartoons, Res.drawable.cinema_print_6, 1, 387, "tt0206512") // SpongeBob
    show(TrophyCategory.Anime, Res.drawable.cinema_print_6, 2, 61178, "tt3127798") // Corpse Party Tortured Souls
    show(TrophyCategory.Anime, Res.drawable.cinema_print_6, 3, 31911, "tt1355642") // Fullmetal Alchemist Brotherhood
    show(TrophyCategory.Anime, Res.drawable.cinema_illustrations, 15, 46298, "tt2098220") // Hunter x Hunter
    show(TrophyCategory.Anime, Res.drawable.cinema_print_6, 4, 61374, "tt3741634") // Tokyo Ghoul
    show(TrophyCategory.Anime, Res.drawable.cinema_print_6, 5, 114410, "tt13616990") // Chainsaw Man
    show(TrophyCategory.Anime, Res.drawable.cinema_illustrations, 14, 63926, "tt4508902") // One Punch Man
    show(TrophyCategory.Anime, Res.drawable.cinema_print_6, 6, 120089, "tt13706018") // Spy x Family
    show(TrophyCategory.Anime, Res.drawable.cinema_print_6, 7, 30991, "tt0213338") // Cowboy Bebop
    show(TrophyCategory.Anime, Res.drawable.cinema_print_6, 8, 890, "tt0112159") // Evangelion
    show(TrophyCategory.Anime, Res.drawable.cinema_print_6, 9, 3570, "tt0103369") // Sailor Moon
    show(TrophyCategory.Anime, Res.drawable.cinema_print_6, 10, 60572, "tt0168366") // Pokemon
    show(TrophyCategory.Anime, Res.drawable.cinema_print_6, 11, 61901, "tt4279012") // Death Parade
}
