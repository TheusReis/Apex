package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

// The torn charm hangs from the ceiling. A door at the end of the hall opens,
// the draft catches the lighter paper first and the thread continues to swing.
internal class PaperScene(private val source: ImageBitmap) : LivingScene {
    private val grain = printGrain()
    private val night = Color(0xff0b1d34)
    private val moon = Color(0xff9fdfff)
    private val crease = Color(0xff816f68)
    private val thread = Color(0xffb42621)
    private val bounds = Size(400f,400f)
    private val fixtures = listOf(polygon(108,11,292,11,282,29,116,29), polygon(122,41,277,41,269,52,131,52))
    private val head = polygon(0,4,-14,-5,-34,-30,-41,-36,-32,-53,-27,-69,-9,-76,-4,-76,
        -1,-52,4,-77,22,-73,26,-62,31,-61,42,-46,35,-32,18,-14,9,-4)
    private val door = polygon(154,126,246,126,246,284,154,284)
    private val floor = polygon(110,283,280,283,400,400,0,400)
    private val wall = Brush.verticalGradient(listOf(Color(0xff192e47),night,Color(0xff08172b)),90f,284f)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = (phase%1f)*tau
        val open = wave(a).pow(5)
        val gust = wave(a-.25f).pow(4)
        val wind = .21f*sin(3*a)+gust*(.77f+.22f*sin(6*a))
        val outage = wave(2*a-.2f).pow(16)*(.55f+.45f*cos(29*a))
        val power = 1-outage

        // Retain the actual windows, broken panes and moon. Replace the occluded
        // central bay once with complete geometry, including the floor under the legs.
        drawImage(source,Offset.Zero)
        drawRect(Color(0xff162e49),Offset(195f,0f),Size(10f,100f))
        drawRect(wall,Offset(108f,90f),Size(175f,195f))
        for (x in listOf(103f,281f)) {
            drawRect(night,Offset(x,105f),Size(10f,178f))
            drawLine(Color(0xff335270),Offset(x+2,108f),Offset(x+2,280f),1.5f)
        }
        drawPath(door,Color(0xff071121))
        drawPath(door,Color(0xff263f58),style=Stroke(3f))
        val gap = 26*open
        drawRect(moon.copy(alpha=open*.8f),Offset(244-gap,129f),Size(gap,156f))
        run {
            val edge = 244-gap
            val panel = Path().apply {
                moveTo(157f,129f); lineTo(edge,129-7*open); lineTo(edge,284+7*open)
                lineTo(157f,284f); close()
            }
            drawPath(panel,Color(0xff112338))
            drawCircle(Color(0xff526379),2f,Offset(edge-8,219f))
        }
        clipPath(floor) {
            drawRect(Brush.verticalGradient(listOf(Color(0xff11253e),Color(0xff1b4165)),280f,400f),size=bounds)
            drawPath(polygon(218,283,244,283,368,400,236,400),moon.copy(alpha=.2f*open))
            repeat(7) { i ->
                drawLine(night,Offset(196f,207f),Offset(i*80f-44,400f),1.3f)
                val y = 283f+6*i+2.1f*i*i
                drawLine(night,Offset(0f,y),Offset(400f,y),1.2f)
            }
        }
        drawRect(Color(0xff00051b).copy(alpha=.42f*outage),size=bounds)
        fixtures.forEachIndexed { i,path ->
            drawPath(path,moon.copy(alpha=.69f*power))
            glow(200f,20f+i*26,79f,moon,.19f*power)
        }
        glow(251f,199f,74f,moon,.27f*open)
        val pivot = Offset(315f,164f)
        rotate(-28f,pivot) {
            scale(1f,.2f,pivot) { glow(315f,164f,182f,moon,.17f+.27f*outage) }
        }
        repeat(30) { i ->
            val k = (phase%1f+i*.618034f)%1
            val pos = Offset(328-k*220+7*sin(a*3+i),143+104*k+sin(i*37f)*31+6*cos(a*2+i))
            drawCircle(moon.copy(alpha=sin(PI.toFloat()*k)*(.22f+.44f*gust)),.45f+wave(i*2f)*.62f,pos)
        }

        val swing = 2.3f*sin(3*a-.4f)+gust*(6+2*sin(5*a))
        fun hang(shadow: Boolean) {
            val dx = if (shadow) -11f-14*outage else 0f
            translate(200+dx,if (shadow) 6f else 0f) {
                rotate(swing,Offset.Zero) {
                    drawLine(if (shadow) night else thread,Offset(0f,-12f),Offset(0f,132f),3.5f)
                    translate(0f,176f) { charm(a,wind,power,shadow) }
                }
            }
        }
        hang(true)
        hang(false)
        scale(2f/3,2f/3,Offset.Zero) { drawImage(grain,Offset.Zero) }
    }

    private fun DrawScope.charm(a: Float,wind: Float,power: Float,shadow: Boolean) {
        val paper = if (shadow) Color(0xff081427) else lerp(Color(0xff92afc6),Color(0xffffeed7),power)
        val shade = if (shadow) paper else lerp(paper,crease,.36f)
        drawPath(head,paper)
        if (!shadow) {
            drawPath(polygon(-27,-65,-18,-28,-4,-3),shade)
            drawPath(polygon(31,-56,20,-23,5,-2),shade)
        }
        for (side in listOf(-1,1)) {
            // Each panel folds about the knot. Tip, torn edges and fold shading
            // share a local frame, so no gap can open at the attachment.
            scale(side.toFloat(),1f,Offset.Zero) {
                rotate(side*wind*7+3*sin(a*6+side),Offset.Zero) {
                    val lift = 10*wind*side+3*sin(a*9+side)
                    val arm = Path().apply {
                        moveTo(-4f,0f); lineTo(28f,5f); lineTo(87f,22+lift)
                        lineTo(78f,27+lift); lineTo(73f,34+lift); lineTo(69f,33+lift)
                        lineTo(70f,46+lift); lineTo(63f,49+lift); lineTo(61f,64+lift)
                        lineTo(22f,29f); lineTo(0f,8f); close()
                    }
                    drawPath(arm,paper)
                    clipPath(arm) { drawPath(polygon(2,4,74,30,26,19),shade) }
                    drawPath(polygon(3,7,24,27,47,44),shade)
                }
                rotate(side*wind*4+sin(a*4+side)*2,Offset.Zero) {
                    val tip = (side*wind*17+5*sin(a*7+side)).roundToInt()
                    val leg = if (side < 0) {
                        polygon(-9,1,10,0,42,79,88+tip,154,72+tip,145,68+tip,154,61+tip,153,
                            57+tip,162,47+tip,160,41+tip,175,30,130,32,123,19,111,11,82,-5,53)
                    } else {
                        polygon(-7,1,9,0,43,75,70+tip,163,58+tip,154,52+tip,158,42+tip,149,
                            34+tip,151,26+tip,139,15,160,11,157,-20+tip,201,-15,165,-20,152,-8,101,-12,69)
                    }
                    drawPath(leg,paper)
                    clipPath(leg) {
                        drawPath(polygon(11,19,46+tip,172,24+tip,134),shade)
                        drawPath(polygon(25,51,72+tip,149,42,94),shade)
                        drawPath(polygon(0,0,8,92,-3,49),shade)
                    }
                }
            }
        }
        if (shadow) return
        for (side in listOf(-1,1)) {
            val end = 17f*side-16*wind+4*sin(a*7+side)
            val bow = Path().apply {
                moveTo(0f,0f)
                cubicTo(32f*side,8f,22f*side,43f,0f,1f)
                cubicTo(12f*side,26f,13f*side-7*wind,41f,end,62+5*sin(a*6+side))
            }
            drawPath(bow,Color(0xff57242c),style=Stroke(5.5f))
            drawPath(bow,thread,style=Stroke(3.4f))
            drawPath(bow,Color(0xfffa754a),style=Stroke(.8f))
        }
        drawOval(thread,Offset(-6f,-4f),Size(12f,9f))
    }
}
