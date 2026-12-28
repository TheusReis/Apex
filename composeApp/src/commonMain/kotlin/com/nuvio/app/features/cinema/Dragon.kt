package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*
import kotlin.random.Random

// Matched to the red enamel and aged bronze of cinema_dragon. All masks are
// prepared once per inspection, including the bronze jaw on its own hinge.
internal class Dragon(source: ImageBitmap) : LivingScene {
    private val bounds = Rect(0f, 0f, 400f, 400f)
    private val layer = Paint()
    private val matte = Paint().apply { blendMode = BlendMode.DstIn }
    private val maps = IntSize(800, 800)
    private val output = IntSize(400, 400)
    private val fire = Color(0xFFFF650E)
    private val gold = Color(0xFFFFB54A)
    private val core = Color(0xFFFFE5AA)
    private val shadow = Color(0xFF29040A)

    // The original print has little green in its enamel. R-G separates that
    // field from the brown shadows and the near-neutral polished highlights.
    private fun mask(source: ImageBitmap, red: Float, green: Float, bias: Float): ImageBitmap {
        val pad = (source.width * .02f).toInt()
        val span = source.width - pad * 2
        val paint = Paint().apply {
            filterQuality = FilterQuality.Medium
            colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply {
                this[3,0] = red
                this[3,1] = green
                this[3,3] = 0f
                this[3,4] = bias
            })
        }
        return ImageBitmap(maps.width, maps.height).also {
            Canvas(it).drawImageRect(source, IntOffset(pad,pad), IntSize(span,span),
                IntOffset.Zero, maps, paint)
        }
    }

    // Stay below the fixed upper teeth. The left end of the cut is inside the
    // solid cheek, so the animated casting overlaps the stationary one.
    private val socket = polygon(218,131,235,129,254,126,277,126,298,140,304,151,
        327,155,399,156,399,218,333,215,294,193,260,198,243,164,218,152)
    private val hinge = Offset(218f,133f)
    private val jaw = ImageBitmap(800,800).also {
        val pad = (source.width * .02f).toInt()
        val span = source.width - pad*2
        val canvas = Canvas(it)
        canvas.save()
        canvas.scale(2f,2f)
        canvas.clipPath(polygon(190,127,206,113,221,111,235,118,234,129,259,128,
            271,145,273,149,275,153,277,157,279,161,283,166,289,170,
            303,168,298,191,260,199,241,163,189,150))
        canvas.drawImageRect(source,IntOffset(pad,pad),IntSize(span,span),
            IntOffset.Zero,output,Paint().apply { filterQuality = FilterQuality.Medium })
        canvas.restore()
        canvas.drawImage(mask(source,5f,-7f,-290f),Offset.Zero,Paint().apply {
            blendMode = BlendMode.DstOut
        })
    }
    // Use an unoccupied piece of the print above the horns as the substrate.
    private val substrate = ImageBitmap(800,800).also {
        val pad = (source.width * .02f).toInt()
        val unit = (source.width - pad*2)/400f
        val canvas = Canvas(it)
        canvas.scale(2f,2f)
        canvas.clipPath(socket)
        val paint = Paint().apply { filterQuality = FilterQuality.Medium }
        for (y in 125..218 step 54) for (x in 218..399 step 108) {
            canvas.drawImageRect(source,IntOffset(pad+(unit*282).toInt(),pad+(unit*5).toInt()),
                IntSize((unit*108).toInt(),(unit*54).toInt()),IntOffset(x,y),IntSize(108,54),paint)
        }
    }
    private val enamel = mask(source, 5f, -7f, -290f).also {
        Canvas(it).drawImage(substrate,Offset.Zero,Paint())
    }
    private val relief = mask(source, 0f, 2.3f, -56f).also {
        // Warm pixels in the paper grain must not catch specular light.
        Canvas(it).drawImage(enamel, Offset.Zero, Paint().apply { blendMode = BlendMode.DstOut })
    }
    private val rim = ImageBitmap(maps.width, maps.height).also {
        val canvas = Canvas(it)
        val paint = Paint()
        // Inward falloff, strongest on the underside facing the fire.
        for (i in 1..10) {
            paint.alpha = .26f / i
            canvas.drawImage(enamel, Offset(i * .55f, -i * 1.7f), paint)
            canvas.drawImage(enamel, Offset(-i * .65f, -i * 1.5f), paint)
        }
        canvas.drawImage(enamel, Offset.Zero, Paint().apply { blendMode = BlendMode.DstOut })
    }

    private inline fun DrawScope.masked(map: ImageBitmap, block: DrawScope.() -> Unit) {
        val canvas = drawContext.canvas
        canvas.saveLayer(bounds, layer)
        try {
            block()
            canvas.drawImageRect(map, IntOffset.Zero, maps, IntOffset.Zero, output, matte)
        } finally {
            canvas.restore()
        }
    }

    private data class Cinder(val origin: Float, val base: Float, val height: Float,
        val radius: Float, val turns: Int, val drift: Float, val seed: Float, val delay: Float)

    private val sparks = Random(931431).run {
        List(96) { i ->
            val x = when (i % 4) {
                0 -> 16 + nextFloat() * 95
                1 -> 118 + nextFloat() * 134
                else -> 275 + nextFloat() * 110
            }
            val size = nextFloat().pow(2)
            Cinder(x, 346 + nextFloat() * 80, 100 + nextFloat() * 294,
                .34f + size * 1.05f, nextInt(2, 6), nextFloat() * 73 - 44,
                nextFloat() * 6.28f, nextFloat())
        }
    }

    private fun DrawScope.bloom(p: Offset, radius: Float, color: Color, strength: Float) {
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = strength), Color.Transparent),
            p, radius), radius, p)
    }

    private fun DrawScope.cinders(t: Float, heat: Float) {
        for (s in sparks) {
            val u = (t * s.turns + s.delay) % 1f
            val flutter = s.seed + u * 12
            val x = s.origin + s.drift * u + sin(flutter) * (4 + 9*u) + 6*cos(2*flutter)
            val y = s.base - s.height * (1.28f*u - .28f*u*u)
            val tip = Offset(x,y)
            if ((tip - Offset(200f,200f)).getDistanceSquared() > 42025f) continue
            val energy = sin(PI.toFloat()*u).pow(.68f) * (.72f + .28f*sin(3*flutter)) * (.65f + .35f*heat)
            val width = s.radius * (.75f + .25f*cos(5*flutter))
            val tail = tip + Offset(-cos(flutter) * 2 + sin(2*flutter), 2 + s.turns * width)
            val hot = lerp(fire, core, (1-u) * .96f)
            if (s.radius > .68f) bloom(tip, 6 * width, fire, energy * .66f)
            drawLine(Brush.linearGradient(listOf(hot.copy(alpha = energy), fire.copy(alpha = 0f)),tip,tail),
                tip, tail, 1.7f * width, StrokeCap.Round)
            drawCircle(hot.copy(alpha = energy), width, tip)
        }
    }

    private val eye = Path().apply {
        moveTo(250f,84f)
        cubicTo(258f,84f,267f,91f,274f,98f)
        quadraticTo(254f,100f,250f,84f)
        close()
    }

    private fun DrawScope.fork(a: Float, jawAngle: Float, breath: Float) {
        val length = 1f - .74f*breath - .09f*wave(a*4)
        // Anchor inside the moving jaw so the root stays hidden throughout the cycle.
        val rad = jawAngle*tau/360f
        val start = hinge + Offset(49*cos(rad)-21*sin(rad),49*sin(rad)+21*cos(rad))
        val end = start + Offset(82*length,31*length + 7*sin(4*a))
        val fork = Path().apply {
            moveTo(start.x,start.y)
            cubicTo(start.x+42*length,start.y-9,end.x-29*length,end.y+6*sin(a*5),end.x,end.y)
        }
        val bronze = Color(0xff38251c)
        drawPath(fork,bronze,style=Stroke(8f))
        translate(0f,-3f) { drawPath(fork,gold.copy(alpha=.74f),style=Stroke(1.4f)) }
        for (side in listOf(-1f,1f)) {
            val dy = side*(12+6*sin(5*a))
            val tip = Path().apply {
                moveTo(end.x-3,end.y-4)
                quadraticTo(end.x+28*length,end.y-11+dy,end.x+37*length,end.y+dy+4)
                quadraticTo(end.x+28*length,end.y-5+dy,end.x-3,end.y+4)
                close()
            }
            drawPath(tip,bronze)
        }
    }

    private fun DrawScope.exhale(a: Float, breath: Float) {
        if (breath < .001f) return
        // Advect small hot filaments outward along the same accelerating stream.
        // Start beneath the bronze cheek. Keep the throat filled even as the
        // free jet contracts, so the jaw occludes its base throughout ignition.
        val root = Offset(211f,128f)
        val throat = Offset(246f,139f)
        fun stream(u: Float): Offset {
            val d = 164*u*breath
            return throat + Offset(d,d*(.13f+.25f*u)+u*(5*sin(16*u-a*17)+3*sin(34*u-a*31)))
        }
        bloom(throat,54f,gold,.84f*breath)
        repeat(14) { i ->
            val u = i/14f
            bloom(stream(u),19f+37*u,fire,breath*(.8f-.5f*u))
        }
        for (i in 0..41) {
            val k = ((a/tau)*(4+i%4)+i*.618034f)%1f
            val spread = sin(i*17f)
            val u = k*(1f-.19f*abs(spread))
            val pos = stream(u)+Offset(0f,spread*(4+u*37)*breath-k*k*14)
            val width = (2+6*wave(i*1.6f))*breath
            val energy = wave(k*tau)*breath
            bloom(pos,width*2.4f,gold,energy*.62f)
            drawLine(lerp(gold,core,1-k).copy(alpha=energy),pos,pos+Offset(4f,-k*5),width*.28f,StrokeCap.Round)
        }
        for (i in 0..13) {
            val f = i/14f
            val range = .98f-.53f*f+.05f*sin(a*24+i)
            val color = if (f<.5f) lerp(fire,gold,2*f) else lerp(gold,core,2*f-1)
            val plume = Path().apply {
                moveTo(root.x,root.y)
                for (side in listOf(-1,1)) for (j in 0..64) {
                    val u = if (side<0) j/64f else (64-j)/64f
                    val q = u*range
                    val p = stream(q)
                    val noise = sin(35*q-a*32+side*3.6f+i*.4f)+.52f*sin(59*q-a*52+i)
                    val blend = ramp(q*6)
                    val width = ((10-5*f)*(1-blend) +
                        (4+28*q)*(1-f*.86f)*blend*(1+.38f*noise))*breath*ramp((1-u)*3)
                    val edge = p.y+side*width
                    if (j==0 && side<0) {
                        cubicTo(222f,128f-width,232f,edge-2,p.x,edge)
                    } else {
                        lineTo(p.x,edge)
                    }
                    if (j==64 && side>0) {
                        cubicTo(232f,edge-2,222f,128f+width,root.x,root.y)
                    }
                }
                close()
            }
            drawPath(plume,Brush.linearGradient(0f to gold.copy(alpha=0f),
                .16f to core, .55f to color, 1f to color.copy(alpha=0f),
                start=root,end=stream(range)),alpha=.51f*breath)
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val a = phase * 2f * PI.toFloat()
        val heat = .49f + .27f*sin(2*a) + .14f*cos(5*a) + .06f*sin(13*a) + .04f*cos(23*a)
        val hearth = Offset(224 + 63*sin(a), 395 - 23*heat)
        val awake = ramp((phase-.11f)*6)*ramp((.92f-phase)*6)
        val open = ramp((phase-.24f)*6)*ramp((.8f-phase)*7)
        val jawAngle = 11f*open + 1.5f*sin(a*3)
        val breath = ramp((phase-.38f)*13)*ramp((.68f-phase)*13)
        drawImage(substrate,IntOffset.Zero,maps,IntOffset.Zero,output)
        masked(enamel) {
            drawRect(Brush.verticalGradient(listOf(shadow.copy(alpha = .52f), shadow.copy(alpha = .11f),
                shadow.copy(alpha = .48f)),0f,400f), size = bounds.size)
            bloom(hearth, 240f, fire, .32f + heat * .36f)
            bloom(Offset(364f,286f), 126f, gold, .08f + .32f*heat)
            bloom(Offset(68f,310f), 103f, fire, .45f - .24f*heat)
            cinders(phase,heat)
            if (breath < .99f) {
                drawContext.canvas.saveLayer(bounds,Paint().apply { alpha=1-breath })
                fork(a,jawAngle,breath)
                drawContext.canvas.restore()
            }
            exhale(a,breath)
        }
        masked(rim) {
            drawRect(fire, size = bounds.size, alpha = .45f + heat * .42f)
            bloom(hearth, 256f, gold, .82f)
            bloom(Offset(319f,203f), 124f, core, heat * .8f)
        }
        // A moving point source follows the curved neck, then travels along
        // the crown to the muzzle. Fade at both ends so the loop is seamless.
        val travel = (phase * 2) % 1f
        val path = listOf(Offset(195f,362f), Offset(279f,291f), Offset(204f,226f),
            Offset(92f,171f), Offset(113f,86f), Offset(201f,45f), Offset(308f,102f))
        val step = travel * path.lastIndex
        val i = step.toInt()
        val f = step - i
        val p = path[i] + (path[i+1] - path[i]) * f
        val strength = sin(PI.toFloat()*travel).pow(.6f)
        masked(relief) {
            bloom(p, 121f, gold, strength * .65f)
            bloom(p, 44f, core, strength * .88f)
            bloom(hearth, 192f, fire, .26f + .5f*heat)
        }
        rotate(jawAngle,hinge) {
            drawImage(jaw,IntOffset.Zero,maps,IntOffset.Zero,output)
            if (breath>0f) masked(jaw) { bloom(Offset(270f,136f),52f,gold,breath*.8f) }
        }
        bloom(Offset(261f,92f),24f,fire,.55f*awake)
        clipPath(eye) {
            drawPath(eye,gold.copy(alpha=awake))
            drawOval(shadow.copy(alpha=awake),Offset(259f,86f),Size(3f,13f))
        }
    }
}
