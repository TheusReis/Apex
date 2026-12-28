package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

internal class NotebookMotion(private val source: ImageBitmap) : LivingScene {
    private val fruit = Path().apply {
        moveTo(196f,68f)
        cubicTo(138f,44f,84f,84f,94f,159f)
        cubicTo(99f,205f,128f,254f,164f,244f)
        cubicTo(182f,241f,190f,261f,222f,246f)
        cubicTo(263f,224f,296f,152f,279f,112f)
        cubicTo(269f,84f,243f,72f,215f,72f)
        lineTo(210f,78f)
        lineTo(216f,66f)
        cubicTo(280f,72f,291f,31f,311f,11f)
        cubicTo(268f,9f,230f,11f,216f,63f)
        lineTo(206f,76f)
        quadraticTo(207f,49f,196f,34f)
        quadraticTo(187f,34f,184f,43f)
        quadraticTo(194f,57f,196f,68f)
        close()
    }

    // Sample the unprinted margin and the leather beside the apple.
    private fun tile(x: Int, y: Int, size: Int): Brush {
        val patch = ImageBitmap(size,size)
        val extent = IntSize(size,size)
        Canvas(patch).drawImageRect(source, IntOffset(x,y), extent, IntOffset.Zero, extent, Paint())
        return ShaderBrush(ImageShader(patch, TileMode.Mirror, TileMode.Mirror))
    }
    private val paper = tile(5,45,76)
    private val leather = tile(288,174,45)
    // The two exposed shoulders of the book define the hidden back corner.
    private val cover = polygon(5,215,228,128,395,183,396,197,137,309,5,222)
    private val repair = polygon(77,178,77,43,159,15,221,0,329,0,326,49,
        296,74,303,182,277,244,204,272,131,266,75,221)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase * tau
        val lift = wave(2f*t)
        drawImage(source)
        clipPath(repair) {
            drawRect(paper,size=Size(400f,400f))
        }
        drawPath(cover, leather)
        drawPath(cover,Color(0xff201c20),style=Stroke(2f))

        val shadow = Offset(191f + 4f*lift,236f)
        scale(1f,.29f,shadow) {
            glow(shadow.x, shadow.y, 82f+12f*lift, Color.Black, .93f-.43f*lift)
        }
        // Keep the leaf inside the rim and the base on the cover at rest.
        translate(7f*sin(t)*lift, -21f*lift) {
            scale(.81f, .81f, Offset(189f,245f)) {
                rotate(lift*(-8f + 2f*sin(t)), Offset(189f,150f)) {
                    clipPath(fruit) { drawImage(source) }
                }
            }
        }
    }
}
