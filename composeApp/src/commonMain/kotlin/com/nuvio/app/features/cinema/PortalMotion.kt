package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class PortalMotion(private val source: ImageBitmap) : LivingScene {
    private val grain = printGrain()
    private val vortexCenter = Offset(258f, 186f)
    private val gun = Path().apply {
        moveTo(68f, 410f)
        fun lines(vararg xy: Int) {
            for (i in xy.indices step 2) lineTo(xy[i].toFloat(), xy[i+1].toFloat())
        }
        lines(85,338,58,352,26,354,7,341,0,321,3,290,21,250,54,214,89,190,122,177,147,177)
        quadraticTo(168f,152f,204f,161f)
        lines(211,159,214,149,221,147,224,136,221,128,226,119,237,116,279,92,286,86,294,88,320,116,320,124,314,123,289,104,243,130,236,140,232,152,236,160)
        cubicTo(282f,155f,293f,221f,259f,234f)
        lines(256,241,269,245,272,250,305,265,333,249,336,231,341,230,345,256,312,278,304,283,296,280,293,275,264,260,255,261,244,253,222,263,193,261,177,270,167,292,132,315,129,322,98,343,94,343,78,410)
        close()
        fillType = PathFillType.EvenOdd
        moveTo(160f,183f)
        quadraticTo(175f,166f,197f,171f)
        lines(166,186)
        close()
    }
    private val ribbons = List(4) { arm ->
        Path().apply {
            for (j in 0..240) {
                val u = min(j,240-j)/120f
                val angle = u*5f + arm*tau/4
                val r = 9 + 155*u + (if(j<120) 15 else -15)*sin(u*3.14159f) + 3*sin(32*u+arm)
                val x = r*cos(angle)
                val y = r*sin(angle)
                if(j==0) moveTo(x,y) else lineTo(x,y)
            }
            close()
        }
    }
    private val glow = Brush.radialGradient(
        listOf(Color(0xff617c14), Color(0xff8db91b), Color(0xff529629),
            Color(0xffcaf02e), Color(0x0061cc20)), Offset.Zero, 188f
    )

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase*tau
        val pulse = ((1-cos(3*t))*.5f)
        val kick = 10*pulse.pow(8)
        drawRect(Color(0xff242426),size=Size(400f,400f))
        translate(vortexCenter.x, vortexCenter.y) {
            rotate(17f, Offset.Zero) {
                scale(.74f*(1-.82f*pulse.pow(3)), 1-.82f*pulse.pow(3), Offset.Zero) {
                    drawCircle(glow,188f,Offset.Zero)
                    rotate(phase*1080, Offset.Zero) {
                        ribbons.forEach { drawPath(it, Color(0xffc9ec32)) }
                        repeat(24) {
                            rotate(it*15f, Offset.Zero) {
                                val radius = 159f + 19*sin(it*7f+t*6)
                                drawOval(if(it%3==0) Color(0xffffedbb) else Color(0xffdbf442),
                                    Offset(radius,-12f), Size(7f,15f+10*cos(it.toFloat())))
                            }
                        }
                    }
                }
            }
        }
        drawImage(grain)
        translate(-kick, kick*.36f) {
            clipPath(gun) { drawImage(source) }
        }
    }
}
