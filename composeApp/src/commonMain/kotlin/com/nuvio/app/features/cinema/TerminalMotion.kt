package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*
import kotlin.random.Random

internal class TerminalMotion : LivingScene {
    private val surface = PrintSurface()
    private val ink = Color(0xff041b24)
    private val mint = Color(0xffa9ffdf)
    private val ivory = Color(0xffeff3cf)
    private val sea = Color(0xff30766e)
    private val keys = listOf("75557","26227","71747","71717","55711","74717","74757","71122","75757","75717")
        .map { rows ->
            Path().apply {
                rows.forEachIndexed { y, row ->
                    for (x in 0..2) if ((row.digitToInt() and (4 shr x)) != 0)
                        addRect(Rect(x-1.5f,y-2.5f,x-.5f,y-1.5f))
                }
            }
        }
    private val grain = Random(812).let { r ->
        List(9000) { Offset(r.nextFloat()*400,r.nextFloat()*400) }
    }
    private val digits = Random(391).let { r -> IntArray(160) { r.nextInt(10) } }
    private val flecks = grain.take(2400)
    private val glass = Path().apply {
        moveTo(90f,94f)
        quadraticBezierTo(200f,86f,310f,94f)
        quadraticBezierTo(332f,95f,334f,117f)
        quadraticBezierTo(340f,186f,334f,254f)
        quadraticBezierTo(332f,276f,310f,277f)
        quadraticBezierTo(200f,285f,90f,277f)
        quadraticBezierTo(68f,276f,66f,254f)
        quadraticBezierTo(60f,186f,66f,117f)
        quadraticBezierTo(68f,95f,90f,94f)
        close()
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val time = (phase % 1f)*3
        val pass = time.toInt()
        val t = time-pass
        val angle = t*6.2831855f
        fun box(c: Color,x: Float,y: Float,w: Float,h: Float,r: Float = 0f) =
            drawRoundRect(c,Offset(x,y),Size(w,h),CornerRadius(r))
        fun line(c: Color,x: Float,y: Float,u: Float,v: Float,w: Float = 1f) =
            drawLine(c,Offset(x,y),Offset(u,v),w)
        fun number(n: Int,x: Float,y: Float,s: Float,c: Color) {
            translate(x,y) { scale(s,s,Offset.Zero) { drawPath(keys[n],c) } }
        }
        fun ease(a: Float,b: Float): Float {
            val u = ((t-a)/(b-a)).coerceIn(0f,1f)
            return u*u*(3-2*u)
        }

        drawRect(Brush.verticalGradient(listOf(Color(0xff95bba2),sea,ink)))
        for (i in -5..5) line(ink,200f+87*i,0f,200f,118f,2f)
        for (y in listOf(9f,42f,64f,79f)) line(ink,0f,y,400f,y,2f)
        for (i in -2..2) {
            val x = 200f+i*159
            val u = 200f+i*123
            val light = Path().apply {
                moveTo(x-36,12f); lineTo(x+36,12f)
                lineTo(u+28,38f); lineTo(u-28,38f); close()
            }
            drawPath(light,ivory)
            drawPath(light,ink,style=Stroke(2f))
            drawCircle(Brush.radialGradient(listOf(ivory.copy(.35f),Color.Transparent),Offset(x,24f),65f),65f,Offset(x,24f))
        }
        for (i in 0..10) {
            val x = i*40f
            box(ink,x,102f,39f,123f)
            for (j in 0..13) box(sea,x,105f+j*6,38f,3f)
        }
        box(ink,0f,220f,400f,85f)
        box(sea,0f,225f,400f,45f)
        box(Color(0xff92b49a),0f,294f,400f,106f)
        for (i in -6..6) line(sea,200f+75*i,400f,200f,159f)
        drawOval(ink,Offset(17f,309f),Size(366f,46f))
        box(ink,105f,301f,190f,44f,9f)
        box(sea,112f,322f,176f,14f,4f)

        // Injection moulded cabinet with a recessed, curved glass face.
        box(ink,32f,55f,336f,271f,38f)
        box(sea,37f,60f,326f,259f,32f)
        box(ivory,37f,59f,326f,250f,32f)
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xffc4dabc),Color(0xff729f8d)),70f,310f),
            Offset(40f,65f),Size(320f,246f),CornerRadius(30f))
        box(ivory,50f,76f,300f,218f,33f)
        box(sea,50f,73f,300f,218f,33f)
        box(ink,55f,76f,290f,211f,32f)
        for (i in 0..13) box(ink,82f+i*5,295f,2.5f,10f,1f)
        box(ink,285f,294f,32f,12f,4f)
        box(Color(0xffffb758),290f,298f,9f,4f,2f)
        drawCircle(ivory,4f,Offset(310f,300f))

        drawPath(glass,Brush.radialGradient(listOf(Color(0xff12606a),Color(0xff032137),ink),Offset(200f,186f),157f))
        clipPath(glass) {
            line(mint,74f,116f,326f,116f)
            line(mint,74f,233f,326f,233f)
            for (i in 0..8) box(mint,87f+i*7,104f,5f,6f)
            for (i in 0..5) number(digits[i],261f+9*i,107f,1.4f,mint)
            val bin = (pass*3+1)%5
            val target = 104f+48*bin
            val cx = 6+pass*4
            val cy = 3+pass%2
            val lift = ease(.04f,.29f)-ease(.56f,.79f)
            val fly = ease(.43f,.81f)
            val fade = 1-ease(.72f,.81f)+ease(.86f,.99f)
            for (i in digits.indices) {
                val col = i%20
                val row = i/20
                val dx = col-cx
                val dy = row-cy
                val selected = dx*dx+dy*dy <= 2
                val f = if (selected && t<.85f) fly else 0f
                val k = if (selected) lift else 0f
                val x = 86f+12*col+sin(angle+i)*.9f+dx*k*3
                val y = 126f+14*row+cos(angle+i)*1.1f+dy*k*3
                val s = 1.42f+.2f*sin(angle+2*i)+k*1.3f
                val base = .68f+.19f*cos(i+angle)
                val alpha = if (selected) (base+(1-base)*k)*fade else base
                number(digits[i],x+(target-x)*f,y+(250-y)*f-23*sin(f*PI.toFloat()),
                    s*(1-.55f*f),lerp(mint,ivory,k).copy(alpha))
            }
            val highlight = mint.copy(lift*.88f)
            val left = 86f+cx*12-24
            val top = 126f+cy*14-26
            drawRoundRect(highlight,Offset(left,top),Size(48f,52f),CornerRadius(5f),style=Stroke(1.5f))
            for (i in 0..4) {
                val x = 104f+i*48
                val pulse = if (i==bin) ease(.62f,.8f)-ease(.81f,.99f) else 0f
                box(mint.copy(.07f+pulse*.65f),x-20,239f,40f,19f)
                drawRect(mint,Offset(x-20,239f),Size(40f,19f),style=Stroke(1f))
                number(0,x-4,248f,1.6f,mint)
                number(i+1,x+4,248f,1.6f,mint)
                box(mint,x-20,262f,12f+(i*13)%24+pulse*5,3f)
            }
            for (y in 90..282 step 3) line(ink.copy(.26f),60f,y.toFloat(),340f,y.toFloat())
            box(mint.copy(.07f),60f,66f+t*232,280f,16f)
            drawOval(ivory.copy(.055f),Offset(44f,76f),Size(300f,64f))
        }
        // Foreshortened keyboard.
        for (j in 0..3) {
            val y = 347f+j*15
            val step = 17f+j
            box(ink,200-8*step,y-4,16*step,24f,5f)
            for (i in -7..7) {
                if (j==2 && abs(i)<3) continue
                val x = 200+i*step-step/2
                box(sea,x,y,step-2,13f,2f)
                box(ivory,x,y,step-2,9f,2f)
                line(ink,x+4,y+3,x+8,y+3)
            }
            if (j==2) box(ivory,154f,y,92f,10f,2f)
        }
        drawPoints(grain,PointMode.Points,ink.copy(.21f),1.1f)
        drawPoints(flecks,PointMode.Points,ivory.copy(.2f),.85f)
    }
}

