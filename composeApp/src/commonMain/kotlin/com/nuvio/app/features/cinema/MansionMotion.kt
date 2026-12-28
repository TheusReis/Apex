package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class MansionMotion(private val source: ImageBitmap) : LivingScene {
    private val grain = printGrain()
    private val ink = Color(0xff193445)
    private val beam = Color(0xffffdf78)
    private val van = Path().apply {
        moveTo(19f,266f)
        quadraticTo(39f,200f,54f,195f)
        cubicTo(88f,179f,259f,173f,294f,200f)
        lineTo(314f,241f)
        quadraticTo(327f,237f,325f,255f)
        lineTo(330f,267f)
        lineTo(326f,325f)
        quadraticTo(334f,325f,328f,341f)
        lineTo(199f,346f)
        cubicTo(186f,298f,152f,294f,150f,343f)
        lineTo(84f,339f)
        cubicTo(69f,292f,42f,291f,40f,335f)
        lineTo(19f,332f)
        close()
    }
    private val bat = polygon(-23,-5,-15,-9,-4,-4,-3,-7,0,-5,3,-7,4,-4,15,-9,23,-5,
        16,-4,14,0,9,-1,7,3,4,2,0,8,-4,2,-7,3,-9,-1,-14,0,-16,-4)
    private val road = Brush.verticalGradient(listOf(Color(0xff87b2af),Color(0xffe2d8b9)),302f,400f)
    private val glow = Brush.radialGradient(listOf(beam.copy(.52f),beam.copy(0f)),Offset.Zero,23f)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = tau * phase
        drawRect(ink,size=Size(400f,400f))
        clipRect(right=400f,bottom=179f) { drawImage(source) }
        repeat(39) { i ->
            val x = i*9f
            val y = 186f+12*sin(i*1.76f)+7*sin(i*3.4f)
            drawCircle(ink,18f,Offset(x,y))
        }
        repeat(24) { i ->
            val x = i*14f
            val y = 241f+11*sin(i*6.8f)
            drawLine(Color(0xff375966),Offset(x,y),Offset(x,301f),4f)
            drawCircle(Color(0xff375966),3f,Offset(x,y))
        }
        drawLine(Color(0xff375966),Offset(0f,253f),Offset(334f,258f),3f)
        clipRect(left=331f,top=178f,right=400f,bottom=311f) { drawImage(source) }
        for ((i,p) in listOf(Offset(311f,143f),Offset(271f,114f),Offset(305f,56f),Offset(358f,116f)).withIndex()) {
            translate(p.x,p.y) { drawCircle(glow,23f,Offset.Zero,alpha=wave(a*(3+i)+i)) }
        }
        repeat(4) { i ->
            translate(450f-500f*((phase+i*.23f)%1f),38f+i*22+13*sin(a*3+i)) {
                scale(.68f,.55f+.42f*sin(a*21+i),Offset.Zero) { drawPath(bat,ink) }
            }
        }
        drawPath(polygon(0,294,400,311,400,400,0,400),road)
        repeat(67) { i ->
            val x = ((i*127f+420f-phase*1260f+1260f)%420f)-10f
            drawOval(ink.copy(.38f),Offset(x,316f+i*37%84),Size(4f+i%10,2f))
        }
        translate(20f*sin(a)-8*cos(2*a)+19,-17f) {
            scale(.87f,.87f,Offset(166f,265f)) {
            drawOval(ink.copy(.78f),Offset(27f,350f),Size(308f,19f))
            fun wheel(x:Float,y:Float,r:Float) {
                translate(x,y) {
                    scale(.68f,1f,Offset.Zero) {
                        drawCircle(ink,r,Offset(13f,0f))
                        drawCircle(Color(0xff39383a),r,Offset.Zero)
                        drawCircle(Color(0xffede0b9),r*.62f,Offset.Zero)
                        drawCircle(ink,r*.43f,Offset.Zero)
                        rotate(phase*2520f,Offset.Zero) {
                            repeat(5) { j ->
                                val b = tau*j/5
                                drawCircle(ink,1.5f,Offset(cos(b),sin(b))*r*.52f)
                            }
                            drawCircle(beam,r*.29f,Offset.Zero)
                        }
                    }
                }
            }
            wheel(273f,339f,26f)
            wheel(61f,333f,25f)
            wheel(175f,343f,28f)
            translate(0f,2*sin(13*a)+sin(21*a)) {
                rotate(.72f*sin(9*a),Offset(166f,301f)) {
                    clipPath(van) { drawImage(source) }
                    for (x in listOf(244f,315f)) {
                        translate(x,300f) {
                            drawPath(polygon(0,-9,204,-34,204,50,0,9),beam.copy(.13f))
                            drawCircle(glow,23f,Offset.Zero,alpha=.7f+.3f*sin(a*6))
                        }
                    }
                }
            }
        }
        }
        scale(2f/3,2f/3,Offset.Zero) { drawImage(grain) }
    }
}
