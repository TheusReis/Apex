package com.nuvio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.party.ActiveParty
import com.nuvio.app.features.party.PartyMember
import com.nuvio.app.core.network.ServerConfigurationRepository
import com.nuvio.app.features.profiles.AvatarCatalogItem
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.profiles.avatarImageUrl
import com.nuvio.app.features.profiles.normalizedAvatarUrl
import com.nuvio.app.features.trakt.TraktAuthRepository
import com.nuvio.app.features.trakt.toTraktImageUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlin.coroutines.coroutineContext

@Serializable
internal data class SocialProfileAvatar(val catalogId: String = "", val traktUrl: String = "") {
    fun withPreferences(prefs: JsonObject?): SocialProfileAvatar =
        if (prefs != null && "avatar" in prefs) copy(catalogId = prefs.str("avatar")) else this

    fun photo(avatars: List<AvatarCatalogItem>): String? =
        SocialSync.photoUrl(catalogId)
            ?: externalAvatarUrl(catalogId)
            ?: avatars.firstOrNull { it.id == catalogId }?.let(::avatarImageUrl)
            ?: normalizedAvatarUrl(traktUrl)?.takeIf { it.startsWith("https://") }
}

internal fun JsonObject.traktProfileAvatarUrl(): String {
    val images = obj("images")
    return images.obj("avatar").str("full").ifBlank {
        (images["avatar"] as? JsonArray)?.firstNotNullOfOrNull {
            (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
        }.orEmpty()
    }.toTraktImageUrl().let(::normalizedAvatarUrl)?.takeIf { it.startsWith("https://") }.orEmpty()
}

private data class SocialAvatarAccount(val profileId: Int, val username: String)

internal object SocialProfileAvatars {
    private val avatars = MutableStateFlow(emptyMap<SocialAvatarAccount, SocialProfileAvatar>())

    private fun cached(account: SocialAvatarAccount): SocialProfileAvatar =
        avatars.value[account] ?: SocialSync.readAvatarCache(account.profileId, account.username)?.let {
            runCatching { Json.decodeFromString<SocialProfileAvatar>(it) }.getOrNull()
        } ?: SocialProfileAvatar()

    private fun isCurrentAccount(profileId: Int, username: String): Boolean =
        profileId == ProfileRepository.activeProfileId &&
            TraktAuthRepository.storedAuthenticatedUsername(profileId).equals(username, ignoreCase = true)

    fun rememberPhoto(profileId: Int, username: String, avatar: SocialProfileAvatar) {
        if (!isCurrentAccount(profileId, username)) return
        val account = SocialAvatarAccount(profileId, username.lowercase())
        if (cached(account) == avatar) return
        SocialSync.writeAvatarCache(profileId, username, Json.encodeToString(avatar))
        avatars.update { it + (account to avatar) }
    }

    suspend fun refresh(profileId: Int, username: String) {
        if (!isCurrentAccount(profileId, username)) return
        val account = SocialAvatarAccount(profileId, username.lowercase())
        val previous = cached(account)
        val catalogId = try {
            previous.withPreferences(SocialSync.call("read", profileId, username) {
                put("prefsOnly", JsonPrimitive(true))
            }.obj("prefs")).catalogId
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            previous.catalogId
        }
        if (!isCurrentAccount(profileId, username)) return
        val traktUrl = if (catalogId.isNotBlank()) previous.traktUrl else try {
            SocialData.request("users/me?extended=full").jsonObject.traktProfileAvatarUrl()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            previous.traktUrl
        }
        coroutineContext.ensureActive()
        // A profile save or a newer profile read may have finished while the refresh was in flight.
        if (cached(account) == previous) rememberPhoto(profileId, username, SocialProfileAvatar(catalogId, traktUrl))
    }

    @Composable
    fun cachedForProfile(profileId: Int?): SocialProfileAvatar? {
        val auth by TraktAuthRepository.uiState.collectAsStateWithLifecycle()
        val updated by avatars.collectAsStateWithLifecycle()
        val account = remember(profileId, auth) {
            profileId?.let { id ->
                TraktAuthRepository.storedAuthenticatedUsername(id)?.let { SocialAvatarAccount(id, it.lowercase()) }
            }
        } ?: return null
        return updated[account] ?: remember(account) { cached(account) }
    }
}

@Composable
internal fun rememberSocialProfilePhoto(profileId: Int?, avatars: List<AvatarCatalogItem>): String? =
    if (SocialSync.configured) SocialProfileAvatars.cachedForProfile(profileId)?.photo(avatars) else null

@Composable
internal fun partyPhoto(member: PartyMember, party: ActiveParty?): String? {
    val catalog by AvatarRepository.avatars.collectAsStateWithLifecycle()
    val rooms = LocalSocialRooms.current
    val storage = "${ServerConfigurationRepository.active.value.backendUrl}/storage/v1/object/"
    val fallback = member.avatarUrl?.takeIf { it.startsWith(storage) }
    if (party == null || party.member(member.id) == null) return fallback
    if (party.memberId == member.id) {
        return rememberSocialProfilePhoto(ProfileRepository.activeProfileId, catalog) ?: fallback
    }
    // Presence carries an Apex reference, never a peer-supplied image URL.
    val ref = party.presence[member.id]?.avatarRef?.takeIf { it.length <= 400 }
    if (ref != null) SocialProfileAvatar(ref).photo(catalog)?.let { return it }
    if (rooms?.snapshot?.str("playback") != party.code) return fallback
    val peers = rooms.snapshot.roomRows("members").filter { it.str("self") != "true" }
    val row = if (member.id == party.hostMemberId) peers.singleOrNull { it.str("host") == "true" }
        else peers.singleOrNull { it.str("name").equals(member.displayName, true) }
    return row?.let { SocialProfileAvatar(it.str("avatar"), it.str("photo").toTraktImageUrl()).photo(catalog) } ?: fallback
}
