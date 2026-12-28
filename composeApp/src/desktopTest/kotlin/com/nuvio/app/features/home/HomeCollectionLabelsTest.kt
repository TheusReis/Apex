package com.nuvio.app.features.home

import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.collection.CollectionSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomeCollectionLabelsTest {
    @Test
    fun translatesHomeCopyWithoutChangingTheSavedCollection() {
        val original = Collection("genres", "Genres", folders = listOf(
            CollectionFolder("horror", "Horror", titleLogoUrl = "english",
                sources = listOf(CollectionSource(title = "Movies - Horror"))),
            CollectionFolder("studio", "Netflix", titleLogoUrl = "brand"),
        ))
        val translated = original.portugueseHomeLabels()
        val hero = translated.folders.first().tvCollectionHero(translated)
        assertEquals(listOf("Gêneros", "Terror"), hero.genres)
        assertEquals("Filmes - Terror", hero.description)
        assertNull(hero.logo)
        assertEquals(original.folders.last(), translated.folders.last())
        assertEquals("Horror", original.folders.first().title)
        assertEquals("My Horror Club", portugueseCollectionLabel("My Horror Club"))
    }
}
