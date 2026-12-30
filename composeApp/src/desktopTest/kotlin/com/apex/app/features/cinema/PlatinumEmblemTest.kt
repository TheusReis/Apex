package com.apex.app.features.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apex.app.core.ui.ApexTheme
import org.junit.Rule
import kotlin.test.*

class PlatinumEmblemTest {
    @get:Rule val compose = createComposeRule()
    @Test
    fun inspectEveryPrint() {
        val arts = (classicPrints + worldArt).entries.distinctBy { it.value }
        val ids = arts.map { it.key } + 931431
        val missing = ids.filterNot(::hasLivingScene)
        val folder = System.getenv("NUVIO_AUDIT")?.let { java.io.File(it) }
        assertTrue(missing.isEmpty(), "Missing scenes: $missing")
        if (folder == null) return
        folder.mkdirs()
        val selected = androidx.compose.runtime.mutableStateOf(ids.first())
        val time = androidx.compose.runtime.mutableStateOf(0f)
        compose.setContent {
            ApexTheme {
                Box(Modifier.testTag("audit").background(Color.Black)) {
                    CollectionMedal(selected.value, Modifier.size(480.dp), 1f, 1f, time)
                }
            }
        }
        val only = System.getenv("NUVIO_ONLY")?.split(",")
        val samples = System.getenv("NUVIO_SAMPLES")?.toInt() ?: 48
        val encoder = System.getenv("NUVIO_ENCODER")
        val summary = folder.resolve("catalog.tsv")
        summary.writeText("")
        ids.forEachIndexed { index, id ->
            val art = worldArt[id] ?: classicPrints[id]
            val name = storyFor(art)?.name ?: art?.illustration?.invoke()?.javaClass?.simpleName ?: "special$id"
            if (only != null && name !in only) return@forEachIndexed
            val dir = folder.resolve(name)
            dir.mkdirs()
            val pixels = IntArray(480 * 480)
            val previous = IntArray(pixels.size)
            val first = IntArray(pixels.size)
            val video = encoder?.let {
                ProcessBuilder(it,"-loglevel","error","-y","-f","rawvideo","-pix_fmt","bgr24",
                    "-s","480x480","-framerate","$samples/12","-i","pipe:0","-an","-c:v","libx264",
                    "-preset","veryfast","-threads","3","-crf","16","-pix_fmt","yuv420p",
                    "-movflags","+faststart",dir.resolve("loop.mp4").absolutePath)
                    .redirectError(dir.resolve("encoder.log")).start()
            }
            val bytes = ByteArray(pixels.size*3)
            var mismatch = 0
            var seamDelta = 0L
            var outside = 0
            val results = StringBuilder()
            try {
            for (i in 0..samples) {
                compose.runOnIdle { selected.value = id; time.value = i.toFloat()/samples }
                val frame = compose.onNodeWithTag("audit").captureToImage().toAwtImage()
                frame.getRGB(0,0,480,480,pixels,0,480)
                if (i == 0) pixels.copyInto(first)
                var changed = 0
                var delta = 0L
                for (p in pixels.indices) {
                    val a = pixels[p]
                    if (video != null) {
                        bytes[3*p] = a.toByte()
                        bytes[3*p+1] = (a shr 8).toByte()
                        bytes[3*p+2] = (a shr 16).toByte()
                    }
                    if (a != first[p]) {
                        val x = p%480-240
                        val y = p/480-240
                        if (x*x+y*y > 216*216) outside++
                        if (i == samples) {
                            mismatch++
                            for (shift in 0..16 step 8) {
                                seamDelta += kotlin.math.abs(((a shr shift) and 255) -
                                    ((first[p] shr shift) and 255))
                            }
                        }
                    }
                    val b = previous[p]
                    val diff = kotlin.math.abs((a and 255)-(b and 255)) +
                        kotlin.math.abs((a shr 8 and 255)-(b shr 8 and 255)) +
                        kotlin.math.abs((a shr 16 and 255)-(b shr 16 and 255))
                    if (diff > 54) changed++
                    delta += diff
                }
                if (i > 0) results.appendLine("$i,$changed,$delta")
                pixels.copyInto(previous)
                if (i < samples) video?.outputStream?.write(bytes)
                if (i == 0 || i == samples || video == null)
                    javax.imageio.ImageIO.write(frame,"png",dir.resolve("$i.png"))
            }
            } finally {
                video?.outputStream?.close()
                if (video != null) assertEquals(0,video.waitFor(),"Encoding $name")
            }
            dir.resolve("motion.csv").writeText(results.toString())
            summary.appendText("$index\t$id\t$name\t$mismatch\t$outside\n")
            assertEquals(0,outside,"Rim moved for $name")
            // Allow subpixel rounding, but catch lost layers on the second pass.
            assertTrue(seamDelta < pixels.size / 10, "Loop seam for $name: $seamDelta")
        }
    }

    @Test
    fun trophyProgression() {
        compose.setContent {
            ApexTheme {
                Column(Modifier.testTag("ranks").background(Color(0xFF0B101C)).padding(12.dp)) {
                    MedalRank.entries.chunked(3).forEach { ranks ->
                        Row {
                            ranks.forEach { rank ->
                                Column(Modifier.width(308.dp).height(336.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    val films = (1..8).map { CinemaFilm(it, "Film", null) }
                                    val count = MedalProgress(0, films.size).threshold(rank)
                                    PlatinumEmblem(FranchiseProgress(1241, "Harry Potter", films.take(count),
                                        films.drop(count)), Modifier.size(292.dp))
                                    Text(org.jetbrains.compose.resources.stringResource(rank.label) + "  ·  $count/8",
                                        color = Color.White, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        val image = compose.onNodeWithTag("ranks").captureToImage().toAwtImage()
        assertTrue(image.width > image.height)
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(image, "png", java.io.File("build/cinema-ranks.png"))
        }
    }

    private val examples = listOf(
        1241 to "Harry Potter", 119 to "O Senhor dos Anéis", 10 to "Star Wars", 263 to "Batman",
        2344 to "Matrix", 264 to "De Volta para o Futuro", 404609 to "John Wick", 295 to "Piratas do Caribe",
        328 to "Jurassic Park", 86311 to "Vingadores", 531241 to "Homem-Aranha", 726871 to "Duna",
        9485 to "Velozes e Furiosos", 84 to "Indiana Jones", 10194 to "Toy Story", 645 to "James Bond",
        931431 to "Mortal Kombat", 9818 to "Mortal Kombat (1995)",
    )

    @Test
    fun livingScenesMoveOnlyInsideTheFrame() {
        val ids = listOf(seriesId("series|tt0460681"), seriesId("anime|tt3127798"), 2344, 726871, 931431, 737382)
        verifyScenes(ids, "NUVIO_INSPECTION_FRAMES")
    }

    @Test
    fun impalaInspectionLoopsAtFullSize() =
        verifyScenes(listOf(seriesId("series|tt0460681")), "NUVIO_IMPALA_FRAMES")

    @Test
    fun paperInspectionLoopsAtFullSize() =
        verifyScenes(listOf(seriesId("anime|tt3127798")), "NUVIO_PAPER_FRAMES")

    @Test
    fun poolInspectionLoopsAtFullSize() =
        verifyScenes(listOf(737382), "NUVIO_POOL_FRAMES")

    @Test
    fun dragonInspectionLoopsAtFullSize() =
        verifyScenes(listOf(931431), "NUVIO_BRONZE_FRAMES")

    @Test
    fun storyPrintsStayInsideFrameAndLoop() {
        val ids = listOf(531330, 553717, 119,
            seriesId("series|tt4574334"), seriesId("series|tt5753856"), seriesId("series|tt0944947"),
            seriesId("anime|tt0877057"), seriesId("anime|tt0409591"), seriesId("anime|tt0088509"),
            seriesId("cartoon|tt0760437"), seriesId("cartoon|tt0149460"), seriesId("cartoon|tt0063950"))
        val catalog = ids + animatedCartoons + animatedSeries + animatedAdventure +
            listOf(1241, seriesId("series|tt0903747")) + sheriffGroup + sawGroup +
            timeGroup + signalGroup + compassGroup + fedoraGroup + balloonGroup + doorGroup +
            assembleGroup + gearsGroup + cassetteGroup + shieldGroup + slashGroup + arcadeGroup +
            mutantGroup + bannerGroup + hoodGroup + phoneGroup + hockeyGroup + abbeyGroup +
            trailGroup + spyGroup.first() + 8091
        assertEquals(Story.entries.toSet(), catalog.map { storyFor(worldArt[it] ?: classicPrints[it]) }.toSet())
        val enlarged = System.getenv("NUVIO_STORY_DETAIL")?.toIntOrNull()
        if (enlarged == null) verifyScenes(ids, "NUVIO_STORY_FRAMES")
        else verifyScenes(listOf(ids[enlarged]), "NUVIO_STORY_FRAMES")
    }

    @Test
    fun wizardImpalaAndChemistryLoop() = verifyScenes(listOf(
        1241, seriesId("series|tt0460681"), seriesId("series|tt0903747")
    ), "NUVIO_WIZARD_FRAMES")

    private val trailGroup = listOf(1575, 422834, seriesId("cartoon|tt1865718"))
    private val spyGroup = listOf(seriesId("anime|tt13706018"), seriesId("series|tt0411008"), seriesId("series|tt11280740"))
    private val curtainGroup = listOf(seriesId("series|tt0098936"), seriesId("series|tt7366338"), seriesId("series|tt2085059"), seriesId("series|tt12637874"))

    @Test
    fun trailMacroAndFallsLoop() = verifyScenes(trailGroup, "NUVIO_TRAIL_FRAMES")

    @Test
    fun spyHatchAndTerminalLoop() = verifyScenes(spyGroup, "NUVIO_SPY_FRAMES")

    @Test
    fun curtainReactorFractureAndShelterLoop() = verifyScenes(curtainGroup, "NUVIO_CURTAIN_FRAMES")

    private val phoneGroup = listOf(2602, 558216, 87359)
    private val hockeyGroup = listOf(9735, 399, 402074)
    private val abbeyGroup = listOf(968052, seriesId("cartoon|tt0121955"), seriesId("anime|tt0112159"), 528)

    @Test
    fun phoneInkAndVaultLoop() = verifyScenes(phoneGroup, "NUVIO_PHONE_FRAMES")

    @Test
    fun hockeyCanopyAndCabinetLoop() = verifyScenes(hockeyGroup, "NUVIO_HOCKEY_FRAMES")

    @Test
    fun abbeySnowSunsetAndRuinsLoop() = verifyScenes(abbeyGroup, "NUVIO_ABBEY_FRAMES")

    private val mutantGroup = listOf(748, seriesId("anime|tt0988824"), seriesId("cartoon|tt1305826"))
    private val bannerGroup = listOf(seriesId("series|tt11198330"), seriesId("series|tt1190634"), seriesId("anime|tt0214341"))
    private val hoodGroup = listOf(seriesId("anime|tt5626028"), seriesId("anime|tt12343534"), seriesId("anime|tt4508902"), 8581)

    @Test
    fun mutantCloudAndTreeLoop() = verifyScenes(mutantGroup, "NUVIO_MUTANT_FRAMES")

    @Test
    fun bannerStencilAndGiLoop() = verifyScenes(bannerGroup, "NUVIO_BANNER_FRAMES")

    @Test
    fun hoodBlindfoldLaundryAndBoilerLoop() = verifyScenes(hoodGroup, "NUVIO_HOOD_FRAMES")

    private val shieldGroup = listOf(131295, 131296, 529892)
    private val slashGroup = listOf(453993, 8537, seriesId("series|tt3032476"))
    private val arcadeGroup = listOf(seriesId("cartoon|tt1710308"), 87096, seriesId("anime|tt4644488"), seriesId("anime|tt2098220"))

    @Test
    fun shieldBridgeAndNecklaceLoop() = verifyScenes(shieldGroup, "NUVIO_SHIELD_FRAMES")

    @Test
    fun slashSummitAndSaulLoop() = verifyScenes(slashGroup, "NUVIO_SLASH_FRAMES")

    @Test
    fun arcadeIslandsPotaraAndFishingLoop() = verifyScenes(arcadeGroup, "NUVIO_ARCADE_FRAMES")

    private val assembleGroup = listOf(86311, 531241, 10194)
    private val gearsGroup = listOf(8650, 131292, 618529)
    private val cassetteGroup = listOf(284433, 448150, seriesId("cartoon|tt3061046"), seriesId("anime|tt3741634"))

    @Test
    fun assembleWebAndBadgeLoop() = verifyScenes(assembleGroup, "NUVIO_ASSEMBLE_FRAMES")

    @Test
    fun gearsReactorAndChronoLoop() = verifyScenes(gearsGroup, "NUVIO_GEARS_FRAMES")

    @Test
    fun cassetteKatanaBeachAndZipperLoop() = verifyScenes(cassetteGroup, "NUVIO_CASSETTE_FRAMES")

    private val fedoraGroup = listOf(84, seriesId("anime|tt0434665"), 656)
    private val balloonGroup = listOf(8864, 477962, 91361)
    private val doorGroup = listOf(313086, 228446, 17255, seriesId("anime|tt2560140"))

    @Test
    fun fedoraMaskAndBladesLoop() = verifyScenes(fedoraGroup, "NUVIO_FEDORA_FRAMES")

    @Test
    fun hourglassBalloonAndPumpkinLoop() = verifyScenes(balloonGroup, "NUVIO_BALLOON_FRAMES")

    @Test
    fun hauntingDoorVialAndScoutLoop() = verifyScenes(doorGroup, "NUVIO_DOOR_FRAMES")

    private val timeGroup = listOf(264, 328, 645)
    private val signalGroup = listOf(10, 263, 404609)
    private val compassGroup = listOf(295, 9485, seriesId("anime|tt0388629"), seriesId("cartoon|tt0417299"))

    @Test
    fun timeCarFossilAndBarrelLoop() = verifyScenes(timeGroup, "NUVIO_TIME_FRAMES")

    @Test
    fun sabersSignalAndLionLoop() = verifyScenes(signalGroup, "NUVIO_SIGNAL_FRAMES")

    @Test
    fun compassSpeedFlagAndElementsLoop() = verifyScenes(compassGroup, "NUVIO_COMPASS_FRAMES")

    private val sheriffGroup = listOf(
        seriesId("series|tt1520211"), seriesId("series|tt13443470"), seriesId("anime|tt1355642")
    )

    @Test
    fun sheriffRavenAndAlchemyLoop() = verifyScenes(sheriffGroup, "NUVIO_SHERIFF_FRAMES")

    private val sawGroup = listOf(
        seriesId("anime|tt13616990"), seriesId("anime|tt0103369"),
        seriesId("anime|tt0168366"), seriesId("anime|tt4279012")
    )

    @Test
    fun sawCrescentCaptureAndElevatorLoop() = verifyScenes(sawGroup, "NUVIO_SAW_FRAMES")

    private val animatedCartoons = listOf(
        seriesId("cartoon|tt2861424"), seriesId("cartoon|tt0096697"), seriesId("cartoon|tt0206512"))
    private val animatedSeries = listOf(
        seriesId("series|tt3581920"), seriesId("series|tt2442560"), seriesId("series|tt5180504"))
    private val animatedAdventure = listOf(5039, 8945, seriesId("anime|tt9335498"), seriesId("anime|tt0213338"))

    @Test
    fun portalDonutAndPineappleLoop() = verifyScenes(animatedCartoons, "NUVIO_PORTAL_FRAMES")

    @Test
    fun guitarRazorAndWolfLoop() = verifyScenes(animatedSeries, "NUVIO_GUITAR_FRAMES")

    @Test
    fun jungleRoadWaveAndBebopLoop() = verifyScenes(animatedAdventure, "NUVIO_JUNGLE_FRAMES")

    @Test
    fun cartoonMotionsLoop() = verifyScenes(listOf(
        seriesId("cartoon|tt0760437"), seriesId("cartoon|tt0149460"), seriesId("cartoon|tt0063950")
    ), "NUVIO_CARTOON_FRAMES")

    @Test
    fun seriesMotionsLoop() = verifyScenes(listOf(
        seriesId("series|tt4574334"), seriesId("series|tt5753856"), seriesId("series|tt0944947")
    ), "NUVIO_SERIES_FRAMES")

    @Test
    fun movieAndAnimeMotionsLoop() = verifyScenes(listOf(
        726871, 553717, seriesId("anime|tt0877057"), seriesId("anime|tt0409591")
    ), "NUVIO_FILM_ANIME_FRAMES")

    @Test
    fun newFilmAndSeriesPrintsLoop() {
        val films = listOf(2366, 2980, 230)
        val shows = listOf(1668 to "tt0108778", 93405 to "tt10919420")
        films.forEach { assertEquals(TrophyCategory.Films, worldArt.getValue(it).category) }
        val ids = films + shows.map { (tmdb, imdb) ->
            val id = seriesId("series|$imdb")
            val art = worldArt.getValue(id)
            assertEquals(TrophyCategory.Series, art.category)
            assertEquals(art, worldArt.getValue(seriesId("series|tmdb:tv:$tmdb")))
            id
        }
        assertEquals(5, ids.map { worldArt.getValue(it) }.distinct().size)
        verifyScenes(ids, "NUVIO_NEW_PRINT_FRAMES")
    }

    @Test
    fun cityPrintsLoopAndKeepSpiderCollectionsSeparate() {
        val films = listOf(556, 125574, 573436)
        val arts = (films + 531241).map { worldArt[it] ?: classicPrints.getValue(it) }
        assertEquals(4, arts.distinct().size)
        assertTrue(arts.all { it.category == TrophyCategory.Films })
        assertEquals(Story.Web, storyFor(arts.last()))
        val shows = listOf(2316 to "tt0386676", 136315 to "tt14452776").map { (tmdb, imdb) ->
            val id = seriesId("series|$imdb")
            assertEquals(TrophyCategory.Series, worldArt.getValue(id).category)
            assertEquals(worldArt.getValue(id), worldArt.getValue(seriesId("series|tmdb:tv:$tmdb")))
            id
        }
        verifyScenes(films + shows, "NUVIO_CITY_FRAMES")
    }

    @Test
    fun sitcomsAndHallowsLoop() {
        val shows = listOf(2692 to "tt0273855", 252 to "tt0460637", 1892 to "tt0098800", 1418 to "tt0898266", 1100 to "tt0460649")
        verifyScenes(listOf(1241) + seriesPrintIds(shows), "NUVIO_SITCOM_FRAMES")
    }

    @Test
    fun dramaPrintsLoop() {
        val shows = listOf(1405 to "tt0773262", 2288 to "tt0455275", 71446 to "tt6468322", 44217 to "tt2306299", 19885 to "tt1475582")
        verifyScenes(seriesPrintIds(shows), "NUVIO_DRAMA_FRAMES")
    }

    private fun seriesPrintIds(shows: List<Pair<Int, String>>): List<Int> {
        val ids = shows.map { (tmdb, imdb) ->
            val id = seriesId("series|$imdb")
            val art = worldArt.getValue(id)
            assertEquals(TrophyCategory.Series, art.category)
            assertEquals(art, worldArt.getValue(seriesId("series|tmdb:tv:$tmdb")))
            id
        }
        assertEquals(5, ids.map { worldArt.getValue(it) }.distinct().size)
        return ids
    }

    @Test
    fun fiveFranchisePrintsLoop() {
        verifyFilmPrints(listOf(9888, 86055, 2883, 87118, 8354), "NUVIO_FRANCHISE_FRAMES")
    }

    @Test
    fun fiveAdventurePrintsLoop() {
        verifyFilmPrints(listOf(422837, 1733, 304, 77816, 89137), "NUVIO_ADVENTURE_PRINTS")
    }

    @Test
    fun fiveDiscoveryPrintsLoop() {
        verifyFilmPrints(listOf(63043, 52984, 137696, 137697, 391860), "NUVIO_DISCOVERY_PRINTS")
    }

    @Test
    fun fiveEscapePrintsLoop() {
        verifyFilmPrints(listOf(363369, 185103, 435259, 14740, 86119), "NUVIO_ESCAPE_PRINTS")
    }

    private fun verifyFilmPrints(films: List<Int>, output: String) {
        val prints = films.map { worldArt.getValue(it) }
        assertEquals(5, prints.distinct().size)
        assertTrue(prints.all { it.category == TrophyCategory.Films && it.illustration != null })
        assertTrue(films.none { it in classicPrints })
        verifyScenes(films, output)
    }

    private fun verifyScenes(ids: List<Int>, outputVariable: String) {
        assertTrue(ids.all(::hasLivingScene))
        assertTrue(hasLivingScene(9818))
        assertFalse(hasLivingScene(999999))
        val time = androidx.compose.runtime.mutableStateOf(0f)
        val columns = when (ids.size) { 12 -> 4; 4 -> 2; else -> minOf(ids.size,3) }
        val cell = when (columns) { 1 -> 640.dp; 2 -> 340.dp; 4 -> 240.dp; else -> 300.dp }
        compose.setContent {
            ApexTheme {
                Column(Modifier.testTag("living").background(Color(0xFF0C0C0D))) {
                    ids.chunked(columns).forEach { row ->
                        Row {
                            row.forEach { id ->
                                CollectionMedal(id, Modifier.size(cell), 1f, 1f, time)
                            }
                        }
                    }
                }
            }
        }
        fun frame(t: Float): java.awt.image.BufferedImage {
            compose.runOnIdle { time.value = t }
            return compose.onNodeWithTag("living").captureToImage().toAwtImage()
        }
        val first = frame(0f)
        val second = frame(.173f)
        val peak = frame(.48f)
        val late = frame(.796f)
        val width = first.width / columns
        ids.forEachIndexed { index, id ->
            var changed = 0
            for (y in 0 until width) for (x in 0 until width) {
                val px = index % columns * width + x
                val py = index / columns * width + y
                if (first.getRGB(px,py) != second.getRGB(px,py) || first.getRGB(px,py) != peak.getRGB(px,py) ||
                    first.getRGB(px,py) != late.getRGB(px,py)) {
                    changed++
                    assertTrue(kotlin.math.hypot(x - width * .5, y - width * .5) < width * .45, "Rim moved for $id")
                }
            }
            assertTrue(changed > 50, "Static scene for $id")
        }
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(second, "png", java.io.File("build/cinema-living.png"))
            javax.imageio.ImageIO.write(first, "png", java.io.File("build/cinema-living-start.png"))
        }
        val end = frame(1f)
        for (y in 0 until first.height step 3) for (x in 0 until first.width step 3) {
            val original = java.awt.Color(first.getRGB(x,y))
            val last = java.awt.Color(end.getRGB(x,y))
            val error = kotlin.math.abs(original.red-last.red) + kotlin.math.abs(original.green-last.green) +
                kotlin.math.abs(original.blue-last.blue)
            assertTrue(error < 24, "Loop mismatch at $x,$y: $error")
        }
        val output = System.getenv(outputVariable) ?: return
        val folder = java.io.File(output).apply { mkdirs() }
        repeat(288) { i ->
            javax.imageio.ImageIO.write(frame(i / 288f), "png", java.io.File(folder, "frame$i.png"))
        }
    }

    @Test
    fun bronzeDragonKeepsItsSilhouetteAndLoops() {
        val clock = androidx.compose.runtime.mutableStateOf(0f)
        compose.setContent {
            Box(Modifier.background(Color(0xFF0B0B0D)).padding(16.dp)) {
                CollectionMedal(931431, Modifier.size(640.dp).testTag("dragon"), 1f, 1f, clock)
            }
        }
        fun frame(t: Float): java.awt.image.BufferedImage {
            compose.runOnIdle { clock.value = t }
            return compose.onNodeWithTag("dragon").captureToImage().toAwtImage()
        }
        val first = frame(0f)
        val end = frame(1f)
        val second = frame(.35f)
        var mismatch = 0
        var changed = 0
        for (y in 0 until first.height step 2) for (x in 0 until first.width step 2) {
            if (first.getRGB(x,y) != end.getRGB(x,y)) mismatch++
            if (first.getRGB(x,y) != second.getRGB(x,y)) changed++
        }
        assertTrue(mismatch < first.width * first.height / 1000, "Loop seam: $mismatch")
        assertTrue(changed > 1500)
        val output = System.getenv("NUVIO_DRAGON_FRAMES") ?: return
        val folder = java.io.File(output).apply { mkdirs() }
        repeat(360) { i ->
            javax.imageio.ImageIO.write(frame(i / 360f), "png", java.io.File(folder, "frame$i.png"))
        }
    }

    @Test
    fun illustratedWorlds() {
        val corpseParty = worldArt.getValue(seriesId("anime|tt3127798"))
        assertEquals(corpseParty, worldArt[seriesId("series|tmdb:61178")])
        assertNotEquals(corpseParty, worldArt.getValue(737382))
        val ids = worldArt.keys.distinctBy { worldArt.getValue(it) }
        assertEquals(131, ids.size)
        val illustrated = ids.filter { worldArt.getValue(it).sheet == worldArt.getValue(1575).sheet }
        assertEquals((0..15).toSet(), illustrated.map { worldArt.getValue(it).index }.toSet())
        compose.setContent {
            ApexTheme {
                Column(Modifier.testTag("worlds").background(Color.Black)) {
                    ids.chunked(12).forEach { row ->
                        Row {
                            row.forEach { PlatinumEmblem(true, 1f, Modifier.size(82.dp), it) }
                        }
                    }
                }
            }
        }
        val image = compose.onNodeWithTag("worlds").captureToImage().toAwtImage()
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(image, "png", java.io.File("build/cinema-worlds.png"))
        }
    }

    @Test
    fun conceptInteriorsAndFourStoneRims() {
        compose.setContent {
            ApexTheme {
                Column(Modifier.testTag("pieces").background(Color.Black).padding(10.dp)) {
                    Row {
                        listOf(264, 328, 1241, 645, 931431).forEach { id ->
                            PlatinumEmblem(true, 1f, Modifier.size(196.dp), id)
                        }
                    }
                    filmGoals.chunked(4).forEach { goals ->
                        Row {
                            goals.forEach { goal ->
                                FilmSculpture(goal, true, Modifier.width(245.dp).height(203.dp).padding(6.dp))
                            }
                        }
                    }
                }
            }
        }
        val image = compose.onNodeWithTag("pieces").captureToImage().toAwtImage()
        assertTrue(image.width > image.height)
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(image, "png", java.io.File("build/cinema-pieces.png"))
        }
    }

    @Test
    fun catalogUsesStableCollectionIdsAndUniqueDesigns() {
        assertEquals(TrophyDesign.Wizard, trophyCatalog[1241])
        assertEquals(examples.map { it.first }.toSet(), trophyCatalog.keys)
        assertEquals(TrophyDesign.Dragon, trophyCatalog[931431])
        assertEquals(trophyCatalog[931431], trophyCatalog[9818])
        assertEquals(examples.size - 1, trophyCatalog.values.distinct().size)
        assertNull(trophyCatalog[999999])
        assertNotEquals(trophyTint(999999), trophyTint(999998))
    }

    @Test
    fun rendersEveryInsigniaAndReelFallback() {
        compose.setContent {
            ApexTheme {
                Column(Modifier.testTag("catalog").background(Color(0xFF0D1421)).padding(12.dp)) {
                    examples.chunked(4).forEach { row ->
                        Row {
                            row.forEach { (id, name) ->
                                Column(Modifier.width(180.dp).height(155.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    PlatinumEmblem(true, 1f, Modifier.size(126.dp), id)
                                    Text(name, color = Color.White, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                    Row {
                        listOf("Bloqueada", "Em progresso", "Platinada", "Automática").forEachIndexed { i, text ->
                            Column(Modifier.width(180.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                PlatinumEmblem(i >= 2, if (i == 0) 0f else .75f, Modifier.size(105.dp),
                                    if (i == 3) 999999 else 1241)
                                Text(text, color = Color(0xFFB6CEED), fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("CA").assertDoesNotExist()
        if (System.getenv("NUVIO_CINEMA_PREVIEW") == "1") {
            javax.imageio.ImageIO.write(compose.onNodeWithTag("catalog").captureToImage().toAwtImage(),
                "png", java.io.File("build/cinema-emblems.png"))
        }
    }

    @OptIn(coil3.annotation.DelicateCoilApi::class)
    @Test
    fun rendersLogoAndFallsBackToArtworkOnDecodeError() {
        val context = coil3.PlatformContext.INSTANCE
        val previous = coil3.SingletonImageLoader.get(context)
        fun png(color: Int): ByteArray {
            val image = java.awt.image.BufferedImage(80, 40, java.awt.image.BufferedImage.TYPE_INT_ARGB)
            for (x in 0 until 80) for (y in 0 until 40) image.setRGB(x, y, color)
            return java.io.ByteArrayOutputStream().apply { javax.imageio.ImageIO.write(image, "png", this) }.toByteArray()
        }
        val logo = png(0xff000000.toInt())
        val art = png(0xffffffff.toInt())
        val loader = coil3.ImageLoader.Builder(context).components {
            add(coil3.intercept.Interceptor { chain ->
                val data = when (chain.request.data.toString().substringAfterLast('/')) {
                    "logo.png" -> logo
                    "art.jpg" -> art
                    else -> byteArrayOf(0)
                }
                chain.withRequest(chain.request.newBuilder().data(data).build()).proceed()
            })
        }.build()
        try {
            coil3.SingletonImageLoader.setUnsafe(loader)
            compose.setContent {
                Row {
                    PlatinumEmblem(true, 1f, Modifier.size(120.dp).testTag("logo"), 999999, "/logo.png")
                    PlatinumEmblem(true, 1f, Modifier.size(120.dp).testTag("art"), 999999, "/bad.png", "/art.jpg")
                }
            }
            fun bright(tag: String): Boolean {
                val image = compose.onNodeWithTag(tag).captureToImage().toAwtImage()
                return (image.getRGB(image.width / 2, image.height / 2) and 255) > 160
            }
            compose.waitUntil(5000) { bright("logo") && bright("art") }
        } finally {
            coil3.SingletonImageLoader.setUnsafe(previous)
            loader.shutdown()
        }
    }

    @Test
    fun compactAndEarnedStatesKeepTheirOriginalArtAfterNewReleases() {
        val a = CinemaFilm(1, "A", null)
        val b = CinemaFilm(2, "B", null)
        val item = FranchiseProgress(1241, "Localized", listOf(a, b), emptyList(), Platinum("2025-01-01", setOf(1,2)))
        // Compare the same screen coordinates to avoid subpixel rasterization differences.
        val current = androidx.compose.runtime.mutableStateOf(item)
        compose.setContent {
            ApexTheme {
                Box(Modifier.background(Color.Black)) {
                    PlatinumEmblem(current.value, Modifier.size(48.dp).testTag("medal"))
                }
            }
        }
        fun pixels(): List<Int> {
            val image = compose.onNodeWithTag("medal").captureToImage().toAwtImage()
            return image.getRGB(0, 0, image.width, image.height, null, 0, image.width).toList()
        }
        val original = pixels()
        compose.runOnIdle { current.value = item.copy(remaining = listOf(a.copy(id = 3))) }
        val expanded = pixels()
        assertEquals(original, expanded)
        assertEquals(MedalRank.Silver, current.value.medalRank)
        compose.runOnIdle { current.value = item.copy(platinum = null, watched = listOf(a), remaining = listOf(b)) }
        assertNotEquals(expanded, pixels())
    }
}
