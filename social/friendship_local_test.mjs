import assert from "node:assert/strict";
import { readFileSync, readdirSync } from "node:fs";
import { PGlite } from "@electric-sql/pglite";

const upstream = "http://127.0.0.1:54321";
Deno.env.set("SUPABASE_URL", upstream);
Deno.env.set("SUPABASE_SERVICE_ROLE_KEY", "local-test-only");
Deno.env.set("TMDB_READ_TOKEN", "local-test-only");
Deno.env.delete("SOCIAL_PAUSED");
Deno.env.delete("FRIENDSHIP_PAUSED");

const db = new PGlite();
const originalFetch = globalThis.fetch;
const accounts = new Map([["local-ana", "ana"], ["local-bia", "bia"]]);
const numericIds = new Map([["ana", 101], ["bia", 102]]);
const room = crypto.randomUUID();
let mutual = true;
let server;

async function scalar(sql, params) {
  return (await db.query(`select ${sql} as value`, params)).rows[0].value;
}

try {
  await db.exec(`create role anon; create role authenticated; create role service_role;
    create schema vault; create table vault.decrypted_secrets(name text, decrypted_secret text);`);
  const dir = "social/supabase/migrations";
  for (const migration of readdirSync(dir).filter((name) => name.endsWith(".sql")).sort()) {
    await db.exec(readFileSync(`${dir}/${migration}`, "utf8"));
  }
  await db.exec("insert into nuvio.profiles (owner) values ('ana'), ('bia')");
  const { handle } = await import("./supabase/functions/social/index.ts");
  const worker = async (request) => {
    const { pathname } = new URL(request.url);
    if (Deno.args.includes("--room-clients") && pathname === "/fixture/mutual") {
      mutual = (await request.json()).enabled === true;
      return Response.json({});
    }
    if (pathname === "/functions/v1/social") return handle(request);
    if (pathname === "/rest/v1/rpc/social_group") {
      const {p_ticket, p_action, p_data} = await request.json();
      return Response.json(await scalar("public.social_group($1,$2,$3)",
        [p_ticket, p_action, JSON.stringify(p_data)]));
    }
    if (pathname === "/rest/v1/rpc/social_room") {
      const {p_ticket, p_action, p_data} = await request.json();
      return Response.json(await scalar("public.social_room($1,$2,$3)",
        [p_ticket, p_action, JSON.stringify(p_data)]));
    }
    assert.equal(pathname, "/rest/v1/rpc/social_friendship_sample");
    assert.equal(request.headers.get("apikey"), "local-public-key");
    const sample = await request.json();
    return Response.json(await scalar("public.social_friendship_sample($1,$2,$3,$4,$5,$6,$7)", [
      sample.p_ticket, sample.p_seq, sample.p_segment, sample.p_position,
      sample.p_rate, sample.p_duration, sample.p_peers,
    ]));
  };
  server = Deno.serve({ hostname: "127.0.0.1", port: 0, onListen: () => {} }, worker);
  const localhost = `http://127.0.0.1:${server.addr.port}`;

  globalThis.fetch = async (input, init) => {
    const request = new Request(input, init);
    const url = new URL(request.url);
    if (url.origin === localhost) return originalFetch(request);
    if (url.hostname === "api.trakt.tv") {
      const username = accounts.get(request.headers.get("authorization")?.slice(7));
      if (!username) return new Response(null, { status: 401 });
      if (url.pathname === "/users/settings") {
        return Response.json({ user: { username, ids: { uuid: username, trakt: numericIds.get(username) } } });
      }
      assert.equal(url.pathname, "/users/me/friends");
      return Response.json(mutual ? [...accounts.values()].filter((peer) => peer !== username)
        .map((peer) => ({ user: { username: peer, ids: { slug: `${peer}-canonical`, trakt: numericIds.get(peer) } } })) : []);
    }
    if (url.hostname === "api.themoviedb.org") {
      assert.equal(url.pathname, "/3/movie/1");
      return Response.json({ runtime: 30, release_date: "2020-01-01" });
    }
    assert.equal(url.origin, upstream);
    const params = await request.json();
    switch (url.pathname) {
      case "/rest/v1/rpc/social_room_session":
        return Response.json(await scalar("public.social_room_session($1,$2,$3,$4)", [
          params.p_owner, params.p_username, params.p_photo, JSON.stringify(params.p_friends),
        ]));
      case "/rest/v1/rpc/social_feed_active":
        return Response.json(await scalar("public.social_feed_active($1)", [params.p_owner]));
      case "/rest/v1/rpc/social_read":
        return Response.json(await scalar("public.social_read($1)", [params.who]));
      case "/rest/v1/rpc/social_friendship_read":
        return Response.json(await scalar("public.social_friendship_read($1,$2)", [params.p_owner, params.p_friends]));
      case "/rest/v1/rpc/social_friendship_bind_profile":
        await scalar("public.social_friendship_bind_profile($1,$2,$3)", [params.p_owner, params.p_trakt_id, params.p_slug]);
        return Response.json(null);
      case "/rest/v1/rpc/social_friendship_resolve_trakt":
        return Response.json(await scalar("public.social_friendship_resolve_trakt($1)", [params.p_trakt_ids]));
      case "/rest/v1/rpc/social_friendship_ranking":
        return Response.json(await scalar("public.social_friendship_ranking($1,$2)", [params.p_viewer, params.p_profile]));
      case "/rest/v1/rpc/social_friendship_ticket":
        return Response.json(await scalar("public.social_friendship_ticket($1,$2,$3,$4,$5,$6,$7)", [
          params.p_owner, params.p_room, params.p_member, params.p_friends,
          params.p_media, params.p_duration, params.p_previous,
        ]));
      default:
        throw Error(`Unexpected upstream path ${url.pathname}`);
    }
  };

  function client(token, username, friend) {
    const member = crypto.randomUUID();
    let session;
    const post = async (path, headers, body) => {
      const response = await fetch(`${localhost}${path}`, {
        method: "POST", headers: { ...headers, "Content-Type": "application/json" }, body: JSON.stringify(body),
      });
      assert.equal(response.status, 200);
      return response.json();
    };
    const social = (action, fields) => post("/functions/v1/social", { "x-trakt-token": token }, { action, username, ...fields });
    return {
      roomSession: () => social("room_session", {}),
      async start() {
        session = await social("friendship_session", { room, member, media: "tmdb:1" });
        assert.equal(session.seconds, 1800);
        assert.notEqual(session.ticket, session.proof);
        return session.proof;
      },
      status: () => social("read", { statusOnly: true }),
      ranking: async () => (await social("friendship_ranking", { slug: "me" })).ranking,
      levels: async (...slugs) => (await social("friendship_levels", { slugs: slugs.length ? slugs : [friend] })).levels,
      sample: async (seq, segment, position, proof) => post(
        "/rest/v1/rpc/social_friendship_sample", { apikey: "local-public-key" }, {
          p_ticket: session.ticket, p_seq: seq, p_segment: segment, p_position: position,
          p_rate: 1, p_duration: 1_800_000, p_peers: proof ? [proof] : [],
        },
      ),
    };
  }

  if (Deno.args.includes("--room-clients")) {
    mutual = false;
    // The desktop test owns this child process. Never print real credentials or accept remote clients.
    console.log(localhost);
    await Deno.stdin.read(new Uint8Array(1));
  } else {
    await testAccounts();
  }

  async function testAccounts() {
  const ana = client("local-ana", "ana", "bia");
  const bia = client("local-bia", "bia", "ana");
  assert.deepEqual(await ana.status(), { active: true });
  assert.deepEqual(await bia.status(), { active: true });
  const sessionA = await ana.roomSession(), sessionB = await bia.roomSession();
  const act = (session, action, data = {}) => scalar("public.social_room($1,$2,$3)",
    [session.ticket, action, JSON.stringify(data)]);
  const lobby = await act(sessionA, "create");
  assert.equal(lobby.host, true);
  assert.equal(lobby.playback, null);
  const context = { room: lobby.room, slug: "bia-canonical" };
  assert.equal((await act(sessionA, "invite", { ...context, slug: "unknown" })).error, "friend");
  assert.ok((await act(sessionA, "invite", context)).sent.includes(context.slug));
  const [invite] = (await act(sessionB, "poll")).incoming;
  assert.equal(invite.name, "ana");
  assert.equal((await act(sessionB, "accept", invite)).members.length, 2);
  assert.equal((await act(sessionB, "publish", { ...context, playback: "ABC234" })).error, "host");
  await act(sessionB, "chat", { ...context, body: "Oi!" });
  assert.equal((await act(sessionA, "poll")).messages[0].body, "Oi!");
  await act(sessionA, "publish", { ...context, playback: "ABC234" });
  assert.equal((await act(sessionB, "poll")).playback, "ABC234");
  await act(sessionA, "leave", context);
  assert.equal((await act(sessionB, "poll")).room, null);
  const next = await act(sessionA, "create");
  assert.equal((await act(sessionA, "invite", { ...context, room: next.room })).error, "slow");
  await db.exec("update nuvio.room_limits set last_sent=now()-interval '1 minute'");
  assert.ok((await act(sessionA, "invite", { ...context, room: next.room })).sent.includes(context.slug));
  const [cancelled] = (await act(sessionB, "poll")).incoming;
  await act(sessionA, "cancel", { ...context, room: next.room });
  assert.equal((await act(sessionB, "poll")).incoming, null);
  assert.equal((await act(sessionB, "accept", cancelled)).error, "expired");
  assert.equal((await act(sessionB, "join", { code: next.code })).room, next.room);
  assert.equal((await act(sessionA, "poll", {directory: true})).friends[context.slug].status, "here");
  await act(sessionA, "leave", next);
  assert.equal((await act(sessionB, "poll")).room, null);
  const last = await act(sessionB, "create");
  await act(sessionB, "invite", {room:last.room, slug:"ana-canonical"});
  const [pending] = (await act(sessionA, "poll")).incoming;
  assert.equal((await act(sessionA, "decline", pending)).incoming, null);
  assert.equal((await act(sessionA, "accept", pending)).error, "expired");
  await db.exec("update nuvio.rooms set touched=now()-interval '3 minutes'");
  assert.equal((await act(sessionB, "poll")).room, null);
  assert.deepEqual(await ana.levels("bia", "bia-canonical", "stranger"), {
    bia: { level: 0, watched_ms: 0 }, "bia-canonical": { level: 0, watched_ms: 0 },
  });
  const anaProof = await ana.start();
  const biaProof = await bia.start();
  assert.equal(await ana.sample(1, 1, 0, biaProof), true);
  assert.equal(await bia.sample(1, 1, 0, anaProof), true);
  await new Promise((resolve) => setTimeout(resolve, 3000));
  assert.equal(await ana.sample(2, 1, 3000, biaProof), true);
  assert.equal(await bia.sample(2, 1, 3000, anaProof), true);
  const credited = (await ana.levels()).bia;
  assert.ok(credited.watched_ms >= 2900 && credited.watched_ms < 4500, JSON.stringify(credited));
  assert.deepEqual(credited, (await bia.levels()).ana);
  assert.deepEqual((await ana.ranking()).map(({ watched_ms, level }) => ({ watched_ms, level })), [credited]);
  await bia.sample(2, 1, 3000, anaProof);
  await new Promise((resolve) => setTimeout(resolve, 2000));
  await ana.sample(3, 2, 5000, biaProof); // A new playback segment after a pause.
  await bia.sample(3, 1, 120_000, anaProof); // Seek outside the elapsed time.
  assert.deepEqual((await ana.levels()).bia, credited);
  mutual = false;
  assert.deepEqual(await ana.levels(), {});
  console.log(`Local HTTP and PostgreSQL test passed: ${credited.watched_ms} ms credited to both clients.`);
  console.log("Initial level, pause, seek, duplicate and removed friendship verified.");
  }
} finally {
  globalThis.fetch = originalFetch;
  await server?.shutdown();
  await db.close();
}
