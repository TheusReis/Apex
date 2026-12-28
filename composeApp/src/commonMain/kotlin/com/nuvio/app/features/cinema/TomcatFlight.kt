package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*
import kotlin.random.Random

// Coordinates are in the 400-unit inner print. The camera follows the jet, not the cloud banks.
private val outline = Color(0xff1d2230)
private val charcoal = Color(0xff32353b)
private val metal = Color(0xff9a7860)
private val sunlit = Color(0xffebae70)
private val whiteHot = Color(0xffffefbb)
private const val period = 600f

private class Flight(t: Float) {
    private val a = tau*t
    val thrust = wave(a-.6f).pow(3) + .35f*wave(2*a+.4f).pow(4)
    val center = Offset(194 + 17*sin(a-1.9f), 191 + 43*sin(a+.45f) + 8*sin(2*a))
    val size = .84f - .132f*cos(a-.7f)
    val angle = -13f + 13*cos(a+.45f) + 4*cos(2*a)
    val bank = .78f + .28f*sin(a+.6f) + .041f*sin(2*a)
    val sweep = .22f
    // Project the lateral station and height of each panel as the aircraft rolls.
    fun point(x: Float, z: Float, h: Float = 0f) =
        Offset(x + .29f*(z*cos(bank)+h*sin(bank)),z*sin(bank)-h*cos(bank))
    fun exhaust(side: Int): Offset {
        val p = point(-107f,side*21f,-4f)*size
        val r = angle*tau/360
        return center + Offset(p.x*cos(r)-p.y*sin(r),p.y*cos(r)+p.x*sin(r))
    }
}

// A periodic silhouette with several scales of cloud lobes. Overlap at the join so
// a bank can pass the entire viewport without a seam or a reset in mid-flight.
private fun bank(seed: Int, base: Float, height: Float): Path {
    val random = Random(seed)
    val path = Path()
    for (i in 0..59) {
        val x = i*10f
        val a = tau*i/60
        val y = base + height*(.58f*sin(a+seed)+.24f*sin(3*a)+.18f*sin(7*a+seed))
        val r = 10f+random.nextFloat()*19
        for (copy in -1..1) {
            val left = x+copy*period
            path.addOval(Rect(left-r,y-r,left+r,y+r))
            path.addRect(Rect(left-7,y,left+7,460f))
        }
        repeat(6) {
            val u = random.nextFloat()*tau
            val small = 2+random.nextFloat()*6
            for (copy in -1..1) {
                val c = Offset(x+copy*period+r*cos(u),y+r*sin(u))
                path.addOval(Rect(c,small))
            }
        }
    }
    return path
}

private fun clouds(seed: Int, base: Float, height: Float, colors: List<Color>): ImageBitmap {
    // Include the next viewport in the same texture to avoid sampling a transparent edge.
    val result = ImageBitmap(2000,800)
    val canvas = Canvas(result)
    canvas.scale(2f,2f)
    colors.forEachIndexed { i,c ->
        canvas.drawPath(bank(seed,base+i*16,height),Paint().apply { color=c })
    }
    return result
}

internal fun printGrain(): ImageBitmap {
    val result = ImageBitmap(600,600)
    val canvas = Canvas(result)
    val random = Random(414)
    val paint = Paint()
    repeat(46000) {
        paint.color = if (random.nextBoolean()) Color(0x12fff2cb) else Color(0x0f361725)
        canvas.drawCircle(Offset(random.nextFloat()*600,random.nextFloat()*600),.35f+random.nextFloat(),paint)
    }
    return result
}

internal class TomcatFlight : LivingScene {
    private val far = clouds(15,286f,54f,listOf(Color(0xffffbc63),Color(0xffea6840)))
    private val low = clouds(41,332f,60f,listOf(Color(0xffffc365),Color(0xffbe473a),Color(0xff963b39)))
    private val near = clouds(8,406f,68f,listOf(Color(0xffffab53),Color(0xff9d3637),Color(0xff692f38)))
    private val paper = printGrain()
    private val sky = Brush.verticalGradient(listOf(Color(0xffc63d32), Color(0xffff8849),
        Color(0xffffa650),Color(0xffc84235)),0f,400f)
    private val sun = Brush.verticalGradient(listOf(Color(0xffffe17c),Color(0xffffb846)),28f,230f)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase%1f
        val jet = Flight(t)
        val camera = (191-jet.center.y)*.31f
        drawRect(sky,size=Size(400f,400f))
        glow(254f,126+camera,149f,Color(0xffffbe44),.62f)
        drawCircle(sun,98f,Offset(254f,126+camera))
        // High, wind-sheared streaks pass between the sun and the distant cloud line.
        repeat(10) { i ->
            val x = (i*173f+period*(1-t))%period-100f
            val y = 29+i*43%201+camera
            val tint = if(i%2==0) Color(0xffffbc60) else Color(0xfffa8545)
            drawOval(tint,Offset(x-79,y),Size(158f,2.4f))
            repeat(17) { k ->
                val r = 1.5f+wave(i*54f+k*7f)*5
                drawOval(tint,Offset(x-54+k*6f,y-r),Size(3*r,1.55f*r))
            }
        }
        fun layer(bitmap: ImageBitmap, rate: Int) {
            val x = -period*((t*rate)%1)
            scale(.5f,.5f,Offset.Zero) {
                drawImage(bitmap,Offset(x*2,0f))
                // The scrolled viewport always lies inside the cached bank.
            }
        }
        layer(far,1)
        layer(low,2)
        trails(t,jet)
        translate(jet.center.x,jet.center.y) {
            rotate(jet.angle,Offset.Zero) {
                scale(jet.size,jet.size,Offset.Zero) { aircraft(jet,t) }
            }
        }
        layer(near,3)
        scale(2f/3,2f/3,Offset.Zero) { drawImage(paper,Offset.Zero) }
    }
}

// Follow the engine's earlier positions in camera space. Fresh vapor is narrow and
// bright, then the two turbulent wakes spread, curl and disperse independently.
private fun DrawScope.trails(t: Float, jet: Flight) {
    val steps = 60
    val history = Array(steps+1) { Flight(t-it*.0019f) }
    for (side in listOf(-1,1)) {
        var last = jet.exhaust(side)
        for (i in 1..steps) {
            val f = i.toFloat()/steps
            val past = history[i]
            val drift = sin((f*3-t*13)*tau+side)*f*5 + sin((f*11-t*29)*tau)*f*2
            val p = past.exhaust(side) + Offset(-208*f, 208*f*tan(-past.angle*tau/360)*.62f+drift)
            val opacity = (1-f)*(1-f)
            val width = 2f+f*(19+5*sin((f*8-t*23)*tau+side))
            drawLine(whiteHot.copy(alpha=.26f*opacity),last,p,width*1.9f,StrokeCap.Round)
            drawLine(whiteHot.copy(alpha=.89f*opacity),last,p,width*.54f,StrokeCap.Round)
            last = p
        }
        val tip = jet.exhaust(side)
        val end = tip+Offset(-1f,tan(-jet.angle*tau/360))*(9+jet.thrust*(31+3*sin(t*tau*29)))
        drawLine(Brush.linearGradient(listOf(whiteHot,Color(0xffff8e23),Color.Transparent),tip,end),
            tip,end,4+jet.thrust*3,StrokeCap.Round)
        glow(tip.x,tip.y,8+jet.thrust*17,Color(0xffff7121),.78f)
    }
}

private fun DrawScope.aircraft(j: Flight, t: Float) {
    // All surfaces use the same longitudinal, span and height coordinates.
    fun p(x: Int, z: Int, h: Int = 0) = j.point(x.toFloat(),z.toFloat(),h.toFloat())
    fun plate(points: List<Offset>, fill: Color, width: Float = 1.2f) {
        val shape = Path().apply {
            moveTo(points.first().x,points.first().y)
            for (i in 1 until points.size) lineTo(points[i].x,points[i].y)
            close()
        }
        drawPath(shape,fill)
        if (width > 0) drawPath(shape,outline,style=Stroke(width,join=StrokeJoin.Round))
    }
    val steel = Color(0xff5b514b)
    val sand = Color(0xffbd9674)
    val dusk = Color(0xff433e40)
    val red = Color(0xffcf5934)

    // The stabilizers pivot on the outside of the engine fairings, ahead of the nozzles.
    fun stabilizer(side: Int) {
        fun at(x: Int,z: Int) = p(x,side*z,3)
        plate(listOf(at(-54,28),at(-101,73),at(-115,69),at(-107,28)),metal)
        drawLine(sunlit,at(-55,29),at(-101,73),1.2f)
        drawLine(steel,at(-101,33),at(-110,69),.9f)
    }
    fun rudder(side: Int) {
        fun at(x: Int,h: Int) = j.point(x.toFloat(),side*(20f+.12f*h),h.toFloat())
        plate(listOf(at(-54,9),at(-92,61),at(-110,61),at(-101,9)),charcoal)
        plate(listOf(at(-109,59),at(-93,59),at(-96,55),at(-108,55)),red,0f)
        drawLine(sunlit,at(-92,61),at(-54,9),1.4f)
        drawLine(outline,at(-101,53),at(-92,15),1.2f)
        drawLine(steel,at(-101,53),at(-88,53),.85f)
        drawLine(sand,at(-92,37),at(-82,37),1.6f)
        drawLine(sand,at(-89,33),at(-84,33),1f)
    }
    fun nacelle(side: Int) {
        fun at(x: Int,z: Int,h: Int) = p(x,side*z,h)
        val nozzle = j.point(-107f,side*21f,-4f)
        // A tapered sleeve covers the joint between exhaust and nacelle.
        plate(listOf(nozzle+Offset(0f,-8f),nozzle+Offset(22f,-11f),
            nozzle+Offset(22f,10f),nozzle+Offset(0f,8f)),charcoal)
        for (k in 1..3) {
            val pos = nozzle+Offset(3.6f*k,0f)
            drawLine(metal,pos-Offset(0f,7f),pos+Offset(0f,7f),.9f)
        }
        drawOval(outline,nozzle-Offset(3.8f,8f),Size(7.6f,16f))
        drawOval(sunlit,nozzle-Offset(2.3f,6f),Size(4.6f,12f))
        glow(nozzle.x,nozzle.y,9f,whiteHot,.4f+.42f*j.thrust)
        plate(listOf(at(-94,21,9),at(-64,21,12),at(75,21,5),at(64,21,-15),
            at(-76,21,-14),at(-94,21,-12)),dusk)
        drawLine(metal,at(-93,21,-8),at(61,21,-12),1.5f)
    }
    stabilizer(-1)
    nacelle(-1)
    plate(listOf(p(-108,-18),p(46,-19),p(46,19),p(-108,18),p(-115,0)),steel)
    nacelle(1)
    stabilizer(1)

    // One continuous upper skin runs from wingtip to wingtip. The pivots remain
    // inside the fixed gloves at every sweep angle; there is no outlined root seam.
    val c = cos(j.sweep)
    val s = sin(j.sweep)
    fun wing(side: Int, span: Float, chord: Float): Offset {
        // Dimensions in the plan view: hinge at station -7, half-span 42.
        // The forward edge starts at 20 degrees before sweep is applied.
        val x = 18 - 33*span - (46-27*span)*chord
        val z = 6 + 89*span + chord*(5*span-7)
        return j.point(-7+x*c-z*s,side*(42+z*c+x*s),9f)
    }
    fun edge(side: Int) = listOf(p(77,side*11,9),p(77,side*23,9),
        wing(side,0f,0f),wing(side,1f,0f),wing(side,1f,1f),
        wing(side,0f,1f),p(-51,side*35,9),p(-94,side*31,8),p(-96,side*11,8))
    plate(edge(-1)+edge(1).asReversed(),metal,1.6f)
    for (side in listOf(-1,1)) {
        fun w(u: Float,v: Float) = wing(side,u,v)
        plate(listOf(w(0f,0f),w(1f,0f),w(1f,.17f),w(0f,.17f)),sand,0f)
        drawLine(sunlit,w(0f,.07f),w(1f,.07f),1.05f)
        drawLine(outline,w(0f,0f),w(1f,0f),1.7f)
        drawLine(steel,w(0f,.17f),w(1f,.17f),.7f)
        drawLine(charcoal,w(.19f,.78f),w(.97f,.78f),1f)
        for (station in listOf(.42f,.7f,.94f)) {
            drawLine(steel,w(station,.78f),w(station,1f),.8f)
        }
        drawLine(outline,w(.96f,0f),w(.96f,1f),1.25f)
        val lip = p(77,side*23,9)
        val corner = w(0f,0f)
        val shoulder = p(16,side*29,9)
        plate(listOf(p(77,side*11,9),lip,corner,shoulder),sand,0f)
        drawLine(sunlit,lip,corner,2.6f)
        drawLine(outline,lip,corner,1.25f)
        drawLine(steel,corner,p(-19,side*34,9),.9f)
        drawLine(steel,p(61,side*22,9),shoulder,.85f)
        drawLine(outline,p(77,side*11,9),lip,2.2f)
        drawLine(steel,p(-91,side*20,9),p(-29,side*23,9),1.1f)
    }
    rudder(-1)

    // Cross sections are specified in aircraft space (station, height, half-width,
    // half-height). The apparent upper/lower edges move around each ellipse with roll.
    fun section(x: Float,h: Float,w: Float,r: Float,upper: Boolean): Offset {
        val lateral = w*sin(j.bank)
        val vertical = r*cos(j.bank)
        val k = (if (upper) -1 else 1)/hypot(lateral,vertical)
        return j.point(x,w*lateral*k,h-r*vertical*k)
    }
    fun hull(sections: List<Pair<Offset,Offset>>) = Path().apply {
        moveTo(sections.first().first.x,sections.first().first.y)
        for ((top,_) in sections) lineTo(top.x,top.y)
        for (i in sections.indices.reversed()) {
            val bottom = sections[i].second
            lineTo(bottom.x,bottom.y)
        }
        close()
    }
    fun shell(x: Int,h: Int,w: Int,r: Int): Pair<Offset,Offset> {
        fun point(upper: Boolean) = section(x.toFloat(),h.toFloat(),w.toFloat(),r.toFloat(),upper)
        return point(true) to point(false)
    }
    val spine = hull(listOf(shell(-96,7,5,4),shell(-40,9,10,6),shell(28,9,13,9),
        shell(64,4,14,14),shell(85,1,14,16),shell(106,0,13,14),
        shell(125,0,11,11),shell(146,0,7,7),shell(166,0,1,1)))
    val crown = p(40,0,17)
    drawPath(spine,Brush.verticalGradient(listOf(sand,metal,steel,charcoal,outline),crown.y-7,crown.y+26))
    drawPath(spine,outline,style=Stroke(1.35f))
    clipPath(spine) {
        drawLine(sunlit,p(-95,0,11),crown,1.6f)
        drawLine(steel,p(-87,6,9),p(42,9,14),.95f)
        drawLine(metal,p(46,12,5),p(120,11,2),1.1f)
        val seam = Path().apply {
            val top = p(123,-13,11)
            val bottom = p(123,13,-11)
            val mid = p(117,12,12)
            moveTo(top.x,top.y)
            quadraticTo(mid.x,mid.y,bottom.x,bottom.y)
        }
        drawPath(seam,outline,style=Stroke(1.1f))
    }

    // Both seats, canopy hoops and reflections follow the same projected cockpit.
    val glass = hull(listOf(shell(42,16,2,1),shell(56,17,7,5),shell(73,19,9,8),
        shell(87,19,9,9),shell(99,17,9,9),shell(109,15,7,6),shell(118,12,2,1)))
    val bounds = glass.getBounds()
    drawPath(glass,Brush.verticalGradient(listOf(Color(0xffb9d6ce),Color(0xff557488),
        Color(0xff1b2835),outline),bounds.top,bounds.bottom))
    clipPath(glass) {
        for (x in listOf(69,92)) {
            drawCircle(outline,3.7f,p(x,0,19))
            val top = section(x+5f,18f,10f,10f,true)
            val bottom = section(x+5f,18f,10f,10f,false)
            val mid = p(x+11,6,23)
            val hoop = Path().apply {
                moveTo(top.x,top.y)
                quadraticTo(mid.x,mid.y,bottom.x,bottom.y)
            }
            drawPath(hoop,outline,style=Stroke(2f))
        }
        val light = j.point(58+41*wave(t*tau),-4f,24f)
        glow(light.x,light.y,11f,whiteHot,.95f)
    }
    drawPath(glass,outline,style=Stroke(1.55f))
    rudder(1)
}
