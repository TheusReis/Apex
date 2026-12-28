package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class ElementsMotion(private val source: ImageBitmap) : LivingScene {
    private val air = polygon(3,78, 48,76, 51,39, 114,38, 119,74, 156,74,
        156,137, 118,137, 118,173, 47,173, 47,141, 3,141)
    private val fire = polygon(254,90, 307,33, 331,33, 383,91, 385,178, 254,178)
    private val sea = polygon(15,218, 134,218, 188,285, 188,361, 54,361, 15,314)
    private val mountain = polygon(233,318, 277,214, 343,214, 384,317, 384,340, 233,340)
    private val wind = source.pigment(-3f,0f,3f,99f)
    private val flame = source.pigment(3f,-3f,0f,-148f)
    private val water = source.pigment(-2f,0f,2f,58f)
    private val stone = source.pigment(-3f,0f,0f,675f)
    private val heat = ColorFilter.tint(Color(0xFFFFA32B))

    // Sample blank paper from the same side of the print to retain its warm gradient.
    private val paper = ImageBitmap(400,400).also { bitmap ->
        val canvas = Canvas(bitmap)
        val paint = Paint()
        val tile = IntSize(28,28)
        canvas.drawImage(source,Offset.Zero,paint)
        fun patch(path: Path, x: Int, y: Int, sampleX: Int, sampleY: Int) {
            canvas.save()
            canvas.clipPath(path)
            for (i in 0..6) for (j in 0..5) {
                val sample = IntOffset(sampleX + (i*13+j*7)%22, sampleY + (i*3+j*5)%9)
                canvas.drawImageRect(source,sample,tile,IntOffset(x+i*28,y+j*28),tile,paint)
            }
            canvas.restore()
        }
        patch(air,0,32,26,174)
        patch(fire,250,30,307,179)
        patch(sea,12,216,26,174)
        patch(mountain,230,210,307,179)
    }

    private val surface = PrintSurface()
    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val t = phase % 1f
        val a = tau*t
        drawImage(paper)
        // A wave of light follows the four disciplines and gathers in the arrow.
        val centers = listOf(Offset(80f,106f),Offset(313f,106f),Offset(304f,281f),Offset(99f,286f))
        val colors = listOf(Color(0xffdddfff),Color(0xffff963d),Color(0xff93b541),Color(0xff56bfeb))
        centers.forEachIndexed { index, pos ->
            val progress = (t+1f-.25f*index)%1f
            if (progress < .25f) {
                val f = progress*4f
                val intensity = sin(PI.toFloat()*f)
                glow(pos.x,pos.y,140f,colors[index],intensity*.72f)
                val point = pos + (Offset(200f,198f) - pos)*ramp(f)
                glow(point.x,point.y,46f,Color.White,intensity)
            }
        }
        rotate(360f*t + 12f*sin(4*a),Offset(80f,106f)) {
            clipPath(air) { drawImage(wind) }
        }

        val flicker = .06f*sin(11*a) + .035f*sin(19*a)
        run {
            clipRect(250f,30f,388f,180f) {
                // The base stays anchored while the tips bend in the updraft.
                for (y in 30 until 180 step 3) {
                    val h = (175-y)/145f
                    val drift = h*(flicker*20f+6f*sin(8*a+y*.045f)+3f*sin(13*a+y*.09f))
                    clipRect(250f,y.toFloat(),388f,y+3f) {
                        translate(left=drift) { clipPath(fire) {
                            drawImage(flame)
                            drawImage(flame,alpha=.32f*wave(9*a+y*.06f),colorFilter=heat) }
                        }
                    }
                }
            }
        }
        for (i in 0..10) {
            val u = (t*5+i*.618f)%1f
            val p = Offset(319f+37f*sin(i*12.4f)+5f*sin(a*6+i),121f-96f*u)
            drawCircle(Color(0xFFF78723),1.6f*wave(tau*u),p)
        }

        // Carry a crest through the printed curls without touching the central arrow.
        clipRect(12f,208f,190f,371f) {
            for (x in 14 until 188 step 2) {
                val lift = 10f*sin(4*a-x*.041f)+1.4f*sin(8*a-x*.073f)
                clipRect(x.toFloat(),209f,x+2f,370f) {
                    translate(top=lift) {
                        clipPath(sea) { drawImage(water) }
                    }
                }
            }
        }

        val beat = (4*t)%1f
        val rise = ramp(beat*6f)*(1f-ramp((beat-.42f)*3f))
        val impact = ramp((beat-.7f)*22f)*(1f-ramp((beat-.74f)*5f))
        translate(1.6f*impact*sin(48*a),-22f*rise) {
            clipPath(mountain) { drawImage(stone) }
        }
        for (i in 0..17) {
            val u = ((beat-.72f)*3.8f).coerceIn(0f,1f)
            val x = 241f+i*8f+(i-8)*u*1.4f
            val y = 335f-(34f+20f*sin(i*7f))*u*(1-u)
            drawCircle(Color(0xFF776534),1.8f*wave(tau*u),Offset(x,y))
        }
    }
}

