package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

internal class AssembleMotion(private val source: ImageBitmap) : LivingScene {
    private val hub = Offset(203f, 207f)
    private val frame = Size(400f, 400f)
    private val paper = ImageBitmap(80, 80).let { tile ->
        val size = IntSize(80, 80)
        Canvas(tile).drawImageRect(source, IntOffset.Zero, size, IntOffset.Zero, size, Paint())
        ShaderBrush(ImageShader(tile, TileMode.Mirror, TileMode.Mirror))
    }
    private val shade = Brush.linearGradient(
        listOf(Color.Transparent, Color(0x99200E30)), Offset.Zero, Offset(400f, 320f)
    )
    private val west = Path().apply {
        moveTo(214f, 48f)
        cubicTo(122f, 42f, 46f, 115f, 46f, 207f)
        cubicTo(46f, 243f, 58f, 275f, 79f, 301f)
        lineTo(92f, 274f)
        cubicTo(80f, 254f, 73f, 231f, 73f, 207f)
        cubicTo(73f, 135f, 129f, 78f, 199f, 75f)
        close()
    }
    private val east = Path().apply {
        moveTo(287f, 71f)
        cubicTo(332f, 99f, 361f, 148f, 361f, 206f)
        cubicTo(361f, 294f, 291f, 366f, 203f, 366f)
        cubicTo(175f, 366f, 149f, 358f, 126f, 344f)
        lineTo(139f, 319f)
        cubicTo(158f, 331f, 180f, 338f, 203f, 338f)
        cubicTo(276f, 338f, 334f, 279f, 334f, 206f)
        cubicTo(334f, 165f, 316f, 129f, 287f, 105f)
        close()
    }
    private val stem = polygon(50,370, 239,14, 282,14, 284,218, 239,179, 239,101, 104,370)
    private val foot = polygon(239,288, 285,247, 285,300, 239,300)
    private val arrow = polygon(184,210, 239,210, 239,189, 288,233, 239,277, 239,254, 162,254)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase * 12f
        fun ease(start: Float, duration: Float) = ramp((t - start) / duration)
        val locked = 1f - ease(.2f, .6f) + ease(8f, .6f)
        if (locked < 1f) {
            drawRect(paper, size = frame)
            drawRect(shade, size = frame)
            fun part(mask: Path, leave: Float, returnAt: Float, dx: Float, dy: Float, turn: Float) {
                val travel = ease(leave, 1.8f) - ease(returnAt, 2.2f)
                translate(dx * travel * .43f, dy * travel * .42f) {
                    val factor = 1f - .32f * travel
                    scale(factor, factor, hub) {
                        rotate(turn * travel, hub) {
                            clipPath(mask) { drawImage(source, Offset.Zero) }
                        }
                    }
                }
            }
            part(west, 1.5f, 3.5f, -87f, -45f, -57f)
            part(east, 1.4f, 3.8f, 80f, 51f, 49f)
            part(stem, 1.1f, 4.4f, -61f, -110f, -13f)
            part(foot, 1f, 5f, 29f, 88f, -11f)
            part(arrow, .8f, 5.8f, 179f, 0f, 0f)
        }
        if (locked > 0f) drawImage(source, Offset.Zero, alpha = locked)

        val sweep = ease(8.6f, 2.6f)
        if (sweep > 0f && sweep < 1f) {
            val x = -150f + 700f * sweep
            val light = Brush.linearGradient(
                listOf(Color.Transparent, Color(0x99FFF4CF), Color.Transparent),
                Offset(x - 45f, 185f), Offset(x + 45f, 215f)
            )
            fun shine(path: Path) = drawPath(path, light)
            shine(west)
            shine(east)
            shine(stem)
            shine(foot)
            shine(arrow)
        }
    }
}

