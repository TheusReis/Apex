package com.nuvio.app

import kotlinx.serialization.json.*
import kotlin.test.*

class AvatarCacheTest {
    private val cached = SocialProfileAvatar("r2:12345678-1234-1234-1234-123456789abc", "https://trakt.tv/old.jpg")

    @Test fun keepCustomAvatarDuringNavigation() {
        assertEquals(cached, cached.withPreferences(null))
        assertEquals(cached, cached.withPreferences(buildJsonObject { put("name", "Ana") }))
    }

    @Test fun respectNewSelectionAndExplicitReset() {
        assertEquals("new", cached.withPreferences(buildJsonObject { put("avatar", "new") }).catalogId)
        assertEquals("", cached.withPreferences(buildJsonObject { put("avatar", "") }).catalogId)
    }
}
