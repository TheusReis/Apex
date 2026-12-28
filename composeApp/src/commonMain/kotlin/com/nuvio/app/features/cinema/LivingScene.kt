package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import nuvio.composeapp.generated.resources.*
import kotlin.math.*

// Coordinates refer to the 400 x 400 inner print, after the atlas padding is removed.
// Cache masks per inspection. The shelf never creates a scene or observes the clock.
internal fun interface LivingScene {
    fun paint(scope: DrawScope, phase: Float)
}

// Composite adjacent one-pixel strips at native resolution before scaling the print.
// Otherwise antialiasing the clip edges exposes the backdrop between strips.
internal class PrintSurface {
    private val bitmap = ImageBitmap(400, 400)
    private val canvas = Canvas(bitmap)
    private val painter = CanvasDrawScope()
    fun render(target: DrawScope, retain: Boolean = false, block: DrawScope.() -> Unit) {
        // Some scenes paint only the moving layers over the original print.
        // Never carry a previous frame's ink into the next one.
        painter.draw(target, target.layoutDirection, canvas, Size(400f,400f)) {
            if (!retain) drawRect(Color.Transparent, blendMode = BlendMode.Clear)
            block()
        }
        target.drawImage(bitmap, Offset.Zero)
    }
}

private enum class Subject { Impala, Paper, Glasses, Desert, Dragon, Pool, Story }

private fun subject(id: Int, art: WorldArt?): Subject? = when {
    id == 737382 -> Subject.Pool
    id == 2344 -> Subject.Glasses
    id == 726871 -> Subject.Desert
    trophyCatalog[id] == TrophyDesign.Dragon -> Subject.Dragon
    art?.sheet == Res.drawable.cinema_supernatural -> Subject.Impala
    art?.sheet == Res.drawable.cinema_print_6 && art.index == 2 -> Subject.Paper
    storyFor(art) != null -> Subject.Story
    else -> null
}

internal fun hasLivingScene(id: Int) = worldArt[id]?.illustration != null || subject(id, worldArt[id] ?: classicPrints[id]) != null

internal fun livingScene(id: Int, bitmap: ImageBitmap, art: WorldArt?): LivingScene? {
    val scene = subject(id, art) ?: return null
    val source = if (scene != Subject.Dragon && art != null) {
        val cell = if (scene == Subject.Impala) bitmap.width else bitmap.width / 4
        val pad = (cell * .02f).toInt()
        val crop = cell - pad * 2
        val result = ImageBitmap(400, 400)
        Canvas(result).drawImageRect(bitmap, IntOffset(art.index % 4 * cell + pad, art.index / 4 * cell + pad),
            IntSize(crop, crop), IntOffset.Zero, IntSize(400, 400), Paint())
        result
    } else null
    return when (scene) {
        Subject.Story -> storyFor(art)!!.create(requireNotNull(source))
        Subject.Paper -> PaperScene(requireNotNull(source))
        Subject.Glasses -> Glasses(requireNotNull(source))
        Subject.Dragon -> Dragon(bitmap)
        Subject.Desert -> DesertMotion()
        Subject.Impala -> Impala(requireNotNull(source))
        Subject.Pool -> PoolScene(requireNotNull(source))
    }
}

internal const val tau = 6.2831855f
private val amber = Color(0xFFFFCE79)
private val ivory = Color(0xFFFFF4D3)
private val blue = Color(0xFFA4DFFF)
internal fun wave(a: Float) = .5f - .5f * cos(a)
internal fun polygon(vararg points: Int) = Path().apply {
    moveTo(points[0].toFloat(), points[1].toFloat())
    for (i in 2 until points.size step 2) lineTo(points[i].toFloat(), points[i+1].toFloat())
    close()
}
internal fun DrawScope.glow(x: Float, y: Float, radius: Float, color: Color, alpha: Float) {
    val p = Offset(x, y)
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha.coerceIn(0f, 1f)), Color.Transparent), p, radius), radius, p)
}

// Remap printed pigment into a transparent light pass once, preserving the paper grain.
internal fun ImageBitmap.pigment(r: Float, g: Float, b: Float, bias: Float): ImageBitmap {
    val result = ImageBitmap(width,height)
    Canvas(result).drawImage(this, Offset.Zero, Paint().apply {
        colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply {
            this[3,0] = r
            this[3,1] = g
            this[3,2] = b
            this[3,3] = 0f
            this[3,4] = bias
        })
    })
    return result
}

internal fun ramp(value: Float): Float {
    val u = value.coerceIn(0f, 1f)
    return u*u*(3-2*u)
}

private class Impala(private val source: ImageBitmap) : LivingScene {
    private val chrome = source.pigment(1.1f,1.4f,0f,-244f)
    private val gold = source.pigment(3f,0f,-3f,-65f)
    private val warm = ColorFilter.tint(ivory)
    private val emblem = ColorFilter.tint(amber)
    private val star = PathMeasure().apply {
        setPath(polygon(200,56, 230,143, 152,88, 248,88, 170,143), true)
    }
    private val trace = Path()
    private val lamps = floatArrayOf(77.5f,104f,295f,321f)
    private val body = Path().apply {
        moveTo(46f,292f)
        lineTo(49f,291f)
        lineTo(48f,265f)
        lineTo(53f,262f)
        quadraticBezierTo(58f,239f,85f,241f)
        lineTo(89f,239f)
        lineTo(88f,235f)
        cubicTo(77f,232f,85f,218f,94f,224f)
        quadraticBezierTo(99f,230f,92f,235f)
        lineTo(93f,238f)
        lineTo(97f,236f)
        lineTo(121f,196f)
        cubicTo(131f,184f,265f,184f,275f,196f)
        lineTo(299f,237f)
        lineTo(302f,238f)
        lineTo(304f,235f)
        cubicTo(295f,230f,304f,218f,311f,224f)
        quadraticBezierTo(317f,232f,307f,235f)
        lineTo(306f,239f)
        cubicTo(336f,242f,336f,240f,345f,261f)
        lineTo(350f,265f)
        lineTo(349f,292f)
        lineTo(352f,293f)
        lineTo(352f,300f)
        lineTo(339f,325f)
        lineTo(329f,326f)
        lineTo(329f,331f)
        lineTo(65f,331f)
        lineTo(65f,326f)
        lineTo(55f,324f)
        lineTo(46f,300f)
        close()
    }
    // A pine is rooted at (0,0). Project the entire silhouette from its depth.
    private val pines = List(5) { seed ->
        val rng = kotlin.random.Random(seed + 72)
        Path().apply {
            moveTo(-2f,0f)
            lineTo(0f,-147f)
            lineTo(2f,0f)
            close()
            for (side in listOf(-1,1)) for (tier in 0..18) {
                val y = -145f + tier*6f
                val span = (3f+tier*1.85f)*(.68f+rng.nextFloat()*.46f)
                moveTo(0f,y)
                for (j in 1..8) {
                    val x = span*j/8f
                    lineTo(side*x,y+x*.62f-rng.nextFloat()*3f)
                    lineTo(side*x*.91f,y+x*.62f+1f)
                }
                for (j in 8 downTo 1) {
                    val x = span*j/8f
                    lineTo(side*x,y+x*.6f+4f+rng.nextFloat()*5f)
                    lineTo(side*x*.87f,y+x*.6f+3f)
                }
                lineTo(0f,y+8f)
                close()
            }
        }
    }
    private val verge = Brush.verticalGradient(
        listOf(Color(0xFF577078),Color(0xFF223440),Color(0xFF101D27)),188f,285f)
    private val asphalt = Brush.verticalGradient(
        listOf(Color(0xFFA79980),Color(0xFF625C54),Color(0xFF333034)),191f,258f)
    private val road = polygon(199,190, 650,444, -252,444)
    private val glass = polygon(130,199,265,199,283,233,116,233)
    private val rubber = Color(0xFF13191F)
    private val shade = Color(0xFF142330)
    private val sides = intArrayOf(-1,1)
    private val track = Color(0xFFE5A445)
    private val grit = Path().apply {
        val rng = kotlin.random.Random(91)
        repeat(2300) {
            val x = rng.nextFloat()*400f
            val y = 191f+rng.nextFloat()*210f
            moveTo(x,y)
            lineTo(x+(y-190f)*.021f,y+.32f)
        }
    }

    // Distant treeline converges on the same horizon as the moving pines.
    private val ridges = List(3) { layer ->
        val rng = kotlin.random.Random(473 + layer)
        Path().apply {
            for (side in sides) for (i in 0..88) {
                val d = 1f + i * 1.15f + layer * 4f
                val x = 199f + side*d
                val y = 190f + d*.52f
                val h = (7f + d*(.8f + layer*.23f)) * (.66f + .49f*rng.nextFloat())
                val w = h*.23f
                moveTo(x-w,y)
                lineTo(x-w*.46f,y-h*.54f)
                lineTo(x-w*.65f,y-h*.48f)
                lineTo(x,y-h)
                lineTo(x+w*.65f,y-h*.48f)
                lineTo(x+w*.46f,y-h*.54f)
                lineTo(x+w,y)
                close()
            }
        }
    }
    private val haze = Brush.verticalGradient(
        listOf(Color(0xFF63777A),Color(0xFF304955),Color(0xFF192E39)),183f,198f)
    private fun DrawScope.highway(t: Float) {
        drawRect(verge,Offset(0f,188f),Size(400f,212f))
        ridges.forEachIndexed { i, ridge -> drawPath(ridge,haze,alpha=.52f+i*.19f) }
        for (side in sides) {
            for (layer in 0..1) for (i in 0..31) {
                val u = (t+(i+.31f*layer+.1f*side)/32f)%1f
                val z = 1f/(.25f+6f*(1f-u))
                val x = 199f+side*(102f+layer*43f)*z
                if (abs(x-199)>200f+42f*z) continue
                val h = z*(.89f+.26f*sin(i*31f+side))
                translate(x,190f+51f*z) {
                    scale(z,h,Offset.Zero) {
                        drawPath(pines[i%5],if(layer==1) shade else rubber,
                            alpha=ramp(u*1.65f)*(.46f+.54f*ramp(z)))
                    }
                }
            }
        }
        drawPath(road,asphalt)
        for (side in sides) {
            drawLine(ivory,Offset(199f,190f),Offset(199f+side*256f,334f),2f,alpha=.73f)
            for (i in 0..15) {
                val u = (t+i/16f)%1f
                val near = 12f/(1.04f-u)
                val far = 12f/(1.061f-u)
                drawLine(track,Offset(199f+side*far*.038f,190f+far),
                    Offset(199f+side*near*.038f,190f+near),near*.042f,alpha=ramp(u*4))
            }
        }
        clipPath(road) {
            drawPath(grit,Color.Black,alpha=.35f,style=Stroke(.85f))
            for (i in 0..159) {
                val u = (t*4+i*.618034f)%1f
                val depth = 12f/(1.05f-u)
                val x = ((i*73)%155-77)*depth*.021f
                val pos = Offset(199f+x,190f+depth)
                drawLine(if(i%4==0) ivory else Color.Black,pos,
                    pos+Offset(x,depth)*(.00036f*depth),.8f,alpha=.31f*ramp(u*5f))
            }
        }
    }
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase%1f
        val a = tau*t
        val approach = ramp(t/.55f)*(1f-ramp((t-.59f)/.41f))
        val zoom = .44f+.58f*approach
        val power = ramp((t-.045f)*12f)*(1f-ramp((t-.94f)*17f))
        // Front tracking shot: road markings and trees recede behind the car.
        highway(1f-t)
        val reveal = ramp((t-.54f)*5f)
        val fade = 1f-ramp((t-.91f)*11.2f)
        trace.reset()
        star.getSegment(0f,star.length*reveal,trace,true)
        drawPath(trace,ivory,alpha=fade*.66f,style=Stroke(2f,cap=StrokeCap.Round,join=StrokeJoin.Round))
        clipRect(88f,0f,310f,171f) {
            drawImage(gold,Offset.Zero,alpha=.68f*reveal*fade,colorFilter=emblem)
        }

        // The horizon stays at windshield height. Both tyres share the road plane.
        val origin = Offset(199f,205f)
        translate(3f*sin(2*a)*approach,0f) {
            scale(zoom,zoom,origin) {
                scale(1f,.135f,Offset(199f,351f)) {
                    glow(199f,351f,185f,Color.Black,1f)
                }
                drawRect(rubber,Offset(83f,310f),Size(232f,31f))
                for (x in listOf(86f,312f)) {
                    scale(1f,.19f,Offset(x,355f)) {
                        glow(x,355f,62f,Color.Black,.98f)
                    }
                    drawRoundRect(rubber,Offset(x-21f,301f),Size(42f,55f),CornerRadius(12f))
                    for (i in -3..3) {
                        drawLine(Color(0xFF27272A),Offset(x+i*5f,329f),Offset(x+i*5f,352f),1.2f)
                    }
                    scale(1f,.28f,Offset(x,365f)) {
                        glow(x,391f,100f,amber,.23f*power)
                    }
                }
                translate(0f,1.4f*sin(13*a)+.65f*sin(23*a)) {
                    clipPath(body) {
                        drawImage(source,Offset.Zero)
                        clipRect(46f,239f,353f,328f) {
                            drawImage(chrome,Offset.Zero,alpha=.32f*power,colorFilter=warm)
                        }
                        clipPath(glass) {
                            for (i in 0..5) {
                                val u = (t*4+i/6f)%1f
                                translate(80f+260f*u,248f) {
                                    scale(.69f,.46f,Offset.Zero) {
                                        drawPath(pines[i%5],shade,alpha=.48f)
                                    }
                                }
                            }
                        }
                    }
                    lamps.forEachIndexed { index,x ->
                        val intensity = if (index==0 || index==3) power else ramp((power-.55f)*2.3f)
                        val p = Offset(x,280f)
                        drawCircle(Color(0xFF36281D),11f,p,alpha=.77f*(1-intensity))
                        glow(x,280f,46f,amber,.64f*intensity)
                        glow(x,280f,14f,ivory,intensity)
                        scale(1f,.048f,p) { glow(x,280f,59f,ivory,.67f*intensity) }
                    }
                }
            }
        }
    }
}

private class Glasses(private val source: ImageBitmap) : LivingScene {
    private val phosphor = source.pigment(-.65f,2.5f,-.7f,-140f)
    private val hot = ColorFilter.tint(Color(0xFFC6FFD3))
    private val glasses = Path().apply {
        addOval(Rect(45f,147f,175f,277f))
        addOval(Rect(226f,147f,356f,277f))
        addRect(Rect(24f,199f,48f,210f))
        addRect(Rect(352f,198f,377f,211f))
    }
    private val bridge = polygon(171,190,186,183,207,182,229,190,228,201,212,194,191,193,173,200)
    private val lenses = listOf(110f,291f).map { Path().apply { addOval(Rect(Offset(it,212f),58f)) } }
    private val strips = listOf(0,21,34,51,72,97,123,141,157,184,218,248,257,276,305,332,349,362,377,400)
    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        fun rain(alpha: Float, reflection: Boolean) {
            for (i in 0 until strips.lastIndex) {
                val x = strips[i]
                val w = strips[i+1] - x
                // Tile only the code above the frames. No lens or bridge pixels enter the rain.
                val speed = 2 + i % 4
                val offset = ((phase * speed + i * .618f) % 1f) * 143f
                val head = ((phase * (speed - 1) + i * .381966f) % 1f)*580 - 70
                var y = offset - 143f
                while (y < 400) {
                    val pos = IntOffset(x + if (reflection) 6 else 0, y.roundToInt())
                    val strip = IntSize(w,143)
                    drawImage(source,IntOffset(x,0),strip,pos,strip,alpha = alpha)
                    if (y < head && y+143 > head-88) {
                        for (band in 0..4) {
                            val bottom = head - band * 17
                            clipRect(0f,bottom-17,400f,bottom) {
                                drawImage(phosphor,IntOffset(x,0),strip,pos,strip,
                                    alpha = (.94f-.2f*band)*alpha,colorFilter = hot)
                            }
                        }
                    }
                    y += 143f
                }
            }
        }
        clipPath(glasses, ClipOp.Difference) { clipPath(bridge, ClipOp.Difference) { rain(1f,false) } }
        lenses.forEachIndexed { i, lens ->
            clipPath(lens) {
                // Reflected streams are compressed and mirrored in the curved glass.
                val pivot = Offset(110f+181f*i,212f)
                scale(-.72f,.83f,pivot) { rain(.5f,true) }
                val x = 110 + 181 * i + sin(phase * tau + i * .35f) * 94
                val from = Offset(x-17,202f)
                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color(0x4296FFBC), Color.Transparent),
                    from, from + Offset(34f,22f)))
            }
        }
    }
}
