package com.nuvio.app

import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.details.RecentMetadata
import java.lang.management.ManagementFactory
import java.lang.ref.Reference

/** Approximate live heap after browsing synthetic series in a separate test JVM. */
internal object MetadataHeapSample {
    private fun series(i: Int) = MetaDetails("series:$i", "series", "Exemplo $i",
        videos = List(80) { n ->
            MetaVideo("$i:$n", "Episódio $n", season = 1, episode = n,
                overview = "Série $i, episódio $n. " + "Exemplo de sinopse. ".repeat(12))
        })

    private fun used(): Long {
        System.gc()
        return ManagementFactory.getMemoryMXBean().heapMemoryUsage.used
    }

    fun run() {
        repeat(100) { series(it) }
        for (bounded in listOf(false, true)) {
            val legacy = mutableMapOf<String, MetaDetails>()
            val recent = RecentMetadata<MetaDetails>(48)
            used()
            val before = used()
            repeat(500) { i ->
                val title = series(i)
                if (bounded) recent[title.id] = title else legacy[title.id] = title
            }
            val retained = used() - before
            val count = if (bounded) (0..499).count { "series:$it" in recent } else legacy.size
            println("metadata bounded=$bounded titles=$count heapDeltaBytes=$retained")
            Reference.reachabilityFence(legacy)
            Reference.reachabilityFence(recent)
        }
    }
}
