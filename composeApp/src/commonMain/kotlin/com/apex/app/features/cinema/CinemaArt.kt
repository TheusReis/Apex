package com.apex.app.features.cinema

import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import apex.composeapp.generated.resources.*
import org.jetbrains.compose.resources.imageResource

// Pixel rectangles in the unmodified concept sheets, excluding the printed captions.
private data class Art(val x: Int, val y: Int, val w: Int, val h: Int = w)
internal val classicPrints = listOf(264, 328, 1241, 645, 10, 263, 404609, 295, 86311, 531241, 726871, 9485,
    84, 10194, 2344, 119).mapIndexed { index, id ->
    id to WorldArt(if (index < 12) Res.drawable.cinema_print_0 else Res.drawable.cinema_print_1, index % 12)
}.toMap()

private val trophies = mapOf(
    5 to Art(50, 570, 350, 317), 10 to Art(451, 547, 304, 340),
    25 to Art(826, 560, 310, 327), 100 to Art(1180, 516, 399, 371),
    50 to Art(85, 30, 490, 537), 250 to Art(700, 24, 468, 546),
    500 to Art(110, 580, 450, 622), 1000 to Art(675, 628, 495, 575),
)

@Composable
internal fun CollectionMedal(id: Int, modifier: Modifier, light: Float, progress: Float, inspection: State<Float>? = null,
    rank: MedalRank = MedalRank.Silver,
) {
    val art = worldArt[id] ?: classicPrints[id]
    val resource = art?.sheet ?: if (trophyCatalog[id] == TrophyDesign.Dragon) Res.drawable.cinema_dragon else null
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(1f)) {
        val frames = imageResource(Res.drawable.cinema_medal_ranks)
        val bitmap = resource?.let { imageResource(it) }
        val illustration = remember(art, inspection == null) {
            if (inspection == null && storyFor(art) == Story.Wizard) WizardMotion()
            else art?.illustration?.invoke()
        }
        val shelfFossil = if (inspection == null && bitmap != null && storyFor(art) == Story.Fossil) {
            remember(bitmap) {
                val cell = bitmap.width / 4
                val pad = (cell * .02f).toInt()
                fossilPrint(bitmap, IntOffset(cell + pad, pad), cell - 2 * pad)
            }
        } else null
        val scene = if (inspection != null && bitmap != null) remember(id, bitmap) {
            livingScene(id, bitmap, art)
        } else null
        CompositionLocalProvider(LocalDensity provides density) {
            Canvas(modifier.graphicsLayer { alpha = light }) {
                val side = size.minDimension
                val upper = rank.ordinal < 3
                val top = if (upper) 0 else 476
                val height = if (upper) 476 else 548
                val radius = side * rank.radius / 548f
                val diameter = (radius * 2 + 2).toInt()
                val edge = (side.toInt() - diameter) / 2
                clipPath(Path().apply { addOval(Rect(center, radius)) }) {
                    drawCircle(Color(0xFF101417))
                    if (illustration != null) {
                        val factor = diameter / 400f
                        withTransform({
                            translate(edge.toFloat(), edge.toFloat())
                            scale(factor, factor, Offset.Zero)
                        }) { illustration.paint(this, inspection?.value ?: 0f) }
                    } else if (shelfFossil != null) {
                        drawImage(shelfFossil, dstOffset = IntOffset(edge, edge),
                            dstSize = IntSize(diameter, diameter), filterQuality = FilterQuality.Medium)
                    } else if (bitmap != null) {
                        val columns = if (art == null || art.sheet == Res.drawable.cinema_supernatural) 1 else 4
                        val index = art?.index ?: 0
                        val cell = bitmap.width.toFloat() / columns
                        val pad = (cell * .02f).toInt()
                        val crop = cell.toInt() - pad * 2

                        val origin = IntOffset((index % columns * cell).toInt() + pad,
                            (index / columns * cell).toInt() + pad)
                        drawImage(bitmap, origin, IntSize(crop, crop),
                            IntOffset(edge, edge), IntSize(diameter, diameter),
                            filterQuality = FilterQuality.Medium)
                        if (scene != null && inspection != null) {
                            val factor = diameter / 400f
                            withTransform({
                                translate(edge.toFloat(), edge.toFloat())
                                scale(factor, factor, Offset.Zero)
                            }) {
                                scene.paint(this, inspection.value)
                            }
                        }
                    }
                }
                val width = (side * 512 / 548).toInt()
                val frameHeight = (side * height / 548).toInt()
                drawImage(frames, IntOffset(rank.ordinal % 3 * 512, top), IntSize(512, height),
                    IntOffset((side.toInt() - width) / 2, (side / 2 - (rank.centerY - top) * side / 548).toInt()),
                    IntSize(width, frameHeight), filterQuality = FilterQuality.Medium)
                if (progress > 0f && progress < 1f) {
                    val arc = radius - side * .01f
                    drawArc(ice, -90f, 360f * progress, false, center - Offset(arc, arc),
                        Size(arc * 2, arc * 2), style = Stroke(side * .018f))
                }
            }
        }
    }
}

@Composable
internal fun FilmSculpture(goal: Int, earned: Boolean, modifier: Modifier) {
    val art = trophies.getValue(goal)
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(1f)) {
    val bitmap = imageResource(if (goal in listOf(5, 10, 25, 100)) Res.drawable.cinema_original else Res.drawable.cinema_sculptures)
    CompositionLocalProvider(LocalDensity provides density) {
    Canvas(modifier) {
        val scale = minOf(size.width / art.w, size.height / art.h)
        val w = (scale * art.w).toInt()
        val h = (scale * art.h).toInt()
        drawImage(bitmap, IntOffset(art.x, art.y), IntSize(art.w, art.h),
            IntOffset(((size.width - w) / 2).toInt(), ((size.height - h) / 2).toInt()),
            IntSize(w, h), alpha = if (earned) 1f else .57f, filterQuality = FilterQuality.Medium)
    }
    }
    }
}
