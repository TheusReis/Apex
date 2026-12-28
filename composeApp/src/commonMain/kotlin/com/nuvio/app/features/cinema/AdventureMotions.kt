package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

private val candle = Color(0xFFFFBE52)
private val nightInk = Color(0xFF10121B)

private fun Float.cue(start: Float, span: Float) = ramp((this-start)/span)

internal class FedoraMotion(private val source: ImageBitmap) : LivingScene {
    private val hat = polygon(23,211,31,191,48,178,80,165,109,161,116,133,143,75,154,56,
        179,49,226,57,257,54,279,61,296,76,309,148,352,153,371,162,382,186,378,197,
        354,208,300,213,214,217,161,233,112,251,67,252,34,239)
    private val route = PathMeasure().apply {
        setPath(Path().apply { moveTo(85f,182f); lineTo(128f,157f); lineTo(156f,166f); lineTo(188f,145f); lineTo(203f,120f); lineTo(237f,137f); lineTo(263f,119f) },false)
    }
    private val trail = Path()
    private val paper = ImageBitmap(400,400).also {
        val canvas = Canvas(it)
        val paint = Paint()
        canvas.drawImage(source,Offset.Zero,paint)
        canvas.clipPath(hat)
        for (y in 40..250 step 31) for (x in 20..380 step 41)
            canvas.drawImageRect(source,IntOffset(187+x%23,263),IntSize(41,31),IntOffset(x,y),IntSize(41,31),paint)
    }
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase%1f
        val lift = t.cue(.04f,.27f)*(1-t.cue(.73f,.25f))
        drawImage(paper)
        trail.reset()
        route.getSegment(0f,route.length*t.cue(.23f,.36f),trail,true)
        val ink = Color(0xFF963B1D)
        drawPath(trail,ink,alpha=lift,style=Stroke(3f,pathEffect=PathEffect.dashPathEffect(floatArrayOf(7f,4f))))
        for (s in listOf(-1,1)) drawLine(ink,Offset(252f,119f-11*s),Offset(274f,119f+11*s),4f,alpha=t.cue(.59f,.05f)*lift)
        translate(-34f*lift,-122f*lift) {
            rotate(-9f*lift,Offset(180f,179f)) {
                translate(3f,6f+lift*8) { drawPath(hat,nightInk,alpha=.24f) }
                clipPath(hat) { drawImage(source) }
            }
        }
    }
}

internal class MaskMotion(private val source: ImageBitmap) : LivingScene {
    private val mask = polygon(60,311,60,272,68,231,87,195,118,169,161,152,195,149,185,179,
        201,164,222,176,243,204,251,237,246,282,220,340,211,314,201,322,177,311,143,322,
        137,343,120,353,113,383,90,373,73,355)
    private val left = Path.combine(PathOperation.Intersect,mask,polygon(0,100,197,100,185,183,
        184,197,176,204,177,218,166,224,148,240,134,264,121,274,110,297,91,313,78,335,71,365,0,400))
    private val right = Path.combine(PathOperation.Difference,mask,left)
    private val petal = polygon(339,272,349,261,365,252,378,251,370,265,356,275)
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase%1f
        val split = t.cue(.22f,.078f)*(1-t.cue(.68f,.27f))
        drawImage(source)
        drawPath(mask,nightInk)
        clipPath(mask) { glow(150f,243f,115f,Color(0xFFFF502A),split) }
        for (s in listOf(-1,1)) translate(s*split*3f,0f) {
            rotate(s*split*2.5f,Offset(76f,345f)) {
                clipPath(if(s<0) left else right) { drawImage(source) }
            }
        }
        for(i in 0..7) {
            val u = (t*2+i*.127f)%1f
            val p = Offset(357f,263f)
            translate(-335f+u*410f+18*sin(u*12+i),-250f+u*400f) {
                rotate(400*u+i*42,p) {
                    scale(.46f,.16f+.32f*wave(u*23+i),p) {
                        clipPath(petal) { drawImage(source) }
                    }
                }
            }
        }
    }
}

internal class BladesMotion(private val source: ImageBitmap) : LivingScene {
    private val hub = Offset(196f,174f)
    private val disc = Path().apply { addOval(Rect(hub,125f)) }
    private val steel = ImageBitmap(400,400).also {
        val c = Canvas(it)
        val paint = Paint()
        c.drawImage(source,Offset.Zero,paint)
        val pixels = IntArray(160000)
        source.readPixels(pixels)
        paint.blendMode = BlendMode.Clear
        for (y in 49..299) for (x in 71..321) {
            val d = hypot(x-196f,y-174f)
            if (d < 100f || d > 126f) continue
            val rgb = pixels[y*400+x]
            val green = (rgb shr 8) and 255
            val red = (rgb shr 16) and 255
            if (green > red+3 || green > 154 || (x<100 && y>244))
                c.drawRect(x.toFloat(),y.toFloat(),x+1f,y+1f,paint)
        }
    }
    private val wall = ImageBitmap(400,400).also {
        val paint = Paint()
        val canvas = Canvas(it)
        canvas.drawImage(source,Offset.Zero,paint)
        canvas.clipPath(disc)
        for (y in 40..295 step 67) for (x in 21..311 step 53)
            canvas.drawImageRect(source,IntOffset(22,40),IntSize(53,67),IntOffset(x,y),IntSize(53,67),paint)
    }
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase%1f
        drawImage(wall)
        val u = t.cue(.06f,.82f)
        val spin = u-sin(tau*u)/tau
        rotate(1080f*spin,hub) { clipPath(disc) { drawImage(steel) } }
        clipPath(Path().apply { addOval(Rect(hub,25f)) }) { drawImage(source) }
        val drop = (t*3f)%1f
        val blue = Color(0xFFBEDBE0)
        drawOval(blue,Offset(336f,285f+36*drop*drop), Size(4f,7f),alpha=.9f)
        drawOval(blue,Offset(338f-drop*18,322f-drop*3),Size(36*drop,6*drop),alpha=1-drop,style=Stroke(1f))
    }
}

internal class HourglassMotion(private val source: ImageBitmap) : LivingScene {
    private val glass = polygon(97,105,178,105,182,127,176,150,140,200,143,217,179,268,182,307,95,307,99,269,132,215,134,199,98,151,92,126)
    private val aircraft = ImageBitmap(400,400)
    private val sunset = ImageBitmap(400,400)
    init {
        val skyCanvas = Canvas(sunset)
        val jetCanvas = Canvas(aircraft)
        val paint = Paint()
        skyCanvas.drawImage(source, Offset.Zero, paint)
        val pixels = source.toPixelMap()
        for (x in 214..318) for (y in 142..186) {
            if (pixels[x,y].green < .69f) continue
            val unit = IntSize(1,1)
            skyCanvas.drawImageRect(source,IntOffset(x,114+(y*7+x)%7),unit,IntOffset(x,y),unit,paint)
        }
        // The sun is circular. Sample clean paper along its arc to preserve
        // the boundary between the yellow disc and the purple sky.
        for (y in 120..155) for (x in 279..380) {
            val color = pixels[x,y]
            if (color.red > .77f || color.green > .40f) continue
            val unit = IntSize(1,1)
            val pos = IntOffset(x,y)
            jetCanvas.drawImageRect(source,pos,unit,pos,unit,paint)
            val sy = 94 + (x*7+y*13)%21
            val r2 = (x-200)*(x-200)+(y-166)*(y-166)
            val sx = 200 + sqrt((r2-(sy-166)*(sy-166)).toFloat()).roundToInt()
            skyCanvas.drawImageRect(source, IntOffset(sx,sy),unit,pos,unit,paint)
        }
    }
    private val sand = Color(0xFFFFDB9B)
    private val sky = Brush.verticalGradient(listOf(Color(0xFFFEA141),Color(0xFFFE7841)),99f,198f)
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase%1f
        val u = t.cue(.04f,.72f)*(1-t.cue(.8f,.18f))
        drawImage(sunset)
        clipPath(glass) {
            drawRect(sky,Offset(82f,104f),Size(110f,99f))
            drawRect(Color(0xFF884761),Offset(82f,203f),Size(110f,108f))
            drawRect(sand,Offset(80f,129f+70*u),Size(120f,71f*(1-u)))
            val top = 301f-53*u
            drawPath(polygon(88,313,138,top.toInt(),189,313),sand)
            drawImage(source,alpha=.2f,blendMode=BlendMode.Multiply)
            if(t<.8f) for(i in 0..38) {
                val f = (t*11f+i/39f)%1f
                drawCircle(sand,1.2f,Offset(138f+sin(37f*i),201f+f*(top-201f)),alpha=sin(PI.toFloat()*u).coerceAtLeast(0f))
            }
        }
        val travel = (t + .65f) % 1f
        val dx = 390f*(travel-.65f)
        val dy = -dx*.29f
        val jet = Offset(322f+dx,138f+dy)
        clipRect(214f,0f,400f,400f) {
            for (k in 0..1) {
                val start = Offset(214f,165f+k*12f)
                if (jet.x > 244f) drawLine(sand,start,jet+Offset(-26f,4f+k*4f),1.8f)
            }
            translate(dx,dy) { drawImage(aircraft) }
        }
        val fracture = t.cue(.42f,.18f)*(1f-t.cue(.87f,.12f))
        clipPath(glass) {
            for (side in listOf(-1f,1f)) {
                var p = Offset(138f,205f)
                for (i in 0..7) {
                    val end = Offset(138f + side*(i*4f+sin(i*4f)*5f),205f-side*12f*(i+1))
                    drawLine(nightInk,p,end,2f,alpha=ramp(fracture*8-i))
                    p=end
                }
            }
        }
    }
}
internal class BalloonMotion(private val source: ImageBitmap) : LivingScene {
    private val balloon = Path().apply {
        moveTo(205f,153f)
        cubicTo(132f,120f,128f,10f,207f,11f)
        cubicTo(291f,12f,279f,127f,211f,154f)
        lineTo(214f,168f)
        lineTo(196f,168f)
        close()
    }
    private val string = Path()
    private val sky = ImageBitmap(400,400).also {
        val c=Canvas(it)
        val paint=Paint()
        c.drawImage(source,Offset.Zero,paint)
        c.clipPath(polygon(146,5,272,5,272,174,215,174,215,300,198,300,198,174,146,174))
        c.drawImage(source,Offset(-126f,0f),paint)
    }
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = tau*(phase%1f)
        val x = 29*sin(a*2)+8*sin(a*5)
        val y = 29*wave(a*3)+18*wave(a)
        drawImage(sky)
        string.reset()
        string.moveTo(207f,308f)
        string.cubicTo(205f,263f,199f+x*1.3f,228f,205f+x,164f+y)
        drawPath(string,Color(0xFFDFC9A7),style=Stroke(2.2f))
        translate(x,y) {
            rotate(x*.31f,Offset(205f,164f)) { clipPath(balloon) { drawImage(source) } }
        }
        for (i in 0..75) {
            val u=(phase*8+i*.618f)%1f
            val p=Offset((i*67%465)-73*u,420*u-12f)
            drawLine(Color.White,p,p+Offset(-5f,27f),.9f,alpha=.34f)
        }
        for (i in 0..6) {
            val u=(phase*4+i*.31f)%1f
            drawOval(Color.White,Offset(53f+i*49-24*u,377f-i%3*8-5*u),Size(48*u,10*u),alpha=.6f*(1-u),style=Stroke(1f))
        }
    }
}

internal class PumpkinMotion(private val source: ImageBitmap) : LivingScene {
    private val face = polygon(119,219,156,188,206,219,248,183,296,229,299,289,242,338,155,322,113,259)
    private val cut = source.pigment(0f,3.6f,0f,-455f)
    private val leaf = polygon(69,0,87,6,104,0,124,11,116,29,101,45,96,34,79,39,86,27,65,21,81,14)
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a=tau*(phase%1f)
        val power=(.67f+.18f*sin(13*a)+.1f*sin(23*a))*(1f-wave(2*a).pow(8))
        drawImage(source)
        clipPath(face) {
            drawImage(cut,alpha=1-power,colorFilter=ColorFilter.tint(Color(0xFF521C11)))
            glow(208f+18*sin(a*6),269f,92f,candle,power*.55f)
        }
        for (i in 0..8) {
            val t=(phase*2+i*.618034f)%1f
            val p=Offset(96f,20f)
            translate(i*41f-125f+45*sin(9*t+i),440*t-46f) {
                rotate(i*47+370*t,p) {
                    scale(.65f,.12f+.48f*wave(t*17+i),p) { clipPath(leaf) { drawImage(source) } }
                }
            }
        }
    }
}

internal class HauntingMotion(private val source: ImageBitmap) : LivingScene {
    private val lit = source.pigment(3f,0f,-3f,-12f)
    private val shutter = ColorFilter.tint(Color(0xFF354350))
    private val windows = listOf(Rect(129f,188f,143f,211f),Rect(158f,179f,171f,209f),
        Rect(221f,232f,234f,263f),Rect(246f,233f,259f,267f))
    private val mist = Brush.radialGradient(listOf(Color(0x88BED3DC),Color.Transparent),Offset.Zero,128f)
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t=phase%1f
        val a=tau*t
        drawImage(source)
        windows.forEachIndexed { i,r ->
            val age=(t+.11f*i)%1f
            val dark=age.cue(.32f,.015f)*(1-age.cue(.78f,.02f))
            clipRect(r.left,r.top,r.right,r.bottom) { drawImage(lit,alpha=dark,colorFilter=shutter) }
            glow(r.center.x,r.center.y,37f,candle,.35f*(1-dark))
        }
        for (i in 0..7) {
            val f=(t*(1+i%2)+i*.618f)%1f
            translate(f*700-150,295f+i*10+8*sin(a+i)) {
                scale(1.25f,.21f,Offset.Zero) { drawCircle(mist,128f,Offset.Zero) }
            }
        }
        val lightning=wave(2*a).pow(96)*(.5f+.45f*cos(37*a))
        drawRect(Color(0xFFE2F0FF),size=Size(400f,400f),alpha=.46f*lightning)
    }
}

internal class RedDoorMotion(private val source: ImageBitmap) : LivingScene {
    private val hinge = Offset(161f,220f)
    private val hingeClip = Rect(161f,144f,239f,295f)
    private val spill = polygon(160,297,241,297,314,400,102,400)
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t=phase%1f
        val open=t.cue(.21f,.4f)*(1-t.cue(.74f,.055f))
        drawImage(source)
        drawRect(nightInk,hingeClip.topLeft,hingeClip.size)
        glow(214f,276f,56f,Color.Red,.64f*open)
        scale(1f-.85f*open,1f,hinge) {
            clipRect(161f,144f,239f,295f) { drawImage(source) }
        }
        clipPath(spill) {
            drawRect(nightInk,Offset(100f,296f),Size(225f,104f),alpha=open*.66f)
            glow(211f,299f,90f,Color.Red,open*.7f)
        }
        for(i in 0..2) {
            val y=when(i){ 0 -> 16f; 1 -> 63f; else -> 97f }
            val u=(t+.04f*i)%1f
            val off=u.cue(.31f,.01f)*(1-u.cue(.83f,.01f))
            val width=70f-i*15f
            drawRect(nightInk,Offset(200f-width*.5f,y),Size(width,15f-i*3.5f),alpha=off*.91f)
        }
    }
}

internal class VialMotion(private val source: ImageBitmap) : LivingScene {
    private val hub = Offset(201f,170f)
    private val logo = polygon(152,53,201,61,251,53,279,95,316,123,305,170,316,218,277,247,250,289,200,280,152,289,124,248,86,217,95,171,86,124,127,93)
    private val flask = polygon(298,292,311,292,334,355,273,355)
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t=phase%1f
        val a=tau*t
        drawImage(source)
        drawPath(logo,Color(0xFF183851))
        drawPath(logo,Color(0xFF183851),style=Stroke(6f))
        rotate(360*t.cue(.16f,.69f),hub) { clipPath(logo) { drawImage(source) } }
        clipPath(flask) {
            drawRect(Color(0xFFBE3726),Offset(274f,329f-17*wave(a)),Size(60f,40f))
            for (i in 0..13) {
                val u=(t*4+i*.618f)%1f
                drawCircle(Color.White,1f+i%3,Offset(281f+i*3+2*sin(8*a+i),354-51*u),alpha=.57f*wave(tau*u))
            }
        }
        for(i in 0..3) glow(36f+20*i,315f,22f,Color.Red,.75f*wave(3*a-i).pow(3))
    }
}

internal class ScoutMotion(private val source: ImageBitmap) : LivingScene {
    private val crest = polygon(68,62,97,62,91,36,102,34,137,62,279,62,320,33,312,62,342,62,
        342,279,270,318,289,348,231,351,202,369,164,347,116,355,134,319,68,279)
    private val feather = Path().apply {
        moveTo(0f,0f)
        quadraticBezierTo(-10f,-25f,7f,-41f)
        quadraticBezierTo(17f,-11f,0f,0f)
    }
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t=phase%1f
        val a=tau*t
        drawImage(source)
        val quake=wave(a*2).pow(5)
        scale(1f+.084f*quake,1f+.084f*quake,Offset(200f,200f)) {
            clipPath(crest) { drawImage(source) }
        }
        for(i in 0..13) {
            val u=(t*2+i*.618f)%1f
            val drift=37*sin(u*8+i)
            translate(44f+i*24+drift,458*u-16f) {
                rotate(33*sin(u*12+i)+i*49,Offset.Zero) {
                    scale(.22f+.55f*wave(u*17+i),.8f,Offset.Zero) {
                        drawPath(feather,if(i%2==0) Color(0xFFFDEAD4) else Color(0xFF154063),alpha=wave(tau*u))
                        drawLine(Color(0xFF997F65),Offset(0f,5f),Offset(6f,-34f),1f,alpha=wave(tau*u))
                    }
                }
            }
        }
    }
}
