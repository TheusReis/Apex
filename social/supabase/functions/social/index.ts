// Only the authenticated Trakt user may write to their own profile.
import { createClient } from "npm:@supabase/supabase-js@2.120.1";
import { released, verifiedAwards, verifiedCatalog } from "./verified.ts";
import { avatarConfig, cleanAvatars, storeAvatar, unpackAvatar, saveGroupPhoto } from "./avatars.ts";
const env = (k: string) => Deno.env.get(k)!;
const db = createClient(env("SUPABASE_URL"), env("SUPABASE_SERVICE_ROLE_KEY"), {
  auth: { persistSession: false },
});
const json = (value: unknown, status = 200) =>
  Response.json(value, { status, headers: { "Cache-Control": "no-store" } });
async function rpc(name: string, params: Record<string, unknown>) {
  const { data, error } = await db.rpc(name, params);
  if (error) throw new Error("database");
  return data;
}
class TraktError extends Error {
  constructor(readonly status: number) { super("trakt"); }
}
async function traktResponse(path: string, token: string) {
  const res = await fetch("https://api.trakt.tv/" + path, {
    headers: {
      "trakt-api-key": env("TRAKT_CLIENT_ID") ||
        "7eErYPjr606l1Ms04zfWO94GuI7m3S9oxlRu1cpgORc",
      "trakt-api-version": "2",
      Authorization: "Bearer " + token,
    },
    redirect: "error",
    signal: AbortSignal.timeout(7000),
  });
  if (!res.ok) throw new TraktError(res.status);
  return res;
}
async function api(path: string, token: string) {
  return (await traktResponse(path, token)).json();
}
const id = (u: any) => String(u?.ids?.uuid || u?.ids?.trakt || "");
const traktId = (u: any): number | undefined => {
  const value = u?.ids?.trakt;
  return Number.isSafeInteger(value) && value > 0 ? value : undefined;
};
const friendshipSlug = /^[a-z0-9_-]{1,100}$/i;
const uuid = /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i;

async function socialTarget(slug: string, token: string): Promise<string> {
  const path = `users/${slug}`;
  const user = await api(path, token);
  // Apply the same Trakt access rule to the profile and its ranking.
  await api(`${path}/history?limit=1`, token);
  const numeric = traktId(user);
  if (user.ids?.uuid || !numeric) return id(user);
  const aliases = await rpc("social_friendship_resolve_trakt", { p_trakt_ids: [numeric] });
  return aliases[String(numeric)] ?? id(user);
}

// Only commit complete Trakt lists to avoid treating a partial page as unfollows.
async function syncFollowers(owner: string, token: string) {
  const checked = new Date().toISOString();
  const followers = new Map<string, { slug: string; name: string }>();
  let expected: number | undefined;
  for (let page = 1; page <= 100; page++) {
    const res = await traktResponse(`users/me/followers?page=${page}&limit=100`, token);
    const rows = await res.json();
    if (!Array.isArray(rows)) throw new Error("followers");
    const count = res.headers.get("x-pagination-item-count");
    if (count !== null) {
      if (expected !== undefined && expected !== Number(count)) throw new Error("followers changed");
      expected = Number(count);
    }
    for (const row of rows) {
      const user = row.user ?? row;
      const key = String(traktId(user) ?? user.ids?.uuid ?? "");
      const slug = user.ids?.slug || user.username;
      if (!key || typeof slug !== "string" || !friendshipSlug.test(slug)) throw new Error("follower identity");
      followers.set(key, { slug, name: String(user.username || slug).slice(0, 100) });
    }
    const pages = Number(res.headers.get("x-pagination-page-count"));
    if (pages > 0 ? page >= pages : rows.length < 100) {
      if (expected !== undefined && expected !== followers.size) throw new Error("incomplete followers");
      const changed = await rpc("social_followers", {
        p_owner: owner, p_checked: checked, p_followers: Object.fromEntries(followers),
      });
      return json({ changed });
    }
  }
  throw new Error("followers pagination");
}

async function mutualFriends(token: string, requested?: Set<string>, directory?: Map<string, string>) {
  const friends = new Map<string, { owner: string; numeric?: number }>();
  for (let page = 1; page <= 100; page++) {
    const res = await traktResponse(`users/me/friends?page=${page}&limit=100`, token);
    const rows = await res.json();
    if (!Array.isArray(rows)) throw new Error("friends");
    for (const row of rows) {
      const user = row.user ?? row;
      // Room invitations also reach friends who have never activated a Social profile.
      const owner = directory && traktId(user) ? String(traktId(user)) : id(user);
      if (!owner) continue;
      if (directory) {
        const slug = user.ids?.slug || user.username;
        if (typeof slug === "string" && friendshipSlug.test(slug)) directory.set(slug, user.name || user.username || slug);
      }
      const numeric = directory || user.ids?.uuid ? undefined : traktId(user);
      for (const slug of [user.ids?.slug, user.username]) {
        if (typeof slug !== "string" || !friendshipSlug.test(slug)) continue;
        const key = slug.toLowerCase();
        if (!requested || requested.has(key)) friends.set(key, { owner, numeric });
      }
    }
    const pages = Number(res.headers.get("x-pagination-page-count"));
    if (requested?.size === friends.size || (pages > 0 ? page >= pages : rows.length < 100)) {
      const numericIds = [...new Set([...friends.values()].flatMap((friend) => friend.numeric ? [friend.numeric] : []))];
      const aliases = numericIds.length ? await rpc("social_friendship_resolve_trakt", { p_trakt_ids: numericIds }) : {};
      return new Map([...friends].map(([slug, friend]) => [slug, aliases[String(friend.numeric)] ?? friend.owner]));
    }
  }
  throw new Error("friends pagination");
}
let cachedKey: { key: string; expires: number } | undefined;
async function tmdb(path: string) {
  const token = env("TMDB_READ_TOKEN");
  const url = new URL("https://api.themoviedb.org/3/" + path);
  const headers = new Headers();
  if (token) {
    headers.set("Authorization", "Bearer " + token);
  } else {
    if (!cachedKey || cachedKey.expires <= Date.now()) {
      const key = await rpc("social_tmdb_key", {});
      if (typeof key !== "string" || !/^[0-9a-f]{32}$/i.test(key)) {
        throw new Error("TMDB unavailable");
      }
      cachedKey = { key, expires: Date.now() + 60000 };
    }
    url.searchParams.set("api_key", cachedKey.key);
  }
  const r = await fetch(url, {
    headers,
    redirect: "error",
    signal: AbortSignal.timeout(6000),
  });
  if (!r.ok) throw new Error("tmdb");
  return r.json();
}
const catalogCache = new Map<string, { expires: number; value: Promise<unknown> }>();
function cachedTmdb(path: string) {
  const entry = catalogCache.get(path);
  if (entry && entry.expires > Date.now()) return entry.value;
  if (catalogCache.size >= 512) catalogCache.delete(catalogCache.keys().next().value!);
  const value = tmdb(path).catch((error) => {
    if (catalogCache.get(path)?.value === value) catalogCache.delete(path);
    throw error;
  });
  catalogCache.set(path, { value, expires: Date.now() + 15 * 60_000 });
  return value;
}

async function verifiedPlaybackTitle(
  input: { media: string; season?: number; episode?: number },
  lookup: (path: string) => Promise<unknown>,
) {
  const series = Number.isInteger(input.season) && Number.isInteger(input.episode);
  const type = series ? "tv" : "movie";
  const key = input.media.startsWith("tt")
    ? (await lookup("find/" + input.media + "?external_source=imdb_id") as any)[type + "_results"]?.[0]?.id
    : Number(input.media.slice(5));
  if (!Number.isSafeInteger(key) || key <= 0) return;
  const path = type + "/" + key + (series ? "/season/" + input.season + "/episode/" + input.episode : "");
  const title = await lookup(path) as { runtime?: number; release_date?: string; air_date?: string };
  const seconds = (title.runtime ?? 0) * 60;
  if (!Number.isInteger(seconds) || seconds < 1 || seconds > 86400 ||
      !released(series ? title.air_date : title.release_date)) return;
  return { media: series ? `tv:${key}:${input.season}:${input.episode}` : `movie:${key}`, seconds };
}

async function recentAwards(data: any) {
  const since = new Date(Date.now() - 30 * 86_400_000).toISOString();
  const dates = data.verification_dates ?? {};
  if (!Object.values<string>(dates).some((date) => date >= since)) return [];
  const verified = new Set<string>(data.verified ?? []);
  const { groups } = await verifiedCatalog([...verified], cachedTmdb);
  return verifiedAwards(groups, verified, dates).flatMap((award) =>
    award.events.filter((event) => event.happened >= since));
}

async function feedEvents(input: any, token: string) {
  const slugs: string[] = input.slugs;
  if (!Array.isArray(slugs) || slugs.length < 1 || slugs.length > 10 ||
      !Number.isSafeInteger(input.page) || input.page < 1 ||
      slugs.some((s) => typeof s !== "string" || !friendshipSlug.test(s)) ||
      new Set(slugs).size !== slugs.length) return json({}, 400);

  // Resolve the page on Trakt. Never accept account IDs supplied by a viewer.
  const following = await api(`users/me/following?page=${input.page}&limit=10`, token);
  if (!Array.isArray(following)) return json({}, 503);
  const users = new Map<string, any>();
  for (const row of following) {
    const u = row.user ?? row;
    const slug = u.ids?.slug || u.username;
    if (typeof slug === "string") users.set(slug.toLowerCase(), u);
  }
  const numbers = [...users.values()].filter((u) => !u.ids?.uuid).map(traktId).filter(Boolean);
  const aliases = numbers.length ? await rpc("social_friendship_resolve_trakt", { p_trakt_ids: numbers }) : {};
  const targets = new Map<string, {owner: string; revision?: string}>();
  const results = new Map<string, unknown>();
  for (let i = 0; i < slugs.length; i += 3) {
    await Promise.all(slugs.slice(i, i + 3).map(async (slug) => {
      const u = users.get(slug.toLowerCase());
      const owner = u?.ids?.uuid || aliases[String(traktId(u))] || id(u);
      if (!u || !owner) {
        results.set(slug, { events: [] });
        return;
      }
      try {
        // Same per-person privacy check as socialTarget, including cache hits.
        await api(`users/${slug}/history?limit=1`, token);
        const known = input.revisions?.[slug];
        targets.set(slug, { owner, revision: typeof known === "string" && uuid.test(known) ? known : undefined });
      } catch (e) {
        if (e instanceof TraktError && [401, 403, 404].includes(e.status)) results.set(slug, { events: [] });
        // A transient failure is omitted so other accounts still load.
      }
    }));
  }
  const rows = targets.size ? await rpc("social_feed_batch", { p_targets: Object.fromEntries(targets) }) : {};
  for (const slug of targets.keys()) {
    const row = Object.hasOwn(rows, slug) ? rows[slug] : null;
    if (!row) results.set(slug, { events: [], revision: "-" });
    else if (row.same) results.set(slug, { same: true, revision: row.revision });
    else {
      try { results.set(slug, { events: await recentAwards(row), revision: row.revision }); }
      catch { /* Keep independently authorized accounts available on a metadata outage. */ }
    }
  }
  return json({ results: Object.fromEntries(results) });
}

export async function handle(req: Request) {
  try {
    if (env("SOCIAL_PAUSED") === "true") return json({}, 503);
    if (req.method !== "POST") return json({}, 401);
    const token = req.headers.get("x-trakt-token");
    if (Number(req.headers.get("content-length")) > 720000) return json({}, 413);
    const input = await req.json();
    // Group edits share the short-lived room ticket. Both prepare and commit
    // validate the ticket and creator in SQL. No client-supplied owner or URL.
    if (input.action === "save_group_photo") {
      if (typeof input.ticket !== "string" || !uuid.test(input.ticket) ||
          typeof input.group !== "string" || !uuid.test(input.group)) return json({}, 401);
      const saved = await saveGroupPhoto(input, rpc);
      return json({ saved }, saved ? 200 : 403);
    }
    if (!token) return json({}, 401);
    if (!["activate", "read", "save", "save_avatar", "sync", "start", "profile_catalog", "profile_covers",
      "friendship_levels", "friendship_session", "friendship_ranking", "room_session", "sync_followers", "feed_events"].includes(input.action)) {
      return json({}, 400);
    }
    const me = (await api("users/settings", token)).user;
    const who = id(me);
    if (!who || !me.username || input.username !== me.username) {
      return json({}, 403);
    }
    const numeric = traktId(me);
    const storage = avatarConfig();
    const origin = storage ? { avatarOrigin: storage.origin } : {};
    const bindFriendshipIdentity = async () => {
      const slug = me.ids?.slug;
      if (numeric) await rpc("social_friendship_bind_profile", {
        p_owner: who, p_trakt_id: numeric,
        p_slug: typeof slug === "string" && friendshipSlug.test(slug) ? slug : null,
      });
    };
    if (input.action === "feed_events") {
      try { return await feedEvents(input, token); }
      catch { return json({}, 503); }
    }
    if (input.action === "sync_followers") {
      return await syncFollowers(numeric ? String(numeric) : who, token);
    }
    if (input.action === "room_session") {
      await bindFriendshipIdentity();
      const directory = new Map<string, string>();
      const friends = await mutualFriends(token, undefined, directory);
      const photo = me.images?.avatar?.full ?? me.images?.avatar?.[0];
      const ticket = await rpc("social_room_session", {
        p_owner: numeric ? String(numeric) : who, p_username: me.username, p_friends: Object.fromEntries(friends),
        p_photo: typeof photo === "string" && photo.length < 1500 ? photo : null,
      });
      return json({ ticket, directory: Object.fromEntries(directory), ...origin });
    }
    if (input.action === "friendship_ranking") {
      if (env("FRIENDSHIP_PAUSED") === "true") return json({}, 503);
      let profile = who;
      if (input.slug !== "me") {
        if (typeof input.slug !== "string" || !friendshipSlug.test(input.slug)) return json({}, 400);
        profile = await socialTarget(input.slug, token);
        if (!profile) return json({}, 403);
      }
      await bindFriendshipIdentity();
      const ranking = await rpc("social_friendship_ranking", { p_viewer: who, p_profile: profile });
      if (!Array.isArray(ranking)) return json({ ranking: null });
      const visible = await Promise.all(ranking.map(async (row) => {
        const handle = row.slug || row.trakt_id;
        const user = handle ? await api(`users/${handle}?extended=full`, token).catch(() => null) : null;
        const slug = user?.ids?.slug || row.slug;
        return {
          slug: typeof slug === "string" && friendshipSlug.test(slug) ? slug : "",
          username: user?.username || row.slug || "",
          name: row.name || user?.name || user?.username || row.slug || "Perfil do Trakt",
          avatar: row.avatar,
          trakt: { images: user?.images },
          watched_ms: row.watched_ms,
          level: row.level,
        };
      }));
      return json({ ranking: visible, ...origin });
    }
    if (input.action === "friendship_levels" || input.action === "friendship_session") {
      if (env("FRIENDSHIP_PAUSED") === "true") return json({}, 503);
      await bindFriendshipIdentity();
      if (input.action === "friendship_session") {
        const { room, member, previous, season, episode } = input;
        if (![room, member].every((key) => typeof key === "string" && uuid.test(key))) return json({}, 400);
        if (previous != null && (typeof previous !== "string" || !uuid.test(previous))) return json({}, 400);
        if ((season != null || episode != null) &&
            (!Number.isInteger(season) || season < 0 || season > 1000 ||
              !Number.isInteger(episode) || episode < 1 || episode > 10000)) return json({}, 400);
        if (typeof input.media !== "string" || !/^(tt\d{1,12}|tmdb:\d{1,10})$/.test(input.media)) return json({}, 400);
        if (!(await rpc("social_read", { who }))) return json({}, 403);
        const friends = await mutualFriends(token);
        if (!friends.size) return json({ ticket: null });
        const title = await verifiedPlaybackTitle(input, cachedTmdb);
        if (!title) return json({}, 409);
        const session = await rpc("social_friendship_ticket", {
          p_owner: who, p_room: room, p_member: member, p_friends: [...new Set(friends.values())],
          p_media: title.media, p_duration: title.seconds, p_previous: previous ?? null,
        });
        return json(session ?? { ticket: null });
      }
      const slugs = input.slugs;
      if (!Array.isArray(slugs) || slugs.length < 1 || slugs.length > 10 ||
          !slugs.every((slug) => typeof slug === "string" && friendshipSlug.test(slug))) return json({}, 400);
      const friends = await mutualFriends(token, new Set(slugs.map((slug: string) => slug.toLowerCase())));
      if (!friends.size) return json({ levels: {} });
      const levels = await rpc("social_friendship_read", { p_owner: who, p_friends: [...new Set(friends.values())] });
      return json({ levels: Object.fromEntries(slugs.flatMap((slug: string) => {
        const target = friends.get(slug.toLowerCase());
        return target && Object.hasOwn(levels, target) ? [[slug, levels[target]]] : [];
      })) });
    }
    if (input.action === "profile_catalog" || input.action === "profile_covers") {
      if (!(await rpc("social_read", { who }))) return json({}, 403);
      if (input.action === "profile_catalog") {
        if (typeof input.query !== "string") return json({}, 400);
        const query = input.query.trim();
        if (!query || query.length > 100) return json({}, 400);
        const params = new URLSearchParams({
          query,
          language: "pt-BR",
          include_adult: "false",
        });
        const result = await tmdb("search/multi?" + params);
        return json({
          results: result.results.filter((item: any) =>
            !item.adult && ["movie", "tv"].includes(item.media_type)
          ).slice(0, 15).map((item: any) => ({
            id: item.id,
            media_type: item.media_type,
            title: item.title,
            name: item.name,
            backdrop_path: item.backdrop_path,
            poster_path: item.poster_path,
          })),
        });
      }
      if (
        !["movie", "tv"].includes(input.media) ||
        !Number.isSafeInteger(input.tmdbId) || input.tmdbId <= 0 ||
        input.tmdbId > 2147483647
      ) return json({}, 400);
      const imagePath = /^[\/][a-zA-Z0-9_-]{1,100}\.(jpg|png|webp)$/;
      const result = await tmdb(input.media + "/" + input.tmdbId + "/images");
      if (input.logoOnly === true) {
        const logos = (result.logos ?? []).filter((item: any) =>
          typeof item.file_path === "string" && imagePath.test(item.file_path)
        );
        const language = typeof input.language === "string" && /^[a-z]{2}$/.test(input.language)
          ? input.language
          : "pt";
        const logo = logos.find((item: any) => item.iso_639_1 === language) ??
          logos.find((item: any) => item.iso_639_1 === "en") ?? logos[0];
        return json({ logo: logo?.file_path ?? null });
      }
      return json({
        backdrops: result.backdrops
          .filter((item: any) => typeof item.file_path === "string" && imagePath.test(item.file_path))
          .slice(0, 18)
          .map((item: any) => ({ file_path: item.file_path })),
      });
    }
    if (input.action === "start") {
      if (!(await rpc("social_read", { who }))) return json({}, 403);
      if (!/^(tt\d+|tmdb:\d+)$/.test(input.media)) return json({}, 400);
      const title = await verifiedPlaybackTitle(input, tmdb);
      if (!title) return json({}, 409);
      const { media, seconds } = title;
      return json({
        media, ticket: await rpc("social_start", { who, media, seconds }),
        seconds,
      });
    }
    if (["activate", "save", "save_avatar", "sync"].includes(input.action)) {
      const prefs = input.action === "sync" ? null : input.prefs;
      if (input.action !== "sync" && !prefs) return json({}, 400);
      if (
        prefs &&
        (JSON.stringify(prefs).length > 5000 ||
          ["share", "feed", "progress"].some((k) =>
            typeof prefs[k] !== "boolean"
          ))
      ) return json({}, 400);
      if (input.action === "save_avatar") {
        if (!storage) return json({}, 503);
        const bytes = unpackAvatar(input.photoWebp);
        if (!bytes || JSON.stringify({ ...prefs, avatar: "r2:" + "0".repeat(36) }).length > 5000) return json({}, 400);
        const avatar = await storeAvatar(storage, rpc, who, prefs, bytes);
        if (!avatar) return json({}, 429);
        await cleanAvatars(storage, rpc).catch(() => {});
        return json({ saved: true, avatar, ...origin });
      }
      const saved = await rpc("social_save", {
        who,
        prefs,
        items: [],
        initial: input.action === "activate",
      });
      if (input.action === "activate" && saved) await bindFriendshipIdentity();
      if (storage && saved && input.action === "save") await cleanAvatars(storage, rpc).catch(() => {});
      return json({ saved });
    }
    if (input.action !== "read") return json({}, 400);
    let target = who;
    if (input.slug && input.slug !== "me") {
      if (!/^[a-zA-Z0-9_-]+$/.test(input.slug)) return json({}, 400);
      target = await socialTarget(input.slug, token);
      if (!target) return json({}, 403);
    }
    if (input.statusOnly) {
      if (!await rpc("social_feed_active", { p_owner: target })) return json({ active: false });
      if (target === who) await bindFriendshipIdentity();
      return json({ active: true });
    }
    const data = await rpc("social_read", { who: target });
    if (!data) return json({ active: false });
    const prefs = data.prefs;
    const self = target === who;
    if (self && input.prefsOnly) return json({ active: true, prefs, ...origin });
    const dates = data.verification_dates ?? {};
    if (input.eventsOnly) return json({ events: prefs.share && prefs.feed ? await recentAwards(data) : [] });
    const keys: string[] = self || prefs.share ? data.verified : [];
    const verified = new Set(keys);
    const { groups, aliases } = await verifiedCatalog([...verified], cachedTmdb);
    const awards = verifiedAwards(groups, verified, dates);
    const verifiedCounts = self || prefs.share && prefs.progress
      ? {
        films: [...verified].filter((key) => /^movie:\d+$/.test(key)).length,
        episodes: [...verified].filter((key) => /^tv:\d+:\d+:\d+$/.test(key)).length,
      }
      : undefined;
    const medals = awards.filter((award) => award.level > 0).map((award) => ({
      name: award.name, level: award.level, seal: true,
      ...(self || prefs.progress
        ? { count: award.count, total: award.total, completed: award.completed, ...award.episodes }
        : {}),
    }));
    const visible = {
      name: prefs.name,
      bio: prefs.bio,
      avatar: prefs.avatar,
      banner: prefs.banner,
      bannerFraming: prefs.bannerFraming,
      accent: prefs.accent,
      favorites: prefs.favorites,
      favoriteTitles: prefs.favoriteTitles,
      pinned: prefs.share ? prefs.pinned : "",
    };
    return json({
      active: true, prefs: self ? prefs : visible, medals, verifiedCounts, ...origin,
      ...(self || prefs.share && prefs.progress ? {
        progress: awards.filter((award) => award.level === 0 &&
          (award.episodes.episodeVerified ?? 0) > 0)
          .map((award) => ({ name: award.name, ...award.episodes })),
      } : {}),
      ...(self && input.includeCollectionItems ? {
        verified: keys, aliases, dates,
        ...(input.includeGaps === true ? { gaps: await rpc("social_playback_gaps", { who }).catch(() => null) } : {}),
        collections: awards.map(({ group, level }) => ({ ...group, level })),
      } : {}),
    });
  } catch {
    return json({}, 403);
  }
}
if (import.meta.main) Deno.serve(handle);
