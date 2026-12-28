package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class IslandsMotion(private val source: ImageBitmap) : LivingScene {
    private val surface = PrintSurface()
    private val printSize = IntSize(400, 400)
    private val sky = ImageBitmap(400, 400)
    private val leader = ImageBitmap(400, 400)
    private val follower = ImageBitmap(400, 400)
    private val spray = Brush.radialGradient(
        listOf(Color(0xffd9ffff), Color(0x00d9ffff)), Offset.Zero, 26f
    )

    init {
        val background = Canvas(sky)
        val ink = Paint().apply { isAntiAlias = false }
        background.drawImage(source, Offset.Zero, ink)
        val pixels = source.toPixelMap()

        // Sample clear air on both sides of each wing. The green channel separates
        // dark blue ink from cloud even on the fine, partly transparent tails.
        fun extract(layer: ImageBitmap, xs: IntRange, ys: IntRange, inside: (Int, Int) -> Boolean) {
            val rider = Canvas(layer)
            for (x in xs) for (y in ys) {
                if (!inside(x, y)) continue
                val pixel = pixels[x, y]
                if (pixel.green >= .82f) continue
                // Blend clean cloud samples around the silhouette, avoiding vertical streaks.
                var air = Color(0xFFBCEBF0)
                var weight = .12f
                for (dy in -20..20 step 4) for (dx in -20..20 step 4) {
                    val sample = pixels[x+dx,y+dy]
                    if (sample.green < .78f) continue
                    val w = 1f/(16+dx*dx+dy*dy)
                    weight += w
                    air = lerp(air,sample,w/weight)
                }
                val opacity = ((air.green - pixel.green) / (air.green - .23f).coerceAtLeast(.3f)).coerceIn(0f, 1f)
                if (opacity < .055f) continue
                val left = x.toFloat()
                val upper = y.toFloat()
                ink.color = air
                background.drawRect(left, upper, left + 1, upper + 1, ink)
                fun recover(c: Float, bg: Float) = (bg + (c - bg) / opacity).coerceIn(0f, 1f)
                ink.color = Color(recover(pixel.red, air.red), recover(pixel.green, air.green),
                    recover(pixel.blue, air.blue), opacity)
                rider.drawRect(left, upper, left + 1, upper + 1, ink)
            }
        }
        extract(leader, 40..140, 181..256) { x, y ->
            (x <= 87 && y > .55f * x + 151) ||
                (x in 88..117 && y >= 209) || y >= 227 || (x >= 79 && y >= 200 && x <= 94)
        }
        extract(follower, 135..199, 260..303) { x, y ->
            x < 167 || y >= 273
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = phase % 1f
        val a = t * tau
        drawImage(sky, srcSize = printSize, dstSize = printSize)

        fun cascade(x: Float, y: Float, bend: Float, length: Float, width: Float, count: Int) {
            repeat(count) { i ->
                val f = (t * (9 + i % 4) + i * .618f) % 1f
                val lane = x + width * ((i * .371f) % 1f)
                fun point(p: Float) = Offset(lane - bend * sqrt(p), y + length * p)
                drawLine(Color.White, point(f), point(min(1f, f + .105f)), 1.45f,
                    cap = StrokeCap.Round, alpha = .54f * sin(PI.toFloat() * f).coerceAtLeast(0f))
            }
        }
        cascade(340f, 242f, 14f, 99f, 19f, 31)
        cascade(251f, 259f, 8f, 53f, 10f, 12)
        cascade(258f, 334f, 8f, 45f, 8f, 9)
        repeat(12) { i ->
            val f = (t * 3 + i * .381f) % 1f
            translate(325f + i * 5 - 30f * f, 354f + 6f * sin(i.toFloat()) - 24f * f) {
                drawCircle(spray, 26f, Offset.Zero, alpha = .26f * sin(PI.toFloat() * f))
            }
        }

        fun glide(layer: ImageBitmap, pivot: Offset, angle: Float, reach: Float) {
            // Wrap outside the rim so neither silhouette flies backwards.
            val progress = (angle/tau + .31f) % 1f
            val depth = ramp(progress)
            val scale = 1.39f - .62f * depth
            withTransform({
                translate(540f * progress - 70f - pivot.x, -reach * .57f * depth - 10f * sin(3f * angle))
                rotate(10f * sin(2f * angle), pivot)
                scale(scale, scale * (1f + .095f * sin(7f * angle)), pivot)
            }) {
                drawImage(layer, srcSize = printSize, dstSize = printSize, alpha = 1f - .23f * depth)
            }
        }
        glide(follower, Offset(165f, 285f), a - .32f, 121f)
        glide(leader, Offset(94f, 229f), a, 158f)
    }
}
