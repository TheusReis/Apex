package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class TimeCarMotion(private val source: ImageBitmap) : LivingScene {
    private val body = polygon(
        62,230, 65,227, 68,216, 73,210, 105,186, 117,181, 142,178,
        183,177, 246,180, 257,182, 308,214, 371,233, 376,236, 383,253,
        389,257, 387,272, 383,276, 371,280, 367,294, 362,295, 358,305,
        352,311, 321,311, 313,306, 308,296, 197,299, 184,298, 181,310,
        174,316, 146,317, 139,313, 133,301, 131,281, 104,275, 101,286,
        96,290, 78,290, 72,286, 68,275, 66,248, 63,243
    )
    private val doorPanel = polygon(92,231, 132,239, 120,249, 118,273, 94,266)
    private val window = polygon(94,227, 115,185, 135,182, 121,211, 117,231)
    private val near = polygon(
        147,179, 149,175, 161,173, 155,145, 135,133, 131,122, 108,125,
        74,129, 68,119, 58,120, 57,114, 88,99, 149,97, 151,85, 158,82,
        165,84, 171,102, 181,105, 199,136, 205,178
    )
    private val far = polygon(
        207,179, 204,158, 211,141, 242,124, 250,118, 267,113, 270,97,
        276,94, 283,97, 288,111, 300,109, 330,115, 343,126, 342,130,
        330,130, 324,139, 318,137, 278,144, 262,136, 245,144, 232,180
    )
    private val ice = Color(0xFF52CEFF)
    private val white = Color(0xFFFFF4D8)
    private val night = Color(0xFF101933)
    private val frame = Size(400f,400f)
    private val tracks = List(4) { i ->
        val y = 298f + 20f*i
        Path().apply {
            moveTo(200f + 25f*i, 176f + i*9f)
            cubicTo(24f-i*17f,187f, -83f-i*15f,231f, 173f,y)
            cubicTo(236f,y+16f, 352f-i*35f,y+39f, 490f-i*83f,436f)
        }
    }
    private val dust = Path().apply {
        val random = kotlin.random.Random(88)
        repeat(5600) {
            val x = random.nextFloat()*400f
            val y = 184f+random.nextFloat()*216f
            moveTo(x,y)
            lineTo(x+random.nextFloat()*2f,y+.45f)
        }
    }

    private fun DrawScope.backdrop() {
        // Mirror only the star field above the doors. Keep the moon in its original corner.
        clipRect(0f,0f,400f,80f) { drawImage(source,Offset.Zero) }
        for (row in 1..4) {
            val flip = row%2 == 1
            clipRect(0f,row*80f,400f,row*80f+80f) {
                translate(0f,if (flip) (row+1)*80f else row*80f) {
                    scale(1f,if (flip) -1f else 1f,Offset.Zero) {
                        clipRect(0f,0f,285f,80f) { drawImage(source,Offset.Zero) }
                        scale(-1f,1f,Offset(285f,0f)) {
                            clipRect(170f,0f,285f,80f) { drawImage(source,Offset.Zero) }
                        }
                    }
                }
            }
        }
        drawRect(Brush.verticalGradient(listOf(Color.Transparent,night.copy(alpha=.76f),
            Color(0xFF13192C).copy(alpha=.45f)),80f,400f),size=frame)
        tracks.forEachIndexed { i, curve ->
            fun trail(color: Color) = Brush.linearGradient(
                listOf(color, color.copy(alpha = 0f)), Offset(70f, 204f), Offset(113f + i*4f, 120f))
            drawPath(curve,trail(Color(0xFF008BD9)),alpha=.22f,style=Stroke(21f+i))
            drawPath(curve,trail(ice),alpha=.75f,style=Stroke(4f+i*1.8f))
            drawPath(curve,trail(white),alpha=.55f,style=Stroke(1f))
        }
        drawPath(dust,night,alpha=.54f,style=Stroke(1.2f))
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase%1f
        val launch = ((t-.27f)/.25f).coerceIn(0f,1f)
        val distance = launch*launch*launch
        val returning = t >= .62f
        val approach = if (returning) ramp((t-.62f)/.30f) else 1f
        val zoom = if (returning) .08f+.92f*approach else 1f+.32f*distance
        val x = if (returning) -124f*(1f-approach) else 160f*distance
        val y = if (returning) -83f*(1f-approach) else 48f*distance
        val doors = 1f-ramp((t-.09f)/.13f)+ramp((t-.91f)/.09f)
        val charge = ramp((t-.18f)/.29f)*(1f-ramp((t-.49f)/.10f))
        val flash = ramp((t-.464f)/.036f)*(1f-ramp((t-.50f)/.082f))
        backdrop()
        if (t < .52f || returning) {
            val visibility = if (returning) ramp(approach * 7f) else 1f - ramp((t - .474f)/.044f)
            drawContext.canvas.saveLayer(Rect(-200f,-200f,800f,800f), Paint().apply { alpha = visibility })
            translate(x,y) {
                scale(zoom,zoom,Offset(146f,317f)) {
                    scale(1f,.13f,Offset(211f,307f)) {
                        glow(211f,307f,185f,Color.Black,.98f)
                    }
                    if (doors > 0f) {
                        scale(.6f+.4f*doors,doors,Offset(215f,180f)) {
                            clipPath(far) { drawImage(source,Offset.Zero) }
                        }
                        scale(.6f+.4f*doors,doors,Offset(185f,180f)) {
                            clipPath(near) { drawImage(source,Offset.Zero) }
                        }
                    }
                    clipPath(body) {
                        drawImage(source,Offset.Zero)
                        // The cabin closes as the gullwing folds back down.
                        val closed = 1f-ramp(doors*3f)
                        if (closed > 0f) {
                            drawPath(doorPanel,white,alpha=.94f*closed)
                            drawPath(window,night,alpha=closed)
                            drawPath(window,white,alpha=.86f*closed,style=Stroke(1.4f))
                            drawLine(night,Offset(96f,238f),Offset(104f,240f),2f,alpha=closed)
                        }
                    }
                    for (lamp in 0..1) {
                        val p = Offset(220f+130f*lamp,248f-2f*lamp)
                        glow(p.x,p.y,48f,ice,.75f*charge)
                        scale(1f,.12f,p) { glow(p.x,p.y,74f,white,charge) }
                    }
                }
            }
            drawContext.canvas.restore()
        }
        if (charge > 0f) {
            for (i in 0..55) {
                val u = (t*6f+i*.618034f)%1f
                val wheel = if (i%2==0) 146f else 341f
                val start = Offset(146f+(wheel-146f)*zoom+x-310f*u,
                    314f+y-81f*u-30f*sin(u*PI.toFloat())*abs(sin(i*8f)))
                drawLine(if (i%3==0) white else ice,start,start+Offset(24f,6f),
                    1.6f,alpha=charge*(1f-u))
            }
            glow(298f,286f,215f,ice,charge*flash)
            glow(264f,266f,136f,white,flash)
            scale(1f,.15f,Offset(264f,266f)) { glow(264f,266f,228f,white,flash) }
        }
        if (t > .57f) glow(41f,228f,66f,ice,ramp((t-.57f)/.05f)*(1f-ramp((t-.62f)/.10f)))
    }
}

