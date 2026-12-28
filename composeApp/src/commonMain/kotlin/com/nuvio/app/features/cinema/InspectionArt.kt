package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import nuvio.composeapp.generated.resources.*
import kotlin.math.*
import com.nuvio.app.features.cinema.Motion.*

internal enum class Motion { Headlights, Glow, Dust, Rain, Stars, Sparks, Sweep, Signal, Rings, Code, Sand, Snow, Smoke, Water, Flash }
internal data class InspectionArt(val motion: Motion, val color: Color, val x: Int, val y: Int)

private val gold = Color(0xFFFFCE70)
private val sky = Color(0xFF77DFFF)
private val ruby = Color(0xFFFF5834)
private val green = Color(0xFF79EC87)
private val lilac = Color(0xFFE5AEFF)
private val pearl = Color(0xFFFFF3DC)
private fun fx(m: Motion, color: Color, x: Int, y: Int) = InspectionArt(m, color, x, y)

// Atlas order. Anchors are percentages of the inner illustration, not screen coordinates.
private val motions by lazy {
    mapOf(
        Res.drawable.cinema_supernatural to listOf(fx(Headlights, gold, 50, 70)),
        Res.drawable.cinema_print_0 to listOf(
            fx(Water, sky, 27, 76), fx(Sweep, pearl, 64, 31), fx(Stars, gold, 50, 45), fx(Sweep, gold, 55, 50),
            fx(Glow, lilac, 50, 49), fx(Stars, pearl, 51, 24), fx(Sweep, gold, 71, 36), fx(Rings, gold, 50, 49),
            fx(Sweep, pearl, 47, 52), fx(Rings, ruby, 51, 49), fx(Sand, gold, 55, 72), fx(Signal, gold, 62, 63)),
        Res.drawable.cinema_print_1 to listOf(
            fx(Dust, gold, 38, 50), fx(Stars, pearl, 53, 49), fx(Code, green, 50, 50), fx(Sweep, gold, 52, 54),
            fx(Water, lilac, 48, 81), fx(Smoke, green, 65, 70), fx(Rain, green, 49, 46), fx(Signal, ruby, 51, 38),
            fx(Sweep, gold, 50, 72), fx(Water, sky, 22, 45), fx(Dust, pearl, 27, 62), fx(Sand, ruby, 66, 60)),
        Res.drawable.cinema_print_2 to listOf(
            fx(Sparks, gold, 77, 76), fx(Sweep, pearl, 50, 42), fx(Signal, gold, 37, 58), fx(Dust, gold, 41, 66),
            fx(Rain, sky, 57, 56), fx(Glow, gold, 52, 65), fx(Smoke, ruby, 30, 31), fx(Flash, pearl, 36, 47),
            fx(Glow, gold, 21, 67), fx(Dust, pearl, 53, 30), fx(Signal, ruby, 50, 46), fx(Sweep, sky, 48, 53)),
        Res.drawable.cinema_print_3 to listOf(
            fx(Glow, sky, 50, 50), fx(Rings, pearl, 50, 50), fx(Water, sky, 57, 73), fx(Sweep, lilac, 54, 55),
            fx(Rings, green, 50, 51), fx(Signal, gold, 44, 66), fx(Sweep, pearl, 51, 53), fx(Glow, gold, 48, 50),
            fx(Sparks, gold, 68, 36), fx(Signal, pearl, 52, 65), fx(Snow, sky, 43, 60), fx(Smoke, green, 42, 35)),
        Res.drawable.cinema_print_4 to listOf(
            fx(Snow, pearl, 50, 50), fx(Flash, ruby, 50, 30), fx(Dust, gold, 57, 55), fx(Sand, gold, 46, 37),
            fx(Stars, lilac, 41, 36), fx(Rain, sky, 53, 42), fx(Smoke, pearl, 33, 24), fx(Snow, sky, 65, 35),
            fx(Water, sky, 60, 89), fx(Smoke, pearl, 60, 30), fx(Glow, ruby, 50, 23), fx(Stars, gold, 50, 59)),
        Res.drawable.cinema_print_5 to listOf(
            fx(Dust, lilac, 32, 46), fx(Sweep, ruby, 42, 26), fx(Sweep, sky, 50, 54), fx(Water, pearl, 38, 50),
            fx(Stars, lilac, 46, 33), fx(Stars, sky, 68, 29), fx(Rings, green, 63, 47), fx(Snow, pearl, 22, 36),
            fx(Glow, gold, 47, 49), fx(Stars, lilac, 47, 30), fx(Water, sky, 32, 80), fx(Rings, green, 49, 51)),
        Res.drawable.cinema_print_6 to listOf(
            fx(Flash, sky, 56, 22), fx(Rings, sky, 44, 45), fx(Flash, sky, 49, 16), fx(Sweep, ruby, 50, 48),
            fx(Dust, ruby, 59, 69), fx(Sparks, gold, 67, 53), fx(Sweep, gold, 53, 64), fx(Stars, pearl, 61, 34),
            fx(Signal, green, 52, 45), fx(Stars, gold, 47, 34), fx(Glow, ruby, 48, 59), fx(Sweep, lilac, 51, 42)),
        Res.drawable.cinema_illustrations to listOf(
            fx(Glow, gold, 60, 46), fx(Signal, ruby, 72, 76), fx(Water, sky, 61, 66), fx(Dust, gold, 55, 63),
            fx(Sweep, ruby, 45, 38), fx(Sand, gold, 42, 85), fx(Sparks, ruby, 45, 78), fx(Sweep, pearl, 51, 45),
            fx(Dust, sky, 46, 30), fx(Stars, green, 52, 51), fx(Sweep, sky, 57, 48), fx(Flash, green, 48, 46),
            fx(Dust, green, 52, 53), fx(Signal, lilac, 30, 53), fx(Dust, pearl, 56, 38), fx(Water, sky, 70, 62))
    )
}

internal fun inspectionArt(id: Int): InspectionArt {
    if (trophyCatalog[id] == TrophyDesign.Dragon) return fx(Sparks, ruby, 52, 92)
    val art = worldArt[id] ?: classicPrints[id] ?: return fx(Sweep, trophyTint(id), 50, 50)
    val sheet = art.sheet ?: return fx(Sweep, trophyTint(id), 50, 50)
    return motions.getValue(sheet)[art.index]
}

internal fun DrawScope.drawInspection(art: InspectionArt, t: Float, rank: MedalRank) {
    val d = size.minDimension * .94f
    val r = d * rank.radius / 548f
    val anchor = center + Offset((art.x - 50) * r / 50, (art.y - 50) * r / 50)
    val color = art.color
    val angle = t * 2f * PI.toFloat()
    val pulse = .5f - .5f * cos(angle * 3)
    fun light(at: Offset, radius: Float, strength: Float, tint: Color = color) {
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = strength), Color.Transparent), at, radius), radius, at)
    }
    clipPath(Path().apply { addOval(Rect(center, r)) }) {
        when (art.motion) {
            Headlights -> {
                for (offset in listOf(-.61f, -.48f, .48f, .61f)) {
                    val lamp = anchor + Offset(offset * r, 0f)
                    light(lamp, r * .22f, .48f * pulse)
                    light(lamp, r * .07f, .78f * pulse, pearl)
                }
            }
            Glow -> light(anchor, r * .47f, .08f + .37f * pulse)
            Signal -> light(anchor, r * .26f, .51f * pulse.pow(3))
            Flash -> {
                val flicker = (.5f + .5f * cos(angle * 2)).pow(8) * (.55f + .25f * cos(angle * 17) + .2f * cos(angle * 31))
                light(anchor, r, .34f * flicker)
            }
            Sweep -> {
                val a = anchor + Offset((t * 2 % 1f - .5f) * r * 5f, 0f)
                val skew = Offset(.32f * r, .13f * r)
                drawRect(Brush.linearGradient(listOf(Color.Transparent, color.copy(alpha = .25f), Color.Transparent), a - skew, a + skew))
            }
            Rings -> repeat(3) {
                val k = (t * 2 + it / 3f) % 1f
                drawCircle(color.copy(alpha = sin(k * PI.toFloat()) * .23f), r * k, anchor, style = Stroke(d * .004f))
            }
            Code -> repeat(21) { col ->
                val x = center.x - r + r * col / 10
                val y = center.y - r + ((t * (2 + col % 3) + col * .618f) % 1f) * 2.6f * r
                repeat(7) { j ->
                    val p = Offset(x, y - j * r * .081f)
                    if ((p - center).getDistance() < r) {
                        drawRect(green.copy(alpha = .72f - j * .1f), p, Size(r * .025f, r * .053f),
                            style = Stroke(r * .008f))
                    }
                }
            }
            else -> repeat(32) { i ->
                val u = (i * .618034f) % 1f
                val v = (i * .38197f * i) % 1f
                val k = (t * (1 + i % 3) + v) % 1f
                val a = sin(k * PI.toFloat())
                val point = anchor + Offset((u - .5f) * 1.85f, (v - .5f) * 1.6f) * r
                val ink = color.copy(alpha = .55f * a)
                when (art.motion) {
                    Stars -> {
                        val len = d * .016f * a.pow(6)
                        light(point, len + 1f, a.pow(6) * .65f)
                        if (len > 1f) repeat(2) { turn ->
                            val axis = if (turn == 0) Offset(len, 0f) else Offset(0f, len)
                            drawLine(ink, point - axis, point + axis, d * .002f)
                        }
                    }
                    Smoke, Sparks -> {
                        val smoke = art.motion == Smoke
                        val p = anchor + Offset((u - .5f) * (if (smoke) .45f else 1.8f) + .1f * sin(angle + i), -k * 1.55f) * r
                        if (smoke) light(p, r * (.13f + .35f * k), a * .065f)
                        else drawCircle(ink, d * (.0015f + u * .003f), p)
                    }
                    Rain, Snow -> {
                        val rain = art.motion == Rain
                        val p = point.copy(y = center.y + (k * 2 - 1) * r,
                            x = point.x + (if (rain) -.16f * k else .1f * sin(angle + i)) * r)
                        if (rain) drawLine(ink, p, p + Offset(-.009f, .083f) * r, d * .0015f)
                        else drawCircle(ink, d * (.002f + .003f * u), p)
                    }
                    Water, Sand -> {
                        val water = art.motion == Water
                        val p = anchor + Offset((k * 2 - 1) * .95f, (u - .5f) * .57f + .038f * sin(angle * 2 + i)) * r
                        drawLine(ink.copy(alpha = a * .34f), p, p + Offset(r * (if (water) .14f else .052f), 0f), d * .002f)
                    }
                    else -> drawCircle(ink, d * .0028f, point + Offset(sin(angle + i), -k) * r * .3f)
                }
            }
        }
    }
    rotate(t * 360f) { drawArc(Brush.sweepGradient(listOf(Color.Transparent, pearl.copy(alpha = .6f), Color.Transparent,
        Color.Transparent), center), 0f, 360f, false, center - Offset(d * .475f, d * .475f),
        Size(d * .95f, d * .95f), style = Stroke(d * .027f)) }
    repeat(4) { i ->
        val strength = (.5f + .5f * cos(angle - i * PI.toFloat() / 2)).pow(22)
        light(center + Offset(sin(i * PI.toFloat() / 2), -cos(i * PI.toFloat() / 2)) * d * .455f, d * .05f, .8f * strength, pearl)
    }
}
