package com.nuvio.app.features.home

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal object HomeCatalogParser {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    fun parseCatalog(
        payload: String,
        maxItems: Int? = null,
    ): List<MetaPreview> {
        return parseCatalogResponse(
            payload = payload,
            maxItems = maxItems,
        ).items
    }

    fun parseCatalogResponse(
        payload: String,
        maxItems: Int? = null,
    ): ParsedCatalogResponse {
        val root = json.parseToJsonElement(payload).jsonObject
        val metas = root.array("metas")
        val parsedItems = buildList {
            val seenKeys = mutableSetOf<String>()
            for (element in metas) {
                if (maxItems != null && size >= maxItems) break

                val meta = element as? JsonObject ?: continue
                val id = meta.string("id")
                val type = meta.string("type")
                val name = meta.string("name")

                if (id.isNullOrBlank() || type.isNullOrBlank() || name.isNullOrBlank()) {
                    continue
                }

                val landscapePoster = meta.string("landscapePoster")?.takeIf { it.isNotBlank() }
                val item = MetaPreview(
                    id = id,
                    type = type,
                    name = name,
                    originalTitle = listOf("originalTitle", "originalName", "original_title", "original_name")
                        .firstNotNullOfOrNull { meta.string(it)?.takeIf(String::isNotBlank) },
                    popularity = meta.string("popularity")?.toDoubleOrNull()?.takeIf { it.isFinite() },
                    voteCount = meta.string("voteCount")?.toIntOrNull() ?: meta.string("vote_count")?.toIntOrNull(),
                    poster = meta.string("poster"),
                    banner = meta.string("banner") ?: meta.string("background") ?: landscapePoster,
                    logo = meta.string("logo"),
                    posterShape = meta.string("posterShape").toPosterShape(),
                    description = meta.string("description"),
                    releaseInfo = meta.string("releaseInfo") ?: meta.string("year"),
                    rawReleaseDate = meta.string("released"),
                    imdbRating = meta.string("imdbRating"),
                    catalogRating = (meta.string("vote_average") ?: meta.string("rating"))?.toDoubleOrNull(),
                    genres = meta.array("genres").mapNotNull { genre ->
                        genre.jsonPrimitive.contentOrNull?.takeIf { it.isNotBlank() }
                    },
                    landscapePoster = landscapePoster,
                    runtime = meta.string("runtime")?.trim()?.takeIf { it.isNotBlank() },
                    previewCast = meta.previewCast(),
                    previewAwards = meta.string("awards"),
                    ageRating = meta.string("ageRating"),
                    status = meta.string("status")?.trim()?.takeIf { it.isNotBlank() },
                )
                if (seenKeys.add(item.stableKey())) {
                    add(item)
                }
            }
        }
        return ParsedCatalogResponse(
            items = parsedItems,
            rawItemCount = metas.size,
        )
    }

    private fun JsonObject.previewCast(): List<String> {
        val extras = (this["app_extras"] as? JsonObject)?.array("cast").orEmpty()
        val names = (array("cast") + extras).mapNotNull {
            (it as? JsonObject)?.string("name") ?: (it as? JsonPrimitive)?.contentOrNull
        }
        return names.ifEmpty { string("cast")?.split(',').orEmpty() }
            .map(String::trim).filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(3)
    }

    private fun JsonObject.string(name: String): String? =
        (this[name] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.array(name: String): JsonArray =
        this[name] as? JsonArray ?: JsonArray(emptyList())

    private fun String?.toPosterShape(): PosterShape =
        when (this?.lowercase()) {
            "square" -> PosterShape.Square
            "landscape" -> PosterShape.Landscape
            else -> PosterShape.Poster
        }
}

data class ParsedCatalogResponse(
    val items: List<MetaPreview>,
    val rawItemCount: Int,
)
