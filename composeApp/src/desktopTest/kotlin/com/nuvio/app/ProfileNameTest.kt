package com.nuvio.app

import kotlinx.serialization.json.*
import kotlin.test.*

class ProfileNameTest {
    @Test fun styledNameKeepsAvatarAndEmoji() {
        val prefs = buildJsonObject { put("avatar", "saved"); put("name", "Original") }
        val original = ProfileDraft.read(prefs)
        val name = "Ana Júlia ✨ • 👩🏽‍💻 & ★"
        for (style in ProfileLetterStyle.entries) {
            val styled = style.applyTo(name)
            val result = original.copy(displayName = styled).update(prefs, original)
            assertEquals("saved", result.str("avatar"))
            assertEquals(styled, ProfileDraft.read(result).displayName)
            assertEquals(name, ProfileLetterStyle.Plain.applyTo(styled))
        }
        assertEquals("𝗔𝗻𝗮", ProfileLetterStyle.Bold.applyTo("Ana"))
        assertEquals("Ana", profileNameInput("x".repeat(119) + "💜", "Ana"))
    }
}
