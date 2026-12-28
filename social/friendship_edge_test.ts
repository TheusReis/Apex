import assert from "node:assert/strict";

Deno.test("Social issues a friendship session only for an authenticated profile and a verified title", async () => {
  Deno.env.set("SUPABASE_URL", "https://social.invalid");
  Deno.env.set("SUPABASE_SERVICE_ROLE_KEY", "test-service");
  Deno.env.set("TMDB_READ_TOKEN", "test-tmdb");
  Deno.env.delete("SOCIAL_PAUSED");
  Deno.env.delete("FRIENDSHIP_PAUSED");
  const { handle } = await import("./supabase/functions/social/index.ts");
  const uuid = (id: number) => `00000000-0000-0000-0000-${String(id).padStart(12, "0")}`;
  const room = uuid(1), member = uuid(2), ticket = uuid(3), proof = uuid(4);
  const original = globalThis.fetch;
  let activated = true;
  let issued = 0;
  const call = (body: object, authenticated = true) => handle(new Request("https://social.invalid", {
    method: "POST",
    headers: authenticated ? { "x-trakt-token": "test-trakt" } : {},
    body: JSON.stringify({ username: "ana", ...body }),
  }));
  try {
    globalThis.fetch = async (input, init) => {
      const req = new Request(input, init);
      const path = new URL(req.url).pathname;
      switch (path) {
        case "/users/settings":
          return Response.json({ user: { username: "ana", ids: { uuid: "a" } } });
        case "/users/bia":
          return Response.json({ username: "Bia_7", ids: { slug: "bia-7" } });
        case "/rest/v1/rpc/social_friendship_ranking":
          return Response.json([{ name: "Bia 🌸", slug: "bia", trakt_id: 42, watched_ms: 4000, level: 0 }]);
        case "/users/me/friends":
          return Response.json([{ user: { ids: { uuid: "b", slug: "bia" } } }]);
        case "/rest/v1/rpc/social_read":
          return Response.json(activated ? {} : null);
        case "/rest/v1/rpc/social_friendship_read":
          assert.deepEqual(await req.json(), { p_owner: "a", p_friends: ["b"] });
          return Response.json({ b: { watched_ms: 18_000_000, level: 1 } });
        case "/3/find/tt123":
          return Response.json({ tv_results: [{ id: 8 }] });
        case "/3/tv/8/season/2/episode/3":
          return Response.json({ runtime: 30, air_date: "2020-01-01" });
        case "/3/tv/8/season/2/episode/4":
          return Response.json({ runtime: 30, air_date: "2999-01-01" });
        case "/rest/v1/rpc/social_friendship_ticket":
          assert.deepEqual(await req.json(), {
            p_owner: "a", p_room: room, p_member: member, p_friends: ["b"],
            p_media: "tv:8:2:3", p_duration: 1800, p_previous: issued++ === 0 ? null : ticket,
          });
          return Response.json({ ticket, proof, seconds: 1800 });
        default:
          throw Error(path);
      }
    };
    const session = { action: "friendship_session", room, member, media: "tt123", season: 2, episode: 3 };
    assert.equal((await call(session, false)).status, 401);
    assert.equal((await call({ ...session, username: "bia" })).status, 403);
    assert.equal((await call({ ...session, episode: 4 })).status, 409);
    activated = false;
    assert.equal((await call(session)).status, 403);
    activated = true;
    assert.deepEqual(await (await call(session)).json(), { ticket, proof, seconds: 1800 });
    assert.deepEqual(await (await call({ ...session, previous: ticket })).json(), { ticket, proof, seconds: 1800 });
    assert.deepEqual(await (await call({ action: "friendship_levels", slugs: ["bia", "stranger"] })).json(), {
      levels: { bia: { watched_ms: 18_000_000, level: 1 } },
    });
    assert.equal(issued, 2);
    const result = await (await call({ action: "friendship_ranking", slug: "me" })).json();
    assert.deepEqual(result.ranking, [{ name: "Bia 🌸", username: "Bia_7", slug: "bia-7",
      trakt: {}, watched_ms: 4000, level: 0 }]);
  } finally {
    globalThis.fetch = original;
  }
});
