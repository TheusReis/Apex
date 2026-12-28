package com.nuvio.app.features.cinema

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.sin

internal class ElevatorMotion(private val source: ImageBitmap) : LivingScene {
    private val gold = Color(0xFFFFDC8B)
    private val light = Color(0xFFFFFADE)
    private val ember = Color(0xFFFF694B)
    private val shaft = Brush.horizontalGradient(
        listOf(Color(0xFF140E22), Color(0xFF422039), Color(0xFF140E22)), 122f, 280f
    )

    override fun paint(scope: DrawScope, phase: Float) = with(scope) {
        drawImage(source)
        // The two calls lead in opposite directions.
        val cycle = (phase % 1f) * 2f
        val up = cycle < 1f
        val t = cycle % 1f
        val tint = if (up) gold else ember
        val button = if (up) 215f else 234f
        val call = ramp(t / .07f) * ramp((.88f - t) / .12f)
        glow(353f, button, 17f, tint, call)
        glow(353f, button, 6f, light, call)
        val open = ramp((t - .14f) / .25f) * ramp((.87f - t) / .25f)
        val travel = 78f * open
        val left = 201f - travel
        val right = 201f + travel
        if (travel > 0f) {
            // Leave the arch and both jambs fixed. Only the central gap exposes the shaft.
            clipRect(left, 60f, right, 400f) {
                drawRect(shaft, size = androidx.compose.ui.geometry.Size(400f, 400f))
                glow(201f, if (up) 89f else 370f, 240f, tint, .86f)
                for (i in 0 until 36) {
                    val age = (i * .618f + t * (1.1f + i % 4 * .18f)) % 1f
                    val x = 134f + (i * 53 % 135) + 7f * sin(tau * age + i)
                    val y = 60f + 340f * (if (up) 1f - age else age)
                    val strength = sin(tau * .5f * age).coerceIn(0f, 1f)
                    glow(x, y, 8f, tint, strength * .62f)
                    drawCircle(light, .7f + i % 3 * .4f, Offset(x, y), alpha = strength)
                }
            }
            clipRect(91f, 60f, left, 400f) {
                translate(-travel, 0f) { drawImage(source) }
            }
            clipRect(right, 60f, 311f, 400f) {
                translate(travel, 0f) { drawImage(source) }
            }
            glow(201f, 48f, 54f, tint, open * .7f)
        }
        val lamp = .12f + .35f * call + .09f * wave(phase * tau * 9f)
        glow(36f, 81f, 44f, gold, lamp)
        glow(365f, 81f, 44f, gold, lamp)
    }
}
