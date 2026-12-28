package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*
import kotlin.random.Random

internal class SabersMotion(private val source: ImageBitmap) : LivingScene {
    private val left = polygon(126,258,131,253,155,274,151,279,147,277,145,280,
        147,283,137,294,133,292,130,295,131,299,111,321,108,320,106,323,
        109,326,75,365,71,364,69,367,71,369,65,375,44,357,50,350,53,351,
        55,348,52,345,86,305,90,307,93,303,92,301,111,280,114,281,116,278,
        115,275,124,264,128,266,130,262)
    private val right = polygon(247,274,271,253,276,258,272,262,275,265,278,264,
        288,275,286,278,289,281,291,280,310,301,308,304,311,307,315,304,
        350,344,347,348,350,351,353,349,359,356,338,374,331,367,333,364,
        330,361,328,363,293,325,296,322,293,318,291,319,272,297,273,294,
        270,291,266,293,257,282,258,279,255,277,251,279)
    private val cream = Color(0xFFFFF0D5)
    private val red = Color(0xFFFF343B)
    private val blue = Color(0xFF28A7FF)
    private val sky = ImageBitmap(400,400).also { bitmap ->
        val canvas = Canvas(bitmap)
        val ink = Paint()
        val random = Random(742)
        canvas.drawRect(0f,0f,400f,400f,ink.apply { color = Color(0xFF111933) })
        repeat(32000) {
            ink.color = if (random.nextBoolean()) Color(0x222F5793) else Color(0x30020719)
            canvas.drawCircle(Offset(random.nextFloat()*400, random.nextFloat()*400),
                .4f + random.nextFloat()*1.25f, ink)
        }
        repeat(130) {
            ink.color = cream.copy(alpha = .28f + random.nextFloat()*.69f)
            canvas.drawCircle(Offset(random.nextFloat()*400, random.nextFloat()*400),
                .45f + random.nextFloat()*1.6f, ink)
        }
    }
    private val stars = listOf(Offset(48f,153f), Offset(215f,40f), Offset(346f,182f), Offset(182f,357f))
    private val strikes = floatArrayOf(2.45f, 5.35f, 7.7f)
    private val widths = floatArrayOf(76f,56f,40f,32f,25f,21f,13f)
    private val opacity = floatArrayOf(.035f,.07f,.13f,.23f,.48f,.96f,1f)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = (phase % 1f)*12f
        drawImage(sky, Offset.Zero)
        stars.forEachIndexed { i, p ->
            val shine = wave(t*tau/4 + i*2)
            glow(p.x,p.y,24f,cream,.16f*shine)
            scale(.81f+.19f*shine,.81f+.19f*shine,p) {
                clipRect(p.x-17,p.y-21,p.x+17,p.y+21) { drawImage(source, Offset.Zero) }
            }
        }
        fun swing(side: Int): Float {
        var angle = 7f + 3f*sin(t*tau/3)
        strikes.forEachIndexed { i, hit ->
            val delay = if ((i % 2 == 0) == (side < 0)) .19f else 0f
            val dt = t-hit
            val hold = if (i == 2) 2.35f else .98f
            val engaged = ramp((dt+.42f-delay)/(.42f-delay))*(1-ramp((dt-hold-delay)/.56f))
            angle += engaged*(41.6f-angle+3f*sin(dt*9)*exp(-dt.coerceAtLeast(0f)*3))
        }
        return angle
        }
        fun saber(side: Int, mask: Path, hue: Color, start: Float) {
            val angle = swing(side)
            val radians = angle*tau/360
            val base = Offset(201f-side*57f,262f)
            val power = ramp((t-start)/.57f)*(1-ramp((t-10.65f-start*.6f)/.59f))
            val tip = base + Offset(side*sin(radians),-cos(radians))*(299f*power)
            if (power > 0f) {
                for (i in widths.indices) {
                    drawLine(if (i == widths.lastIndex) cream else hue,base,tip,
                        widths[i]*min(1f,power*8),StrokeCap.Round,alpha=opacity[i])
                }
                glow(tip.x,tip.y,33f,hue,power*(1-power)*2)
            }
            rotate(side*(angle-41.6f),base) {
                clipPath(mask) { drawImage(source,Offset.Zero) }
            }
            glow(base.x,base.y,21f,hue,.36f*power)
        }
        saber(-1,right,blue,.26f)
        saber(1,left,red,.98f)
        val angle = min(swing(1), swing(-1))
        if (angle > 11f) {
            val slope = tan(swing(1)*tau/360)
            val rise = 114f/(slope + tan(swing(-1)*tau/360))
            val contact = Offset(144f + slope*rise,262f-rise)
            val lock = ramp((angle-11f)/8f)
            glow(contact.x,contact.y,49f,cream,lock*(.5f+.24f*wave(t*39)))
            glow(contact.x,contact.y,16f,Color.White,lock)
        }
        for (hit in strikes) {
            val dt = t-hit
            if (dt !in 0f.. .86f) continue
            val flash = exp(-dt*10)
            glow(201f,198f,117f,cream,flash)
            scale(1f,.055f,Offset(201f,198f)) { glow(201f,198f,187f,Color.White,flash) }
            repeat(34) { i ->
                val a = i*2.4f
                val velocity = Offset(cos(a),sin(a))*(75f+i*8f)
                val p = Offset(201f,198f)+velocity*dt+Offset(0f,170f*dt*dt)
                drawLine(cream,p,p-(velocity+Offset(0f,340f*dt))*.037f,
                    1.6f,StrokeCap.Round,alpha=1-ramp(dt/(.44f+i*.012f)))
            }
        }
    }
}
