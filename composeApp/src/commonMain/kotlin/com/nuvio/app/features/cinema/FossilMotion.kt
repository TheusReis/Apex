package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

internal class FossilMotion(private val source: ImageBitmap) : LivingScene {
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
        drawImage(source, Offset.Zero)
        clipPath(mandible) {
            // Sample unprinted stock below the chin to fill the exposed area.
            drawImage(source, IntOffset(197, 268), paperSize, IntOffset(132, 119), IntSize(200, 148))
        }
        clipPath(clearance) {
            rotate(angle, hinge) {
                clipPath(mandible) { drawImage(bone, Offset.Zero) }
            }
        }
    }
}

