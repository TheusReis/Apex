package com.nuvio.app.features.trakt

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PortugueseCommentsTest {
    @Test fun recognizesPortugueseReactions() {
        assertTrue(looksPortugueseComment("Adorei!"))
        assertTrue(looksPortugueseComment("Não achei o final tão ruim."))
        assertTrue(looksPortugueseComment("Que episódio incrível!"))
    }

    @Test fun skipsOtherLanguagesAndAmbiguousReplies() {
        assertFalse(looksPortugueseComment("Not the best episode of this season."))
        assertFalse(looksPortugueseComment("Muy buen episodio, me encantó."))
        assertFalse(looksPortugueseComment("Black Mirror"))
        assertFalse(looksPortugueseComment("👏👏"))
    }
}
