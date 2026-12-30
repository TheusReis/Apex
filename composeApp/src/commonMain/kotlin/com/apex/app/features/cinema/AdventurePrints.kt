package com.apex.app.features.cinema

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

internal class OrigamiNeonMotion : EngravedScene(422837) {
    private val rose = Color(0xffff5072)
    private val cyan = Color(0xff77e9ec)
    private val folds = listOf(
        polygon(138,204, 88,166, 43,235, 94,209, 58,265) to cyan,
        polygon(107,194, 174,214, 122,313, 91,312) to paper,
        polygon(107,194, 122,313, 91,312) to rose,
        polygon(105,191, 230,174, 221,247, 144,250) to paper,
        polygon(105,191, 222,246, 227,185) to cyan,
        polygon(200,226, 235,214, 267,315, 245,310) to rose,
        polygon(183,234, 225,227, 196,320, 163,320) to paper,
        polygon(176,221, 215,113, 254,141, 233,233) to cyan,
        polygon(209,116, 195,73, 243,108) to rose,
        polygon(172,214, 209,116, 244,110) to paper,
        polygon(252,124, 329,48, 274,143) to paper,
        polygon(222,131, 250,98, 321,166, 303,182) to paper,
        polygon(222,131, 304,182, 268,142) to rose
    )
    override fun DrawScope.illustrate(t: Float) {
        val a = tau*t
        drawRect(Brush.verticalGradient(listOf(ink,Color(0xff843678),rose),endY=280f),size=field)
        drawCircle(Color(0xffff8257),103f,Offset(200f,168f))
        repeat(16) { i ->
            val x = i*26f
            val y = 74f+i*67%171
            box(x,y,25f,300f,ink)
            line(x+7,y-19,x+7,y,ink,3f)
            repeat(10) { j ->
                box(x+5,y+8+j*13,14f,4f,if ((i+j)%3==0) rose else cyan.copy(.35f))
            }
        }
        box(0f,305f,400f,95f,ink)
        line(0f,306f,400f,306f,cyan,3f)
        repeat(11) { i ->
            val x = 68f+i*25+7*sin(a*2+i)
            line(x,328f+i%4*11,x+36,328f+i%4*11,if (i%2==0) rose else cyan,3f)
        }
        repeat(84) { i ->
            val y = (i*97+t*1212)%404-22
            val x = i*71%440-y*.13f
            line(x,y,x-3,y+20,cyan.copy(.48f),1.6f)
        }
        for ((shape, color) in folds) print(shape,color,ink,3f)
        val x = 198f+156*sin(a*2)
        for ((shape, _) in folds) clipPath(shape) {
            line(x,74f,x-77,330f,Color.White.copy(.5f),14f)
        }
    }
}

internal class ScarabMotion : EngravedScene(1733) {
    private val teal = Color(0xff138989)
    private val gold = Color(0xfff6b944)
    private val feather = polygon(191,200, 34,115, 55,162, 182,223)
    private val shell = Path().apply {
        moveTo(197f,204f)
        quadraticTo(172f,182f,146f,192f)
        cubicTo(125f,251f,159f,298f,197f,302f)
        close()
    }
    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        drawRect(Brush.verticalGradient(listOf(ink,Color(0xff8e4021),gold)),size=field)
        val sun = Offset(200f,95f+6*cos(a*2))
        drawCircle(gold,41f,sun)
        drawCircle(paper,34f,sun,style=Stroke(2f))
        repeat(22) { i ->
            rotate(i*360f/22+7*sin(a),sun) {
                line(200f,sun.y+48,200f,sun.y+64,paper,2f)
            }
        }
        drawPath(polygon(0,372, 104,232, 202,373, 279,256, 400,380, 400,400, 0,400),ink)
        drawPath(polygon(104,232, 96,346, 0,372),gold)
        drawPath(polygon(279,256, 272,355, 202,373),paper)
        repeat(18) { i ->
            val x = (i*113+t*540)%540-120
            val y = 315f+i*37%80
            line(x,y,x+64,y,gold,2f)
        }
        for (s in listOf(-1f,1f)) scale(s,1f,Offset(200f,200f)) {
            rotate(7*sin(a*4),Offset(178f,202f)) {
                repeat(5) { i ->
                    rotate(-i*14f,Offset(180f,202f)) {
                        print(feather,if (i%2==0) teal else Color(0xff14516a),ink,4f)
                        line(49f,132f,160f,193f,gold,4f)
                    }
                }
            }
            line(177f,170f,144f,127f,ink,12f)
            line(144f,127f,161f,96f,ink,12f)
            line(144f,127f,161f,96f,gold,4f)
            line(177f,170f,144f,127f,gold,4f)
        }
        oval(200f,177f,50f,40f,ink)
        oval(200f,177f,41f,32f,gold)
        oval(200f,174f,31f,23f,teal)
        for (s in listOf(-1f,1f)) scale(s,1f,Offset(200f,200f)) {
            print(shell,ink,gold,5f)
            clipPath(shell) {
                repeat(6) { i -> line(134f,187f+i*15,192f,222f+i*15,teal,7f) }
            }
        }
    }
}

internal class CasinoVaultMotion : EngravedScene(304) {
    private val red = Color(0xffd53434)
    private val mint = Color(0xff6dd4af)
    private val hub = Offset(197f,185f)
    private val spade = Path().apply {
        moveTo(0f,-28f)
        cubicTo(-11f,-13f,-37f,1f,-20f,15f)
        quadraticTo(-12f,22f,-3f,9f)
        lineTo(-10f,26f)
        lineTo(10f,26f)
        lineTo(3f,9f)
        quadraticTo(12f,22f,20f,15f)
        cubicTo(37f,1f,11f,-13f,0f,-28f)
    }
    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        drawRect(Color(0xff09433c),size=field)
        repeat(20) { i ->
            rotate(i*18f,hub) { line(197f,-36f,197f,185f,ink.copy(.33f),15f) }
        }
        drawCircle(ink,149f,hub)
        for ((r,c) in listOf(139f to paper,125f to mint,86f to mint,71f to paper)) {
            drawCircle(c,r,hub,style=Stroke(4f))
        }
        rotate(90*sin(a*2)+24*sin(a*4),hub) {
            repeat(60) { i ->
                rotate(i*6f,hub) {
                    line(197f,69f,197f,if (i%5==0) 93f else 78f,paper,if (i%5==0) 6f else 2f)
                }
            }
            repeat(3) { i ->
                rotate(i*120f,hub) {
                    line(197f,185f,197f,123f,mint,14f)
                    drawCircle(paper,12f,Offset(197f,123f))
                }
            }
        }
        drawCircle(red,31f,hub)
        drawCircle(ink,10f,hub)
        box(192f,184f,10f,18f,ink)
        print(polygon(181,34,213,34,197,67),red,ink,3f)
        for (i in 0..1) {
            translate(112f+i*165,275f-8*sin(a*2+i)) {
                rotate(-21f+i*42+4*sin(a*2+i),Offset.Zero) {
                    box(-43f,-60f,86f,120f,ink,10f)
                    box(-39f,-56f,78f,112f,paper,7f)
                    if (i==0) drawPath(spade,ink)
                    else drawPath(polygon(0,-32,22,0,0,32,-22,0),red)
                    for (s in listOf(-1f,1f)) {
                        drawCircle(if (i==0) ink else red,5f,Offset(s*27,s*43))
                    }
                }
            }
        }
        val chip = Offset(197f,312f)
        drawCircle(ink,58f,chip)
        drawCircle(red,53f,chip)
        repeat(10) { i ->
            rotate(i*36f+t*360,chip) { box(190f,260f,14f,14f,paper) }
        }
        drawCircle(paper,33f,chip,style=Stroke(4f))
        translate(chip.x,chip.y) { scale(.75f,.75f,Offset.Zero) { drawPath(spade,ink) } }
    }
}

internal class DumplingMotion : EngravedScene(77816) {
    private val green = Color(0xff135352)
    private val bun = Path().apply {
        moveTo(0f,-55f)
        cubicTo(-12f,-39f,-62f,-39f,-62f,2f)
        cubicTo(-62f,55f,62f,55f,62f,2f)
        cubicTo(62f,-39f,12f,-39f,0f,-55f)
    }
    private fun DrawScope.bao(x: Float, y: Float) = translate(x,y) {
        print(bun,paper,ink,5f)
        drawArc(Color(0xffdf9451),10f,156f,false,Offset(-52f,-21f),Size(104f,51f),style=Stroke(8f))
        for (i in -2..2) line(i*5f,-36f,i*14f,-17f,Color(0xffae602d),3f)
    }

    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        drawRect(Color(0xff85b775),size=field)
        drawCircle(Color(0xffffc459),143f,Offset(200f,166f))
        for (s in listOf(-1f,1f)) scale(s,1f,Offset(200f,200f)) {
            rotate(-13f+2*sin(a),Offset(89f,300f)) {
                line(89f,0f,89f,338f,green,21f)
                repeat(4) { i ->
                    val y = 45f+i*72f
                    line(77f,y,101f,y,ink,6f)
                    rotate(44f,Offset(89f,y)) { oval(89f,y-35,10f,40f,green) }
                }
            }
        }
        repeat(4) { i ->
            val f = (t*4+i*.26f)%1f
            val x = 176f+i*17+7*sin(a*4+i)
            val y = 185-160*f
            val steam = Path().apply {
                moveTo(x,y)
                relativeCubicTo(21f,-22f,-18f,-25f,1f,-53f)
            }
            drawPath(steam,paper.copy(.85f*sin(f*3.1415926f)),style=Stroke(7f,cap=StrokeCap.Round))
        }
        oval(200f,261f,152f,64f,ink)
        oval(200f,260f,146f,57f,Color(0xff9f4020))
        bao(127f,241f)
        bao(266f,246f)
        val lift = 57f*(1-cos(a*3))
        bao(198f,248f-lift)
        for (i in 0..1) {
            val x = 170f+54*i
            val y = 243f-lift
            line(x,y,335f+52*i,y-156,ink,12f)
            line(x,y,335f+52*i,y-156,Color(0xffc02f24),5f)
        }
        val bowl = Path().apply {
            moveTo(51f,264f)
            quadraticTo(200f,343f,349f,264f)
            cubicTo(286f,409f,114f,409f,51f,264f)
        }
        print(bowl,Color(0xffc33120),ink,5f)
        clipPath(bowl) {
            repeat(13) { i -> drawCircle(paper,9f,Offset(68f+22*i,323f-(i-6)*(i-6)),style=Stroke(4f)) }
            oval(200f,364f,105f,14f,ink)
        }
    }
}

internal class LongshipMotion : EngravedScene(89137) {
    private val sea = Color(0xff133751)
    private val foam = Color(0xff84eedb)
    private val hull = Path().apply {
        moveTo(42f,226f)
        quadraticTo(213f,288f,360f,212f)
        lineTo(303f,306f)
        lineTo(101f,306f)
        close()
    }
    private val sail = Path().apply {
        moveTo(119f,107f)
        lineTo(278f,107f)
        quadraticTo(226f,174f,284f,225f)
        lineTo(125f,225f)
        quadraticTo(63f,181f,119f,107f)
    }
    private val wave = Path().apply {
        moveTo(-120f,0f)
        repeat(9) { relativeCubicTo(20f,-17f,40f,17f,60f,0f) }
        lineTo(420f,130f)
        lineTo(-120f,130f)
        close()
    }

    override fun DrawScope.illustrate(t: Float) {
        val a = t*tau
        drawRect(Brush.verticalGradient(listOf(ink,sea,foam),endY=268f),size=field)
        repeat(72) { i ->
            val x = i*6f
            val y = 82+36*sin(x*.018f+a)+19*cos(x*.035f-a)
            line(x,y,x-25,y-83,foam.copy(.21f+.18f*cos(x*.03f+a)),6f)
        }
        repeat(46) { i -> drawCircle(paper,1.5f,Offset(i*107%400f,i*47%199f)) }
        drawCircle(paper,37f,Offset(291f,92f))
        drawPath(polygon(0,130,66,195,95,167,214,285,333,152,368,188,400,126,400,322,0,322),sea)
        translate(6*sin(a),7*cos(a*4)) {
            rotate(4*sin(a*4),Offset(200f,284f)) {
                line(195f,64f,195f,266f,ink,11f)
                line(101f,105f,295f,105f,ink,10f)
                drawPath(polygon(195,61,136,71,195,87),Color(0xffeb4830))
                print(sail,paper,ink,5f)
                clipPath(sail) {
                    repeat(4) { i ->
                        val x = 130f+46*i
                        drawPath(Path().apply {
                            moveTo(x,108f)
                            quadraticTo(x-55,174f,x+6,225f)
                        },Color(0xffba3128),style=Stroke(23f))
                    }
                }
                print(hull,ink,paper,4f)
                line(351f,224f,342f,181f,ink,15f)
                line(342f,181f,367f,171f,ink,15f)
                for (i in 0..5) {
                    val p = Offset(104f+37*i,263f+13*sin(i*.628f))
                    drawCircle(paper,17f,p)
                    drawCircle(if (i%2==0) sea else Color(0xffad3525),14f,p)
                    drawCircle(paper,5f,p)
                }
            }
        }
        repeat(4) { i ->
            translate(60f-(t*240+i*17)%60,297f+23*i+4*cos(a*4+i)) {
                drawPath(wave,if (i%2==0) sea else ink)
                drawPath(wave,foam,style=Stroke(3f))
            }
        }
    }
}
