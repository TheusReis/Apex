package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.sin
import kotlin.random.Random

internal class FractureMotion : LivingScene {
    private val surface = PrintSurface()
    private val ink = Color(0xff050714)
    private val ice = Color(0xff69fbff)
    private val ruby = Color(0xffff2666)
    private val hit = Offset(238f, 177f)
    private val ring = listOf(
        Offset(200f,136f), Offset(239f,112f), Offset(252f,157f),
        Offset(309f,147f), Offset(280f,182f), Offset(296f,222f),
        Offset(246f,211f), Offset(207f,252f), Offset(210f,194f),
        Offset(149f,177f), Offset(212f,167f)
    )
    private val rim = listOf(
        Offset(42f,-10f), Offset(246f,-10f), Offset(356f,-10f),
        Offset(410f,91f), Offset(410f,206f), Offset(410f,338f),
        Offset(298f,410f), Offset(106f,410f), Offset(-10f,328f),
        Offset(-10f,176f), Offset(-10f,55f)
    )
    private fun shard(vertices: List<Offset>) = Path().apply {
        moveTo(vertices.first().x, vertices.first().y)
        for (i in 1 until vertices.size) lineTo(vertices[i].x, vertices[i].y)
        close()
    }
    private val panes = ring.indices.flatMap { i ->
        val j = (i + 1) % ring.size
        val corner = when (i) {
            2 -> Offset(410f,-10f)
            5 -> Offset(410f,410f)
            7 -> Offset(-10f,410f)
            10 -> Offset(-10f,-10f)
            else -> rim[i]
        }
        listOf(shard(listOf(ring[i],rim[i],corner,rim[j],ring[j])), shard(listOf(hit,ring[i],ring[j])))
    }
    private var city: ImageBitmap? = null

    private fun DrawScope.skyline() {
        val rng = Random(431)
        drawRect(Brush.verticalGradient(listOf(ink, Color(0xff162350), Color(0xffaf185e), ink),
            40f, 351f), Offset(-50f,-50f), Size(500f,500f))
        glow(156f,143f,150f,ruby,.65f)
        drawCircle(Brush.verticalGradient(listOf(Color(0xffffddaa),ruby),63f,207f),
            74f,Offset(156f,137f))
        for (n in 0..10) {
            val y = 118f + n * 9f
            val half = kotlin.math.sqrt(74f * 74f - (y-137f)*(y-137f))
            drawRect(Color(0xff802054),Offset(156f-half,y),Size(half*2,n*.52f))
        }
        for (layer in 0..2) {
            var x = -50
            while (x < 450) {
                val width = rng.nextInt(10,24) + layer*9
                val y = rng.nextInt(150,235) + layer*21 -
                    if (x < 84 || x > 275) 48 + layer*18 else 0
                val face = listOf(Color(0xff502257),Color(0xff141533),ink)[layer]
                val neon = if (rng.nextBoolean()) ice else ruby
                fun block(dx: Int, top: Int, w: Int, h: Int, tint: Color) =
                    drawRect(tint,Offset((x+dx).toFloat(),top.toFloat()),Size(w.toFloat(),h.toFloat()))
                block(0,y,width,450-y,face)
                block(4,y-7,width/2,8,face)
                if (rng.nextBoolean()) {
                    block(7,y-37,1,33,face)
                    block(7,y-38,2,2,ruby)
                }
                block(if (x<200) width-2 else 0,y,2,rng.nextInt(32,166),neon.copy(alpha=.79f))
                for (row in y+5..386 step 6) {
                    for (col in 4..width-5 step 5) {
                        if (rng.nextInt(5)<2) block(col,row,3,2,neon.copy(alpha=rng.nextFloat()*.72f))
                    }
                }
                x += width-1
            }
        }
        // Long reflections in the wet avenue converge beneath the impact.
        drawPath(polygon(189,284,220,284,412,450,-26,450),ink)
        for (i in 0..500) {
            val d = rng.nextFloat()*164f
            val x = 204f + (rng.nextFloat()-.5f)*(28f+d*2.25f)
            drawRect((if (x<204f) ruby else ice).copy(alpha=rng.nextFloat()*.68f),
                Offset(x,284f+d),Size(rng.nextFloat()*d*.18f+1f,1.6f))
        }
        for (y in -50..449 step 4)
            drawRect(ink.copy(alpha=.23f),Offset(-50f,y.toFloat()),Size(500f,1f))
        repeat(15000) {
            drawCircle(if (rng.nextBoolean()) Color(0x35ffffff) else Color(0x66000000),
                rng.nextFloat()*.9f, Offset(rng.nextFloat()*500-50,rng.nextFloat()*500-50))
        }
    }

    override fun paint(scope: DrawScope, phase: Float) = surface.render(scope) {
        val print = city ?: ImageBitmap(500,500).also {
            CanvasDrawScope().draw(this,layoutDirection,Canvas(it),Size(500f,500f)) {
                translate(50f,50f) { skyline() }
            }
            city = it
        }
        drawRect(ink)
        val t = (phase % 1f)*tau
        panes.forEachIndexed { i, pane ->
            val angle = t*(1+i%3)+i*2.37f
            val drift = if (i%2==0) 10f else 29f
            clipPath(pane) {
                drawImage(print,Offset(-50f+drift*sin(angle),-50f+drift*sin(angle+1.6f)))
                drawRect((if (i%3==0) ruby else ice).copy(alpha=.13f*wave(angle)))
                drawPath(pane,ink,style=Stroke(5f,join=StrokeJoin.Bevel))
                translate(1.4f,-1.7f) {
                    drawPath(pane,ice.copy(alpha=.38f+.61f*wave(angle)),style=Stroke(1.5f))
                }
            }
        }
        ring.forEachIndexed { i,p ->
            val end = if (i%3==0) rim[i] else hit
            val k = wave(t*2+i*1.7f)
            drawLine(Color.White.copy(alpha=k),p+(end-p)*(.8f*k),p+(end-p)*(.8f*k+.2f),1.2f)
        }
        glow(hit.x,hit.y,32f,ice,.3f+.35f*wave(t*3))
        drawPath(polygon(226,165,237,174,244,166,240,177,254,188,239,180,233,191,235,178),Color.White)
    }
}
