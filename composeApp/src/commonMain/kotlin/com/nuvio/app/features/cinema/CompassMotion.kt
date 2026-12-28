package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

internal class CompassMotion(private val source: ImageBitmap) : LivingScene {
    private val hub = Offset(200f, 200f)
    private val brass = Color(0xFFE9D6A5)
    private val sea = Color(0xFF09333D)
    private val paper = ImageBitmap(55, 55).let { tile ->
        val size = IntSize(55, 55)
        Canvas(tile).drawImageRect(source, IntOffset.Zero, size, IntOffset.Zero, size, Paint())
        ShaderBrush(ImageShader(tile, TileMode.Mirror, TileMode.Mirror))
    }
    private val vignette = Brush.radialGradient(listOf(Color(0xDD031925), Color.Transparent), hub, 226f)
    private val point = polygon(181, 115, 200, 1, 219, 115, 200, 161)
    private val facet = polygon(200, 1, 219, 115, 200, 161)
    private val inset = polygon(186, 114, 198, 38, 198, 129)
    private val grain = printGrain()

    // Follow the ink outlines, leaving the gaps between jaw, scarf and bones open.
    private val pirate = polygon(
        52,151, 54,137, 63,125, 75,119, 96,114, 114,101, 141,70, 155,58,
        170,51, 184,49, 194,54, 205,52, 219,53, 225,56, 232,49, 245,51,
        260,58, 276,73, 297,101, 312,113, 339,124, 347,134, 351,149,
        348,156, 320,175, 287,188, 299,201, 304,218, 302,245, 290,233,
        287,222, 290,249, 287,274, 288,313, 272,291, 259,263, 259,243,
        263,224, 253,234, 248,267, 229,286, 220,296, 201,301, 179,295,
        155,270, 150,238, 146,231, 132,228, 121,215, 118,201, 121,189,
        92,180, 67,165
    )
    private val bones = listOf(
        polygon(176,293, 169,299, 95,268, 77,273, 69,269, 65,260, 68,251,
            75,246, 74,237, 80,229, 91,226, 100,230, 110,246, 154,269),
        polygon(285,278, 289,251, 300,244, 306,232, 313,227, 324,227,
            332,233, 332,245, 339,254, 337,265, 329,272, 311,270),
        polygon(226,294, 247,271, 261,265, 268,284, 236,299),
        polygon(185,295, 199,303, 128,342, 120,359, 111,367, 99,366,
            92,358, 92,349, 82,343, 79,334, 84,324, 94,319, 111,320),
        polygon(203,303, 221,294, 292,320, 310,319, 319,325, 323,335,
            318,344, 311,349, 308,360, 300,367, 290,366, 282,360, 273,343)
    )

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = (phase % 1f) * 12f
        fun swing(at: Float, duration: Float) = ramp((t - at) / duration)
        val heading = -32f * swing(.3f, 1.4f) + 164f * swing(1.7f, 2.1f) -
            56f * swing(3.8f, 1.2f) + 14f * swing(5f, .8f) +
            294f * swing(6.5f, 3.2f) - 30f * swing(9.7f, 1f) + 6f * swing(10.7f, .8f)
        drawRect(paper, size = Size(400f, 400f))
        drawRect(vignette, size = Size(400f, 400f))
        drawCircle(brass, 174f, hub, style = Stroke(2f), alpha = .82f)
        drawCircle(brass, 171f, hub, style = Stroke(.8f))
        repeat(64) { i ->
            val length = if (i % 4 == 0) 15f else if (i % 2 == 0) 9f else 4f
            rotate(i * 5.625f, hub) {
                drawLine(brass, Offset(200f, 167f), Offset(200f, 167f - length), 1.65f, alpha = .83f)
            }
        }
        rotate(heading, hub) {
            repeat(8) { i ->
                rotate(i * 45f, hub) {
                    val width = if (i % 2 == 0) 1f else .32f
                    scale(width, 1f, hub) {
                        drawPath(point, sea, style = Stroke(6f))
                        drawPath(point, brass)
                        drawPath(facet, Color(0xFF7A907E))
                        drawPath(inset, sea)
                    }
                }
            }
            glow(200f, 21f, 19f, Color(0xFFFFBD55), .43f + .18f * sin(t * tau))
        }
        clipRect(0f, 0f, 400f, 400f) { drawImage(grain) }
        bones.forEach { bone -> clipPath(bone) { drawImage(source) } }
        clipPath(pirate) { drawImage(source) }
    }
}
