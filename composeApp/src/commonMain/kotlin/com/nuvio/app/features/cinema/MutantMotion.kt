package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.cos
import kotlin.math.sin

internal class MutantMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val hub = Offset(204f, 172f)
    private val ice = Color(0xffa3faff)
    private val steel = Color(0xff477ca4)
    private val ink = Color(0xff06132a)
    private val dome = Brush.radialGradient(
        listOf(Color(0xff489dc6), Color(0xff123963), ink), hub, 205f
    )
    private val bridge = Path().apply {
        moveTo(103f, 400f)
        lineTo(183f, 231f)
        lineTo(225f, 231f)
        lineTo(305f, 400f)
        close()
    }

    private fun ease(value: Float): Float {
        val x = value.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = phase % 1f
        val opening = ease((t - .12f) / .23f) * ease((.91f - t) / .23f)
        val power = ease((t - .03f) / .08f) * ease((.99f - t) / .07f)
        val travel = 126f * opening
        if (travel > 0f) {
            chamber(t)
            clipRect(right = 204f - travel) { drawImage(source, Offset(-travel, 0f)) }
            clipRect(left = 204f + travel) { drawImage(source, Offset(travel, 0f)) }
        } else {
            drawImage(source)
        }
        for (side in intArrayOf(-1, 1)) {
            val x = 204f + side * travel
            val start = Offset(x, 190f - 211f * power)
            val end = Offset(x, 190f + 211f * power)
            drawLine(ink, start, end, 10f, alpha = power * .7f)
            drawLine(ice, start, end, 6f, alpha = power * .3f)
            drawLine(ice, start, end, 1.6f, alpha = power)
        }
    }

    private fun DrawScope.chamber(t: Float) {
        drawRect(dome)
        val scan = (t * 3f % 1f) * 250f
        for (i in 1..12) {
            val radius = 21f * i
            drawCircle(ink, radius, hub, .65f, Stroke(4f))
            drawCircle(steel, radius + 2f, hub, style = Stroke(1f))
            val count = i * 8
            for (j in 0 until count) {
                val angle = 6.283185f * j / count
                val ray = Offset(cos(angle), sin(angle))
                val lamp = hub + ray * (radius - 10f)
                val pulse = .5f + .5f * sin(18.849556f * t + j * 71f + i * 39f)
                drawLine(ice, lamp - ray * 2f, lamp + ray * 2f, 2f, alpha = .1f + pulse * pulse * .8f)
            }
        }
        drawCircle(ice, scan, hub, .22f, Stroke(7f))
        drawCircle(ice, scan, hub, .7f, Stroke(1f))
        drawPath(bridge, ink)
        clipPath(bridge) {
            for (i in 1..12) {
                val y = 231f + i * i * 1.2f
                drawLine(steel, Offset(100f, y), Offset(310f, y), 2f, alpha = .55f)
            }
        }
        for (sign in intArrayOf(-1, 1)) {
            val near = Offset(204f + 101f * sign, 400f)
            val far = Offset(204f + 21f * sign, 231f)
            drawLine(steel, near, far, 9f)
            drawLine(ice, near, far, 2f)
        }
        drawOval(ink, Offset(161f, 219f), Size(86f, 27f))
        drawOval(ice, Offset(161f, 217f), Size(86f, 24f), style = Stroke(2f))
        drawRect(ink, Offset(196f, 178f), Size(16f, 52f))
        drawRect(steel, Offset(199f, 181f), Size(3f, 46f))
        drawCircle(ink, 23f, hub)
        drawCircle(Brush.radialGradient(listOf(ice, steel, ink), Offset(197f, 161f), 32f), 20f, hub)
        drawLine(ink, Offset(183f, 174f), Offset(225f, 174f), 9f)
        drawLine(ice, Offset(188f, 174f), Offset(220f, 174f), 3f)
    }
}
