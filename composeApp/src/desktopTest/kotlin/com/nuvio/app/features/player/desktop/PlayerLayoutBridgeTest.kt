package com.nuvio.app.features.player.desktop

import com.nuvio.app.features.player.PlayerControlsState
import kotlinx.serialization.json.*
import kotlin.test.*

class PlayerLayoutBridgeTest {
    @Test fun desktopControlsReachThePlayerAsValidJson() {
        for (tv in listOf(true, false)) {
            val state = PlayerControlsState(
                tvLayout = tv, reduceMotion = !tv, localeTag = "pt-BR", playStationHints = tv,
                title = "Sessão \"especial\"", seekStepSeconds = 15,
            )
            val payload = Json.parseToJsonElement(state.toControlsJson(isFullscreen = tv) {}).jsonObject
            assertEquals(tv, payload.getValue("tvLayout").jsonPrimitive.boolean)
            assertEquals(!tv, payload.getValue("reduceMotion").jsonPrimitive.boolean)
            assertEquals(tv, payload.getValue("playStationHints").jsonPrimitive.boolean)
            assertEquals("pt-BR", payload.getValue("localeTag").jsonPrimitive.content)
            assertEquals(state.title, payload.getValue("title").jsonPrimitive.content)
            assertEquals(15, payload.getValue("seekStepSeconds").jsonPrimitive.int)
        }
    }
}
