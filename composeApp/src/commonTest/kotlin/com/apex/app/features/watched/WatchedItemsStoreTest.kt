package com.apex.app.features.watched

import com.apex.app.features.tracking.TrackingProviderId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class WatchedItemsStoreTest {
    @Test
    fun `concurrent updates publish coherent item snapshots`() = runBlocking {
        val store = WatchedItemsStore()

        coroutineScope {
            repeat(4) { writer ->
                launch(Dispatchers.Default) {
                    repeat(500) { index ->
                        val key = "$writer:$index"
                        val item = WatchedItem(
                            id = key,
                            type = "movie",
                            name = key,
                            markedAtEpochMs = index.toLong(),
                        )
                        store.update { apexItems, providerItems, dirtyNuvioKeys, dirtyProviderKeys ->
                            apexItems[key] = item
                            providerItems
                                .getOrPut(TrackingProviderId.TRAKT, ::mutableMapOf)[key] = item
                            dirtyNuvioKeys += key
                            dirtyProviderKeys
                                .getOrPut(TrackingProviderId.TRAKT, ::mutableSetOf) += key
                        }
                    }
                }
            }
            repeat(4) {
                launch(Dispatchers.Default) {
                    repeat(500) {
                        store.read { apexItems, providerItems, dirtyNuvioKeys, dirtyProviderKeys ->
                            val apexKeys = apexItems.keys.toSet()
                            assertEquals(apexKeys, providerItems[TrackingProviderId.TRAKT].orEmpty().keys)
                            assertEquals(apexKeys, dirtyNuvioKeys)
                            assertEquals(apexKeys, dirtyProviderKeys[TrackingProviderId.TRAKT].orEmpty())
                        }
                    }
                }
            }
        }

        store.read { apexItems, providerItems, dirtyNuvioKeys, dirtyProviderKeys ->
            assertEquals(2_000, apexItems.size)
            assertEquals(apexItems.keys, providerItems[TrackingProviderId.TRAKT].orEmpty().keys)
            assertEquals(apexItems.keys, dirtyNuvioKeys)
            assertEquals(apexItems.keys, dirtyProviderKeys[TrackingProviderId.TRAKT])
        }
    }
}
