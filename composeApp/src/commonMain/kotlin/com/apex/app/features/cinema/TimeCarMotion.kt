package com.apex.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal class TimeCarMotion(private val source: ImageBitmap) : LivingScene {
    private val ink = Color(0xff101930)
    private val cream = Color(0xfff5deb8)
    private val cyan = Color(0xff57d6ff)
    private val flame = Color(0xffff7828)
    private val frame = Size(400f,400f)
    private val horizon = Offset(58f,192f)
    private val clock = Offset(214f,137f)
    private val sky = Brush.verticalGradient(listOf(
        Color(0xff090e23), Color(0xff183358), Color(0xff315f87),
        Color(0xff162945), Color(0xff080e22)
    ), endY = 400f)
    private val hills = polygon(0,166, 16,159, 42,175, 56,182, 75,177, 101,161,
        118,169, 144,150, 186,176, 215,169, 246,176, 289,150, 301,154,
        335,125, 357,143, 380,121, 400,128, 400,193, 0,193)
    private val ridge = polygon(0,173, 31,183, 58,190, 101,178, 119,180, 152,165,
        186,179, 231,185, 279,169, 297,174, 346,146, 359,151, 400,131, 400,193, 0,193)
    private val grain = Path().apply {
        val random = kotlin.random.Random(88)
        repeat(7600) {
            val x = random.nextFloat()*400f
            val y = random.nextFloat()*400f
            moveTo(x,y)
            lineTo(x + random.nextFloat()*1.6f,y+.4f)
        }
    }
    private val stars = kotlin.random.Random(19).let { r ->
        List(108) { Offset(r.nextFloat()*400f, r.nextFloat()*173f) }
    }

    // Each tick and numeral is cut from the same narrow strokes as the car trim.
    private val dial = Path().apply {
        fun mark(x: Float, y: Float, endX: Float, endY: Float, a: Float) {
            val c = cos(a)
            val s = sin(a)
            moveTo(clock.x+x*c-y*s, clock.y+x*s+y*c)
            lineTo(clock.x+endX*c-endY*s, clock.y+endX*s+endY*c)
        }
        repeat(60) { i ->
            val a = tau*i/60
            mark(0f,-99f,0f,if (i%5==0) -91f else -96f,a)
        }
        listOf("XII","I","II","III","IV","V","VI","VII","VIII","IX","X","XI")
            .forEachIndexed { hour, label ->
                val a = tau*hour/12
                val width = label.sumOf { if (it == 'I') 5 else 11 }
                var x = -width/2f
                for (letter in label) {
                    when (letter) {
                        'I' -> mark(x+2.5f,-87f,x+2.5f,-75f,a)
                        'V' -> {
                            mark(x+1,-87f,x+5.5f,-75f,a)
                            mark(x+10,-87f,x+5.5f,-75f,a)
                        }
                        else -> {
                            mark(x+1,-87f,x+10,-75f,a)
                            mark(x+10,-87f,x+1,-75f,a)
                        }
                    }
                    x += if (letter == 'I') 5 else 11
                }
            }
    }

    private fun DrawScope.timepiece(t: Float, spin: Float, surge: Float) {
        drawRect(sky, size = frame)
        stars.forEachIndexed { i, p ->
            val light = .25f + .7f*wave(tau*t*(i%3+1)+i)
            drawCircle(cream, if (i%8==0) 1.45f else .75f, p, alpha = light)
            if (i%8==0) drawLine(cream, p-Offset(0f,3f), p+Offset(0f,3f), .9f, alpha = light)
        }
        clipRect(0f,0f,400f,horizon.y) {
            dialInSky(t,spin,surge)
        }
        drawPath(hills,Color(0xff244466))
        drawPath(ridge,ink)
        glow(horizon.x,horizon.y,90f,cyan,.48f)
        drawPath(grain,ink,alpha=.33f,style=Stroke(.9f))
    }

    private fun DrawScope.dialInSky(t: Float, spin: Float, surge: Float) {
        glow(clock.x,clock.y,151f,cyan,.12f+.42f*surge)
        drawCircle(ink,102f,clock,alpha=.62f)
        drawCircle(cream,103f,clock,alpha=.85f,style=Stroke(2f))
        drawCircle(cream,100f,clock,alpha=.54f,style=Stroke(.9f))
        drawCircle(cream,70f,clock,alpha=.55f,style=Stroke(1f))
        drawPath(dial,cream,style=Stroke(1.65f))
        fun hand(angle: Float, length: Float, width: Float) {
            rotate(angle,clock) {
                drawLine(cream, clock + Offset(0f,10f), clock - Offset(0f,length), width)
                drawCircle(ink,width,clock-Offset(0f,length-9f))
                drawCircle(cream,width,clock-Offset(0f,length-9f),style=Stroke(1.5f))
            }
        }
        hand(305f + 360f*spin,46f,4f)
        hand(60f + 4320f*spin,65f,2.4f)
        val second = tau*(t + 4f*spin)
        drawLine(cyan,clock,clock+Offset(sin(second),-cos(second))*89f,1.5f)
        drawCircle(cream,5f,clock)
        drawCircle(ink,2.4f,clock)
    }

    // Extend the tire contact line (76,290) -> (145,317) to the horizon.
    // Its vanishing point is off-screen to the left in this three-quarter view.
    private val vanishing = Offset(145f - (317f-horizon.y)*69f/27f, horizon.y)
    private val entry = Offset(15f,251f)
    private fun roadPoint(x: Float, depth: Float) =
        vanishing + Offset(x-vanishing.x,317f-vanishing.y)*depth

    private val shoulders = listOf(31f,58f,83f,425f,457f,493f).map { roadPoint(it,2f) }

    private fun DrawScope.road(travel: Float, speed: Float) {
        for (end in shoulders) {
            drawLine(cyan,vanishing,end,9f,alpha=.12f)
            drawLine(cyan,vanishing,end,1.5f,alpha=.68f)
        }
        for (i in 0 until 62) {
            // A camera facing the car sees the pavement recede toward the horizon.
            val phase = i*.618034f - travel
            val u = phase - floor(phase)
            val x = 8f + (i*179%585)
            val depth = 2.1f*u*u
            val p = roadPoint(x,depth)
            val q = roadPoint(x,depth*(.88f-.12f*speed))
            drawLine(if (i%5==0) cream else cyan,p,q, .6f+2.6f*depth,
                alpha = (.31f+.45f*speed)*ramp(u*6f)*ramp((1f-u)*8f))
        }
    }

    private val tongues = Path()
    private val cores = Path()

    private fun Path.flare(base: Offset, tip: Offset, width: Float) {
        moveTo(base.x-width,base.y)
        quadraticTo(base.x-width,tip.y + width,tip.x,tip.y)
        quadraticTo(base.x,tip.y + width,base.x+width,base.y)
        close()
    }

    private fun DrawScope.fire(travel: Float, energy: Float, reach: Float) {
        if (energy <= 0f) return
        tongues.reset()
        cores.reset()
        for (wheel in listOf(145f,362f)) {
            val end = roadPoint(wheel,reach)
            drawLine(flame,vanishing,end,25f,alpha=.24f*energy)
            drawLine(flame,vanishing,end,10f,alpha=.8f*energy)
            drawLine(cream,vanishing,end,3f,alpha=energy)
            for (i in 1..88) {
                val u = i/44f
                if (u > reach) break
                val p = roadPoint(wheel,u)
                val flicker = wave(i*17.3f+travel*14f)
                val height = (8f+23f*flicker)*u*energy
                val tip = p - Offset(height*(.24f+.4f*wave(i+travel*7f)),height)
                tongues.flare(p,tip,7f*u)
                cores.flare(p,p+(tip-p)*.65f,4f*u)
                if (i%3==0) drawCircle(cream,1.2f,tip-Offset(5f,12f*flicker),alpha=energy*u*.5f)
            }
        }
        drawPath(tongues,flame,alpha=energy)
        drawPath(cores,cream,alpha=energy)
    }

    // Outlines follow the original print in its 400-unit coordinate system.
    // Use its pigments for grain and shading, with vector edges at every zoom.
    private val skin = Path().apply {
        moveTo(62f,230f)
        lineTo(65f,227f)
        quadraticTo(67f,216f,73f,210f)
        lineTo(105f,186f)
        quadraticTo(114f,180f,124f,180f)
        quadraticTo(180f,176f,251f,181f)
        lineTo(308f,215f)
        lineTo(371f,233f)
        quadraticTo(376f,234f,382f,254f)
        lineTo(388f,256f)
        lineTo(385f,272f)
        lineTo(377f,276f)
        lineTo(191f,281f)
        lineTo(163f,284f)
        lineTo(154f,255f)
        cubicTo(146f,230f,126f,234f,130f,277f)
        lineTo(89f,265f)
        cubicTo(88f,246f,84f,228f,76f,228f)
        cubicTo(69f,228f,66f,240f,64.5f,247f)
        quadraticTo(62f,247f,62f,243f)
        close()
    }
    private val chassis = polygon(66,229, 76,219, 151,228, 159,247, 383,266, 369,281,
        367,293, 196,298, 170,294, 157,286, 87,267, 64,252, 63,244)
    private val archLines = Path().apply {
        moveTo(66f,231f)
        quadraticTo(70f,223f,76f,223f)
        moveTo(80f,224f)
        quadraticTo(85f,227f,86f,233f)
        moveTo(127f,269f)
        cubicTo(126f,248f,135f,232f,147f,232f)
        moveTo(151f,235f)
        quadraticTo(157f,240f,157f,249f)
        moveTo(160f,248f)
        lineTo(169f,251f)
        moveTo(158f,261f)
        lineTo(161f,273f)
    }
    private val rearGlass = polygon(74,211, 111,187, 90,211)
    private val windshield = polygon(137,216, 152,182, 251,184, 304,215)
    private val hoodSeams = Path().apply {
        moveTo(140f,216f)
        lineTo(195f,238f)
        moveTo(161f,216f)
        lineTo(208f,233f)
        moveTo(304f,215f)
        lineTo(350f,232f)
        moveTo(185f,234f)
        lineTo(364f,232f)
        moveTo(185f,234f)
        lineTo(176f,257f)
        lineTo(191f,260f)
    }
    private val grille = polygon(190,257, 194,237, 373,235, 380,255)
    private val bumper = polygon(174,258, 192,261, 386,257, 384,271, 191,276, 176,273)
    private val valance = polygon(178,277, 374,275, 367,293, 196,297, 171,293, 164,283)
    private val pinstripe = polygon(85,235, 133,246, 130,251, 86,240)
    private val badge = Path().apply {
        moveTo(278f,249f)
        lineTo(278f,245f)
        lineTo(282f,245f)
        lineTo(283f,247f)
        lineTo(282f,249f)
        close()
        moveTo(285f,249f)
        lineTo(285f,245f)
        lineTo(288f,248f)
        lineTo(290f,245f)
        lineTo(290f,249f)
        moveTo(298f,245f)
        lineTo(293f,245f)
        lineTo(293f,249f)
        lineTo(298f,249f)
    }
    private val tire = Color(0xff11192a)
    private val trim = Color(0xff27324a)
    private val rimLight = Color(0xff497591)

    private fun DrawScope.wheel(hub: Offset, radius: Float, width: Float) {
        drawRect(tire,hub-Offset(0f,radius),Size(width,radius*2f))
        val inner = hub + Offset(width,0f)
        scale(.43f,1f,inner) { drawCircle(tire,radius,inner) }
        // Preserve the narrow cream rim and the dark crescent on its inner side.
        scale(.43f,1f,hub) {
            drawCircle(ink,radius,hub)
            drawCircle(trim,radius*.94f,hub,style=Stroke(1.6f))
            drawCircle(cream,radius*.68f,hub)
            drawCircle(ink,radius*.56f,hub-Offset(radius*.07f,0f))
            drawCircle(cream,radius*.49f,hub+Offset(radius*.06f,0f))
            drawCircle(tire,radius*.21f,hub+Offset(radius*.1f,0f))
        }
    }

    private fun DrawScope.bodywork() {
        drawPath(chassis,ink)
        drawOval(tire,Offset(308f,273f),Size(55f,39f))
        drawPath(valance,ink)
        drawPath(valance,rimLight,alpha=.7f,style=Stroke(1.4f))
        wheel(Offset(76f,261f),29f,12f)
        wheel(Offset(145f,282f),35f,23f)
        drawPath(skin,cream)
        drawPath(skin,cream,style=Stroke(.8f,join=StrokeJoin.Round))
        drawPath(rearGlass,ink)
        drawLine(ink,Offset(93f,211f),Offset(114f,186f),1.2f)
        drawPath(windshield,ink)
        drawPath(archLines,trim,style=Stroke(1.6f))
        drawPath(pinstripe,ink)
        drawLine(ink,Offset(62.5f,233f),Offset(66f,234f),4f)
        drawLine(ink,Offset(155f,255f),Offset(180f,261f),4f)
        drawPath(hoodSeams,trim,style=Stroke(1.25f))
        drawPath(grille,ink)
        drawPath(bumper,ink)
        drawLine(rimLight,Offset(217f,267f),Offset(231f,267f),1.2f)
        drawLine(rimLight,Offset(352f,264f),Offset(361f,264f),1.2f)
        for (i in 0..3) {
            val p = Offset(248f,243f+3f*i)
            drawLine(trim,p,p+Offset(22f,0f),1.4f)
        }
        drawPath(badge,rimLight,style=Stroke(1.2f))
        for (x in listOf(196f,222f,328f,351f)) {
            drawRoundRect(cream,Offset(x,if (x<300f) 241f else 239f),
                Size(if (x<300f) 22f else 20f,13f),CornerRadius(1.2f))
        }
        clipPath(skin) {
            drawImage(source,Offset.Zero,alpha=.12f)
            drawPath(grain,ink,alpha=.25f,style=Stroke(.85f))
        }
        closedDoor()
    }

    private val mirror = polygon(108,229, 106,224, 108,216, 123,212, 119,221, 112,223, 112,228, 119,230)
    private val shell = polygon(116,182, 145,182, 122,231, 119,244, 120,270,
        96,265, 89,236, 92,217)
    private val window = polygon(118,184, 140,183, 119,230, 93,226, 95,217)

    private fun DrawScope.closedDoor() {
        drawPath(shell, cream)
        clipPath(shell) {
            drawImage(source, IntOffset(316,32), IntSize(36,36),
                IntOffset(86,225), IntSize(42,46))
            drawLine(ink, Offset(87f,237.5f), Offset(122f,246.5f), 4f)
            drawLine(ink, Offset(94f,232f), Offset(101f,234f), 2f)
        }
        clipPath(window) {
            drawImage(source, IntOffset(152,186), IntSize(68,27),
                IntOffset(92,182), IntSize(50,50))
        }
        drawPath(window, ink, style = Stroke(1.6f))
        drawLine(ink, Offset(93f,226f), Offset(119f,231f), 1.2f)
        drawPath(shell, ink, style = Stroke(.85f, join = StrokeJoin.Round))
        drawPath(mirror,cream)
        drawPath(mirror,ink,style=Stroke(.95f,join=StrokeJoin.Round))
    }

    private fun DrawScope.car(charge: Float, reflection: Float) {
        scale(1f,.105f,Offset(215f,309f)) {
            glow(215f,309f,187f,Color.Black,1f)
        }
        bodywork()
        clipPath(windshield) {
            val x = 390f - 300f*reflection
            drawLine(cyan,Offset(x,180f),Offset(x-40f,220f),25f,alpha=.17f)
            drawLine(cream,Offset(x+20f,180f),Offset(x-20f,220f),5f,alpha=.23f)
        }
        for (x in listOf(218f,353f)) {
            val lamp = Offset(x,247f)
            glow(x,lamp.y,34f+22f*charge,cream,.32f+.55f*charge)
            scale(1f,.09f,lamp) { glow(x,lamp.y,62f+38f*charge,cream,.5f+.5f*charge) }
        }
        scale(1f,.11f,Offset(232f,303f)) { glow(232f,303f,162f,cyan,.25f+.65f*charge) }
    }

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase % 1f
        fun ease(start: Float, duration: Float) = ramp((t-start)/duration)
        val rush = ease(.18f,.29f) * (1f-ease(.56f,.29f))
        val jump = ease(.426f,.045f) * (1f-ease(.471f,.058f))
        val arrival = ease(.57f,.11f) * (1f-ease(.68f,.10f))
        // Integer turns and road cycles at t=1 keep position and velocity continuous.
        val travel = t + 4f*ease(.18f,.67f)
        val spin = .035f*t + .965f*ease(.32f,.46f)
        timepiece(t,spin,rush)
        road(travel,rush)
        val launch = ((t-.29f)/.21f).coerceIn(0f,1f)
        val returning = t >= .5f
        val zoom = if (returning) .94f*ease(.51f,.43f)
            else .94f - .065f*ease(.10f,.21f) + launch.pow(4)*.85f + 5.4f*launch.pow(12)
        val heat = ease(.32f,.18f)*(1f-ease(.57f,.20f))
        fire(travel,heat,if (returning) 2f else min(zoom,2f))
        if (arrival > 0f) glow(entry.x,entry.y,145f,cyan,arrival)
        if (zoom > .001f && zoom < 3f) {
            scale(zoom,zoom,vanishing) {
                car(rush,if (returning) ease(.76f,.16f) else ease(.06f,.22f))
            }
        }
        if (jump > 0f) {
            val center = Offset(290f,264f)
            glow(center.x,center.y,322f,cyan,.8f*jump)
            glow(center.x,center.y,215f,Color.White,jump)
            scale(1f,.12f,center) { glow(center.x,center.y,340f,cream,jump) }
        }
        if (arrival > 0f) glow(entry.x,entry.y,70f,cream,arrival)
    }
}

