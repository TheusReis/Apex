package com.apex.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection

// Keep the neck and the blade of the scapula. Replace the duplicated vertebrae
// and the disconnected bones below the shoulder in both views of the print.
private val chest = polygon(
    63,226, 70,222, 92,221, 124,188, 139,174, 159,180, 156,211, 195,281, 195,400,
    28,400, 58,339, 51,288, 73,248, 81,244, 69,234
)
private val forelimb = Path().apply {
    // Scapula and coracoid, above the head of the humerus.
    moveTo(55f,226f)
    cubicTo(80f,237f, 96f,257f, 114f,255f)
    cubicTo(130f,253f, 135f,269f, 128f,280f)
    lineTo(119f,287f)
    cubicTo(118f,274f, 107f,269f, 97f,273f)
    cubicTo(93f,259f, 78f,249f, 57f,236f)
    close()
    // Upper arm sweeps back to the elbow.
    moveTo(98f,276f)
    cubicTo(106f,271f, 118f,276f, 114f,287f)
    cubicTo(111f,295f, 100f,295f, 93f,310f)
    cubicTo(89f,317f, 98f,326f, 82f,328f)
    cubicTo(71f,329f, 69f,317f, 78f,313f)
    cubicTo(91f,304f, 96f,288f, 94f,283f)
    close()
    // Radius and ulna turn forward toward the wrist.
    moveTo(95f,319f)
    cubicTo(108f,321f, 118f,326f, 132f,321f)
    lineTo(134f,328f)
    cubicTo(124f,327f, 110f,329f, 95f,325f)
    close()
    moveTo(78f,330f)
    cubicTo(96f,326f, 113f,336f, 133f,330f)
    lineTo(134f,337f)
    cubicTo(114f,335f, 85f,343f, 78f,330f)
    close()
    // Two digits with recurved claws.
    moveTo(136f,322f)
    lineTo(151f,318f)
    lineTo(155f,325f)
    lineTo(137f,329f)
    close()
    moveTo(154f,318f)
    cubicTo(170f,317f, 176f,326f, 175f,337f)
    cubicTo(170f,329f, 164f,325f, 157f,325f)
    close()
    moveTo(137f,331f)
    lineTo(155f,333f)
    lineTo(153f,340f)
    lineTo(136f,337f)
    close()
    moveTo(158f,333f)
    cubicTo(170f,337f, 169f,350f, 165f,356f)
    cubicTo(165f,348f, 160f,343f, 155f,340f)
    close()
}
private val frontRibs = Path().apply {
    moveTo(79f,249f)
    cubicTo(57f,265f, 42f,309f, 62f,338f)
    cubicTo(54f,304f, 65f,271f, 86f,253f)
    close()
    moveTo(96f,263f)
    cubicTo(75f,272f, 70f,294f, 74f,311f)
    cubicTo(77f,289f, 84f,279f, 100f,269f)
    close()
}
private val etching = Path().apply {
    moveTo(78f,254f)
    cubicTo(60f,271f, 51f,309f, 59f,327f)
    moveTo(95f,267f)
    cubicTo(80f,279f, 76f,292f, 75f,302f)
    moveTo(66f,234f)
    quadraticTo(76f,237f, 88f,249f)
    moveTo(92f,253f)
    quadraticTo(105f,266f, 114f,259f)
    moveTo(98f,262f)
    lineTo(106f,265f)
    moveTo(124f,267f)
    quadraticTo(129f,272f, 124f,276f)
    moveTo(93f,307f)
    lineTo(89f,314f)
    moveTo(96f,331f)
    lineTo(106f,333f)
    moveTo(113f,269f)
    cubicTo(122f,270f, 124f,277f, 122f,281f)
    moveTo(99f,281f)
    cubicTo(105f,275f, 111f,282f, 110f,285f)
    moveTo(102f,288f)
    lineTo(87f,312f)
    moveTo(79f,319f)
    lineTo(86f,316f)
    moveTo(109f,286f)
    cubicTo(104f,292f, 100f,290f, 96f,299f)
    moveTo(79f,322f)
    quadraticTo(87f,326f, 89f,319f)
    moveTo(99f,324f)
    quadraticTo(110f,327f, 121f,326f)
    moveTo(84f,333f)
    cubicTo(99f,337f, 113f,333f, 121f,335f)
    moveTo(145f,322f)
    lineTo(150f,321f)
    moveTo(159f,336f)
    quadraticTo(164f,338f, 165f,344f)
}

// Composite once at the print's resolution so the edge softness matches the atlas.
internal fun fossilPrint(sheet: ImageBitmap, origin: IntOffset, crop: Int): ImageBitmap {
    fun pixel(value: Int) = value * crop / 400
    // Sample only ivory ink from the lower jaw, avoiding teeth and background.
    val sample = ImageBitmap(22, 16)
    Canvas(sample).drawImageRect(sheet, origin + IntOffset(pixel(196), pixel(167)),
        IntSize(pixel(22), pixel(16)), IntOffset.Zero, IntSize(22,16), Paint())
    val ivory = ShaderBrush(ImageShader(sample, TileMode.Mirror, TileMode.Mirror))
    val print = ImageBitmap(400,400)
    val canvas = Canvas(print)
    canvas.drawImageRect(sheet, origin, IntSize(crop,crop), IntOffset.Zero, IntSize(400,400), Paint())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(400f,400f)) {
        restoreFossilChest(sheet, origin, crop, ivory)
    }
    return print
}

private fun DrawScope.restoreFossilChest(sheet: ImageBitmap, origin: IntOffset, crop: Int, ivory: Brush) {
    fun pixel(value: Int) = value * crop / 400
    val charcoal = Color(0xff201d1e)
    clipPath(chest) {
        drawPath(chest, charcoal)
        for (row in 0..1) {
            drawImage(sheet, origin + IntOffset(pixel(205),pixel(270)),
                IntSize(pixel(174),pixel(118)), IntOffset(25, 166 + row * 118), IntSize(174, 118))
        }
    }
    drawPath(frontRibs, ivory)
    drawPath(forelimb, ivory)
    drawCircle(charcoal, 2.3f, Offset(119f, 264f))
    drawPath(etching, charcoal, alpha = .58f, style = Stroke(1.2f, cap = StrokeCap.Round))
}

internal class FossilMotion(source: ImageBitmap) : LivingScene {
    private val print = fossilPrint(source, IntOffset.Zero, 400)
    private val hinge = Offset(143f, 132f)
    private val mandible = polygon(
        133,121, 145,120, 155,127, 173,130, 185,135, 200,145,
        205,144, 213,127, 235,125, 236,132, 228,145, 229,160,
        243,181, 255,180, 267,189, 276,194, 298,202, 313,211,
        330,224, 328,250, 313,264, 289,264, 239,229, 215,217,
        179,210, 166,196, 151,174, 147,151, 133,137
    )
    // Separate the cream ink from the charcoal grain, including the gaps between teeth.
    private val bone = source.pigment(2.4f, 0f, 0f, -145f)
    private val clearance = polygon(125,115, 146,117, 159,125, 193,126, 238,124, 336,174, 360,295, 125,295)
    private val paperSize = IntSize(200, 128)

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        val t = phase % 1f
        fun stroke(start: Float, duration: Float) = ramp((t - start) / duration)
        // Draw back slowly, snap twice and settle with a smaller rebound.
        val angle = 4f * stroke(.02f, .16f) - 18f * stroke(.18f, .044f) +
            16f * stroke(.224f, .105f) - 14f * stroke(.35f, .035f) +
            12f * stroke(.385f, .15f) + 5f * stroke(.56f, .17f) -
            19f * stroke(.73f, .052f) + 15f * stroke(.782f, .128f) -
            stroke(.91f, .09f)
        drawImage(print, Offset.Zero)
        clipPath(mandible) {
            // Sample unprinted stock below the chin to fill the exposed area.
            drawImage(print, IntOffset(197, 268), paperSize, IntOffset(132, 119), IntSize(200, 148))
        }
        clipPath(clearance) {
            rotate(angle, hinge) {
                clipPath(mandible) { drawImage(bone, Offset.Zero) }
            }
        }
    }
}

