package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.sin
import kotlin.random.Random

internal class SnowMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val cloud = Path().apply {
        moveTo(303f, 46f)
        cubicTo(303f, 40f, 312f, 35f, 320f, 36f)
        quadraticBezierTo(325f, 23f, 342f, 27f)
        cubicTo(346f, 14f, 372f, 10f, 377f, 27f)
        quadraticBezierTo(392f, 21f, 398f, 35f)
        lineTo(400f, 35f)
        lineTo(400f, 49f)
        lineTo(391f, 49f)
        quadraticBezierTo(384f, 54f, 370f, 50f)
        quadraticBezierTo(345f, 57f, 339f, 50f)
        lineTo(303f, 49f)
        close()
    }
    private val sky = ImageBitmap(400, 400).also {
        val canvas = Canvas(it)
        val paint = Paint()
        canvas.drawImage(source, Offset.Zero, paint)
        canvas.clipRect(302f, 13f, 400f, 54f)
        canvas.drawImage(source, Offset(103f, 0f), paint)
    }
    private val flake = Path().apply {
        moveTo(-1f, -.3f)
        lineTo(-.34f, -1f)
        lineTo(.78f, -.7f)
        lineTo(1f, .42f)
        lineTo(.18f, 1f)
        lineTo(-.83f, .66f)
        close()
    }
    private class Drift(random: Random, val depth: Int) {
        val x = random.nextFloat() * 420f
        val y = random.nextFloat() * 420f
        val angle = random.nextFloat() * tau
        val radius = (.63f + random.nextFloat() * .72f) * depth
        val tint = Color(0xFFFFF7E9).copy(alpha = .34f + depth * .16f)
    }
    private val snow = Random(917).let { rng ->
        List(216) { Drift(rng, if (it < 132) 1 else if (it < 196) 2 else 3) }
    }
    // Distant flakes disappear behind the hood and coat.
    private val backdrop = Path().apply {
        moveTo(0f, 0f)
        lineTo(400f, 0f)
        lineTo(400f, 400f)
        lineTo(316f, 400f)
        quadraticBezierTo(307f, 309f, 278f, 276f)
        cubicTo(349f, 207f, 284f, 78f, 195f, 78f)
        cubicTo(95f, 78f, 33f, 214f, 115f, 281f)
        quadraticBezierTo(85f, 319f, 67f, 400f)
        lineTo(0f, 400f)
        close()
    }

    // Keep each cut inside the mountain backdrop and taper the motion to the trunk.
    private fun DrawScope.pine(x: Float, top: Int, base: Int, sway: Float) {
        for (row in top until base) {
            val h = (row - top).toFloat() / (base - top)
            val half = 10f + 25f * h
            clipRect(x - half, row.toFloat(), x + half, row + 1f) {
                translate(left = sway * (1f - h) * (1f - h)) { drawImage(source) }
            }
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val p = phase % 1f
        val t = tau * p
        drawImage(sky)
        val wind = 2f * t + .45f * sin(t)
        val drift = 22f * sin(wind) + 5f * sin(2f * wind)
        // Wrap only once the entire cloud has cleared the print.
        translate((270f + 540f * p + drift * .5f) % 540f - 420f, 1.8f * sin(2f * t)) {
            clipPath(cloud) { drawImage(source) }
            // Complete the cropped edge with the opposite end of the same cloud.
            scale(-1f, 1f, Offset(360f, 0f)) {
                clipRect(304f, 34f, 321f, 49f) {
                    clipPath(cloud) { drawImage(source) }
                }
            }
        }
        val gust = 2.2f + 2.6f * kotlin.math.cos(wind - .35f) + .8f * sin(7f * t)
        pine(45f, 100, 194, gust + .6f * sin(4f * t))
        pine(369f, 94, 190, gust * .84f + .9f * sin(5f * t))
        fun drawFlakes(start: Int, end: Int) {
            for (i in start until end) {
                val s = snow[i]
                val d = s.depth
                val flutter = sin(3f * t + s.angle)
                val x = (s.x + (420f * p + drift) * d +
                    6f * flutter + 420f) % 420f - 10f
                val y = (s.y + 420f * p * d + 8f * sin(wind + s.angle) +
                    4f * flutter + 420f) % 420f - 10f
                withTransform({
                    translate(x, y)
                    rotate(360f * p + s.angle * 57.3f, Offset.Zero)
                    scale(s.radius, s.radius, Offset.Zero)
                }) { drawPath(flake, s.tint) }
            }
        }
        clipPath(backdrop) { drawFlakes(0, 132) }
        drawFlakes(132, snow.size)
    }
}

