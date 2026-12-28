// All network calls are intercepted. No Trakt or Supabase account required.
Deno.env.set("SUPABASE_URL", "https://social.invalid");
Deno.env.set("SUPABASE_SERVICE_ROLE_KEY", "test-only");
Deno.env.set("TRAKT_CLIENT_ID", "test-only");
Deno.env.delete("TMDB_READ_TOKEN");
const { handle } = await import("./supabase/functions/social/index.ts");
function assert(ok: boolean) {
  if (!ok) throw Error("unexpected response");
}
Deno.test("Trakt identity, private user, consent and seal", async () => {
  const original = globalThis.fetch;
  let allowed = false, share = false;
  let confirmed = ["movie:10"];
  const run = (body: object) =>
    handle(
      new Request("https://local.invalid/", {
        method: "POST",
        headers: { "x-trakt-token": "test" },
        body: JSON.stringify({ username: "ana", action: "read", ...body }),
      }),
    );
  try {
    globalThis.fetch = async (input) => {
      const u = new URL(
        input instanceof Request ? input.url : input.toString(),
      );
      switch (u.pathname) {
        case "/users/settings":
          return Response.json({
            user: { username: "ana", ids: { uuid: "a" } },
          });
        case "/users/bia":
          return Response.json({ ids: { uuid: "b" } });
        case "/users/bia/history":
          return allowed
            ? Response.json([])
            : new Response(null, { status: 403 });
        case "/rest/v1/rpc/social_playback_gaps":
          return Response.json({ "tv:123:1:2": { duration: 1200, ranges: [[301,400],[1000,1200]] } });
        case "/rest/v1/rpc/social_read":
          return Response.json({
            prefs: {
              share, progress: false, feed: false,
              banner: "/cover.jpg",
              bannerFraming: { zoom: 2, x: 0.4, y: -0.5 },
              favorites: "Um · Dois · Três · Quatro",
              favoriteTitles: ["Um", "Dois", "Três", { n: "Quatro", i: 7, t: "movie" }],
            },
            medals: [{
              title: "Filmes",
              collection: "123",
              total: 2,
              completed: 2,
            }, { title: "Among Us", collection: "series:tmdb:229544", total: 1, completed: 1 }],
            verified: confirmed,
            events: [],
          });
        case "/rest/v1/rpc/social_tmdb_key":
          return Response.json("a".repeat(32));
        case "/3/movie/10":
        case "/3/movie/11":
          return Response.json({ belongs_to_collection: { id: 123 } });
        case "/3/tv/229544":
          return Response.json({ name: "Among Us", seasons: [{ season_number: 1, air_date: "2001-01-01" }] });
        case "/3/tv/229544/season/1":
          return Response.json({ episodes: Array.from({length: 11}, (_, i) => ({
            episode_number: i + 1, air_date: i === 10 ? "2999-01-01" : "2001-01-01",
          })) });
        case "/3/collection/123":
          assert(u.searchParams.get("api_key") === "a".repeat(32));
          return Response.json({
            name: "Filmes",
            parts: [10, 11].map((id) => ({ id, release_date: "2001-01-01" })),
          });
        default:
          throw Error(u.pathname);
      }
    };
    assert((await run({ username: "bia" })).status === 403);
    assert((await run({ slug: "bia" })).status === 403);
    allowed = true;
    const ownGaps = await (await run({includeCollectionItems:true, includeGaps:true})).json();
    assert(ownGaps.gaps["tv:123:1:2"].ranges[0][0] === 301);
    const visible = await (await run({ slug: "bia", includeCollectionItems:true, includeGaps:true })).json();
    assert(!("gaps" in visible));
    assert(visible.medals.length === 0);
    assert(visible.prefs.banner === "/cover.jpg" && visible.prefs.bannerFraming.zoom === 2 &&
      visible.prefs.bannerFraming.x === 0.4 && visible.prefs.bannerFraming.y === -0.5);
    assert(visible.prefs.favoriteTitles.length === 4 && visible.prefs.favoriteTitles[3].n === "Quatro");
    share = true;
    assert((await (await run({ slug: "bia" })).json()).medals.length === 0);
    confirmed = ["movie:10", "movie:11"];
    const row = (await (await run({ slug: "bia" })).json()).medals[0];
    assert(row.seal && row.completed === undefined);
    confirmed = ["tv:229544:1:1", "tv:229544:1:11"];
    const own = await (await run({})).json();
    const partial = own.progress[0];
    assert(partial.episodeTotal === 10 && partial.episodeVerified === 1);
    assert(own.medals.length === 0);
    const hidden = await (await run({ slug: "bia" })).json();
    assert(hidden.medals.length === 0 && !("progress" in hidden));
    confirmed = Array.from({ length: 10 }, (_, i) => "tv:229544:1:" + (i + 1));
    const full = (await (await run({})).json()).medals[0];
    assert(full.count === 1 && full.episodeVerified === 10 && full.seal);
  } finally {
    globalThis.fetch = original;
  }
});

Deno.test("Profile catalog uses the stored key and restricts the image lookup", async () => {
  const original = globalThis.fetch;
  let active = true;
  const run = (body: object) =>
    handle(new Request("https://local.invalid/", {
      method: "POST",
      headers: { "x-trakt-token": "test" },
      body: JSON.stringify({ username: "ana", ...body }),
    }));
  try {
    globalThis.fetch = async (input) => {
      const url = new URL(input instanceof Request ? input.url : input.toString());
      switch (url.pathname) {
        case "/users/settings":
          return Response.json({ user: { username: "ana", ids: { uuid: "a" } } });
        case "/rest/v1/rpc/social_playback_gaps":
          return Response.json({ "tv:123:1:2": { duration: 1200, ranges: [[301,400],[1000,1200]] } });
        case "/rest/v1/rpc/social_read":
          return Response.json(active ? { prefs: {} } : null);
        case "/rest/v1/rpc/social_tmdb_key":
          return Response.json("a".repeat(32));
        case "/3/search/multi":
          assert(url.searchParams.get("query") === "filme & série");
          assert(url.searchParams.get("include_adult") === "false");
          return Response.json({ results: [
            { id: 7, media_type: "movie", title: "Aurora", backdrop_path: "/aurora.jpg" },
            { id: 8, media_type: "person", name: "A person" },
            { id: 9, media_type: "tv", name: "Adulto", adult: true },
          ] });
        case "/3/movie/7/images":
          assert(url.searchParams.get("api_key") === "a".repeat(32));
          return Response.json({ logos: [
            { file_path: "/english.png", iso_639_1: "en" },
            { file_path: "/portuguese.png", iso_639_1: "pt" },
          ], backdrops: [
            { file_path: "/aurora.jpg" },
            { file_path: "https://external.invalid/a.jpg" },
          ] });
        default:
          throw Error("Unexpected upstream request");
      }
    };
    const result = await (await run({ action: "profile_catalog", query: "filme & série" })).json();
    assert(result.results.length === 1 && result.results[0].title === "Aurora");
    assert((await run({ action: "profile_covers", media: "person", tmdbId: 7 })).status === 400);
    const covers = await (await run({ action: "profile_covers", media: "movie", tmdbId: 7 })).json();
    assert(covers.backdrops.length === 1 && covers.backdrops[0].file_path === "/aurora.jpg");
    const logo = await (await run({
      action: "profile_covers", media: "movie", tmdbId: 7, logoOnly: true, language: "pt",
    })).json();
    assert(logo.logo === "/portuguese.png" && !("backdrops" in logo));
    active = false;
    assert((await run({ action: "profile_catalog", query: "Aurora" })).status === 403);
  } finally {
    globalThis.fetch = original;
  }
});


