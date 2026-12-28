package com.nuvio.app.features.cinema

import androidx.compose.ui.graphics.Color

internal enum class TrophyDesign(val tint: Color) {
    Wizard(Color(0xFFFFC15A)),
    Ring(Color(0xFFFFBC52)),
    Galaxy(Color(0xFF69D9FF)),
    Knight(Color(0xFF9FBAFF)),
    Circuit(Color(0xFF57F5A3)),
    TimeMachine(Color(0xFFFF9149)),
    Coin(Color(0xFFF7CA77)),
    Compass(Color(0xFF6AE5CE)),
    Fossil(Color(0xFFFF754B)),
    Heroes(Color(0xFF7FCAFF)),
    Spider(Color(0xFFFF5678)),
    Desert(Color(0xFFFFAC5B)),
    Speed(Color(0xFF56EAFF)),
    Fedora(Color(0xFFFFBD71)),
    Sheriff(Color(0xFFFFD36A)),
    Target(Color(0xFFFF6969)),
    Dragon(Color(0xFFFF853F)),
}

internal val trophyCatalog = mapOf(
    931431 to TrophyDesign.Dragon, // Mortal Kombat reboot
    9818 to TrophyDesign.Dragon,   // Mortal Kombat original
    1241 to TrophyDesign.Wizard,        // Harry Potter
    119 to TrophyDesign.Ring,           // The Lord of the Rings
    10 to TrophyDesign.Galaxy,          // Star Wars
    263 to TrophyDesign.Knight,         // The Dark Knight
    2344 to TrophyDesign.Circuit,       // The Matrix
    264 to TrophyDesign.TimeMachine,    // Back to the Future
    404609 to TrophyDesign.Coin,        // John Wick
    295 to TrophyDesign.Compass,        // Pirates of the Caribbean
    328 to TrophyDesign.Fossil,         // Jurassic Park
    86311 to TrophyDesign.Heroes,       // The Avengers
    531241 to TrophyDesign.Spider,      // Spider-Man (MCU)
    726871 to TrophyDesign.Desert,      // Dune
    9485 to TrophyDesign.Speed,         // Fast & Furious
    84 to TrophyDesign.Fedora,          // Indiana Jones
    10194 to TrophyDesign.Sheriff,      // Toy Story
    645 to TrophyDesign.Target,         // James Bond
)

internal fun trophyTint(id: Int): Color = trophyCatalog[id]?.tint
    ?: Color.hsv(((id.toLong() * 137L) % 360L + 360L).rem(360L).toFloat(), .52f, 1f)
