package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*
import kotlin.random.Random

internal class ReactorSkyMotion : LivingScene {
    private val surface = PrintSurface()
    private val ink = Color(0xFF061528)
    private val steel = Color(0xFF21445C)
    private val frost = Color(0xFFB4EBEF)
    private val yellow = Color(0xFFFFCD43)
    private val rust = Color(0xFFAA501D)
    private val sky = Brush.verticalGradient(
        listOf(Color(0xFF061634), Color(0xFF155889), Color(0xFF8FD4D4)), endY = 277f
    )
    private val grain = ImageBitmap(400,400).also {
        val canvas = Canvas(it)
        val random = Random(86)
        for (color in listOf(Color(0x29FFFFFF), Color(0x40021022))) {
            val paint = Paint().apply { this.color = color }
            repeat(13500) {
                val x = random.nextInt(400).toFloat()
                val y = random.nextInt(400).toFloat()
                canvas.drawRect(x,y,x+1f,y+1f,paint)
            }
        }
    }
    private val bucket = polygon(-11,6, 11,6, 9,16, 5,19, -6,19, -10,15)
    private val roof = polygon(-13,-5, -9,-9, 8,-9, 13,-5)
    private val plant = polygon(195,288, 195,240, 228,240, 228,223, 254,223,
        254,195, 269,195, 269,187, 318,187, 348,214, 348,229, 400,229, 400,295)
    private val hub = Offset(146f,193f)

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val u = phase % 1f
        val t = tau*u
        drawRect(sky)
        val random = Random(1986)
        repeat(130) {
            drawCircle(frost.copy(alpha = random.nextFloat()*.65f), .4f+random.nextFloat(),
                Offset(random.nextFloat()*400f, random.nextFloat()*176f))
        }
        glow(218f,65f,84f,frost,.38f)
        drawCircle(Color(0xFFD2F5E9),24f,Offset(218f,65f))
        // Overlapping puffs widen and drift downwind as they rise.
        repeat(36) { i ->
            val age = (i+u)/36f
            val x = 298f-137f*age*age+5f*sin(age*19f+t)
            val y = 121f-149f*age
            val r = 6f+36f*age
            val opacity = (1f-age)*min(1f,age*20f)
            drawCircle(frost.copy(alpha=.31f*opacity),r,Offset(x-3f,y))
            drawCircle(steel.copy(alpha=.55f*opacity),r,Offset(x+2f,y+2f))
        }
        drawPath(plant,steel)
        drawPath(polygon(269,187,318,187,348,214,348,280,318,280,318,195,269,195),ink)
        drawRect(ink,Offset(290f,116f),Size(16f,80f))
        repeat(5) { i ->
            val y = 118f+i*15f
            drawRect(Color(0xFFB96046),Offset(291f,y),Size(12f,7f))
            drawRect(ink,Offset(285f,y+7f),Size(26f,2f))
            drawLine(steel,Offset(286f,y),Offset(286f,y+15f),1.5f)
            drawLine(steel,Offset(310f,y),Offset(310f,y+15f),1.5f)
        }
        repeat(10) {
            val x = 256f+it*6f
            drawLine(ink,Offset(x,198f),Offset(x,253f),2f)
        }
        drawRect(ink,Offset(222f,233f),Size(178f,39f))
        repeat(27) {
            drawRect(if(it%7==0) yellow else steel,Offset(227f+it*6f,238f),Size(4f,6f))
        }
        val beacon = Color(0xFFFF563E)
        glow(298f,114f,18f,beacon,wave(4f*t))
        drawCircle(beacon,2.3f,Offset(298f,114f))
        drawRect(ink,Offset(0f,290f),Size(400f,110f))
        repeat(170) {
            val x = random.nextFloat()*400f
            val y = 283f-random.nextFloat()*25f-abs(x-200f)*.19f
            drawLine(ink,Offset(x,300f),Offset(x,y),2f)
            repeat(6) { j ->
                drawCircle(ink,3f+j,Offset(x+random.nextFloat()*9f-4f,y+j*6f))
            }
        }

        // One cabin pitch per cycle. Each suspended basket stays upright.
        fun rim(i: Float, radius: Float): Offset {
            val a = (i+u)*tau/16f
            return hub + Offset(cos(a),sin(a))*radius
        }
        for (radius in listOf(45f,94f,108f)) {
            drawCircle(ink,radius,hub,style=Stroke(if(radius==108f) 5f else 2.5f))
        }
        repeat(16) { i ->
            val n = i.toFloat()
            val joint = rim(n+.5f,94f)
            drawLine(ink,hub,rim(n,108f),2.6f)
            drawLine(steel,hub,joint,1.2f)
            drawLine(ink,rim(n,108f),joint,2f)
            drawLine(ink,rim(n+1f,108f),joint,2f)
            drawLine(ink,rim(n,45f),rim(n+1,94f),1.3f)
        }
        for (x in listOf(81f,211f)) {
            drawLine(ink,hub,Offset(x,347f),13f)
            drawLine(steel,hub,Offset(x-3f,347f),3f)
        }
        drawCircle(ink,17f,hub)
        drawCircle(rust,12f,hub)
        drawCircle(yellow,9f,hub)
        drawCircle(ink,4f,hub)
        repeat(16) {
            val p = rim(it.toFloat(),108f)
            translate(p.x,p.y) {
                drawRect(ink,Offset(-10f,-6f),Size(20f,15f))
                drawRect(steel,Offset(-8f,-4f),Size(16f,10f))
                drawLine(ink,Offset(2f,-5f),Offset(2f,6f),2f)
                drawPath(roof,yellow)
                drawPath(bucket,ink,style=Stroke(3f))
                drawPath(bucket,yellow)
                drawLine(rust,Offset(8f,8f),Offset(6f,16f),4f)
                drawLine(Color(0xFFFFF2AB),Offset(-9f,7f),Offset(8f,7f),2f)
            }
        }
        repeat(90) {
            val x = random.nextFloat()*400f
            val y = 335f+random.nextFloat()*64f
            drawLine(steel.copy(alpha=.46f),Offset(x,y),Offset(x+random.nextFloat()*34f,y),1.4f)
        }
        drawImage(grain)
    }
}
