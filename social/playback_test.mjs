// Run with the same permissions as test.mjs. No network or production credentials.
import assert from "node:assert/strict";
import { PGlite } from "@electric-sql/pglite";
import { readdirSync, readFileSync } from "node:fs";
Deno.env.set("SUPABASE_URL", "https://social.invalid");
Deno.env.set("SUPABASE_SERVICE_ROLE_KEY", "test");
Deno.env.set("TMDB_READ_TOKEN", "test");
Deno.env.set("SOCIAL_PAUSED", "false");
Deno.env.set("TRAKT_CLIENT_ID", "test");
const { handle } = await import("./supabase/functions/social/index.ts");
const db = new PGlite();
const original = globalThis.fetch;
const now = Date.now;
let catalogAge = 0;
Date.now = () => now() + catalogAge;
try {
  await db.exec(
    "create role anon; create role authenticated; create role service_role; create schema vault; create table vault.decrypted_secrets(name text,decrypted_secret text)",
  );
  const dir = "social/supabase/migrations/";
  for (
    const file of readdirSync(dir).filter((f) => f.endsWith(".sql")).sort()
  ) await db.exec(readFileSync(dir + file, "utf8"));
  const query = async (sql, args = []) =>
    (await db.query("select " + sql + " as result", args)).rows[0].result;
  const catalog = [10, 11];
  const released = "2001-01-01";
  globalThis.fetch = async (input, init) => {
    const req = new Request(input, init);
    const path = new URL(req.url).pathname;
    if (path === "/users/settings") {
      const token = req.headers.get("authorization");
      assert.ok(["Bearer A", "Bearer B"].includes(token));
      return Response.json({
        user: { username: "test", ids: { uuid: "same-account" } },
      });
    }
    if (path === "/3/collection/123") {
      return Response.json({
        name: "Test",
        parts: catalog.map((id) => ({ id, release_date: released })),
      });
    }
    if (/^\/3\/movie\/1[0-9]$/.test(path)) {
      return Response.json({ runtime: 1, release_date: released,
        belongs_to_collection: path.endsWith("/19") ? null : {id:123} });
    }
    const p = await req.json();
    switch (path) {
      case "/rest/v1/rpc/social_read":
        return Response.json(await query("social_read($1)", [p.who]));
      case "/rest/v1/rpc/social_save":
        return Response.json(
          await query("social_save($1,$2,$3,$4)", [
            p.who,
            p.prefs == null ? null : JSON.stringify(p.prefs),
            JSON.stringify(p.items),
            p.initial,
          ]),
        );
      case "/rest/v1/rpc/social_start":
        return Response.json(
          await query("social_start($1,$2,$3)", [p.who, p.media, p.seconds]),
        );
      default:
        throw Error(path);
    }
  };
  const client = (token) => async (action = "read", params = {}) => {
    const res = await handle(
      new Request("https://social.invalid/", {
        method: "POST",
        headers: { "x-trakt-token": token },
        body: JSON.stringify({ username: "test", action, ...params }),
      }),
    );
    assert.equal(res.status, 200, action);
    return res.json();
  };
  const a = client("A"), b = client("B");
  const tick = async (ticket, step, start, end, elapsedSeconds = 60) => {
    // Only the isolated fixture advances the database clock between samples.
    await db.query(
      "update nuvio.sessions set last_seen=clock_timestamp()-make_interval(secs => $2) where ticket=$1",
      [ticket, elapsedSeconds],
    );
    return query("social_tick($1,$2,$3)", [
      ticket,
      step,
      JSON.stringify([[start, end]]),
    ]);
  };
  assert.ok(
    (await a("activate", {
      prefs: { share: false, progress: false, feed: false },
    })).saved,
  );
  const offline = await a("start", { media: "tmdb:19" });
  assert.equal(await tick(offline.ticket, 1, 0, 20, 899), "ok");
  assert.equal(await tick(offline.ticket, 2, 20, 54, 901), "expired");
  await assert.rejects(tick(offline.ticket, 2, 20, 54), { code: "P0002" });
  const resumed = await b("start", { media: "tmdb:19" });
  assert.equal(await tick(resumed.ticket, 1, 20, 53), "ok");
  assert.equal(await tick(resumed.ticket, 2, 53, 54), "verified");
  console.log("Offline: 899s accepted, 901s expired, old progress retained, rejected segment excluded");
  const first = await a("start", { media: "tmdb:10" });
  assert.equal(first.seconds, 60);
  assert.equal(await tick(first.ticket, 1, 0, 30), "ok");
  const second = await b("start", { media: "tmdb:10" });
  assert.notEqual(first.ticket, second.ticket);
  await assert.rejects(tick(first.ticket, 2, 30, 54), { code: "P0002" });
  assert.equal(await tick(second.ticket, 1, 20, 53), "ok");
  assert.equal(await tick(second.ticket, 2, 53, 54), "verified");
  const items = [{ id: "123", name: "Test", completed: 2, total: 2 }];
  assert.ok((await b("sync", { items })).saved);
  // One verified film is shown in collection progress but earns no medal.
  const partial = await a("read", {includeCollectionItems:true});
  assert.equal(partial.verified.filter(k => k === "movie:10").length, 1);
  assert.equal(partial.collections[0].level, 0);
  assert.deepEqual(partial.medals, []);
  const next = await a("start", { media: "tmdb:11" });
  assert.equal(await tick(next.ticket, 1, 0, 53), "ok");
  assert.deepEqual((await b()).medals, []);
  assert.equal(await tick(next.ticket, 2, 53, 54), "verified");
  const result = (await b()).medals;
  assert.equal(result.length, 1);
  assert.equal(result[0].count, 2);
  assert.equal(result[0].seal, true);
  assert.equal(result[0].level, 1);
  assert.deepEqual((await a()).medals, result);
  const syncSaga = async (total) =>
    a("sync", { items: [{ id: "123", name: "Test", completed: 8, total }] });
  for (let id = 12; id <= 17; id++) catalog.push(id);
  catalogAge += 16 * 60_000;
  assert.ok((await syncSaga(8)).saved);
  for (let id = 12; id <= 17; id++) {
    const session = await b("start", { media: "tmdb:" + id });
    assert.equal(await tick(session.ticket, 1, 0, 54), "verified");
    const medal = (await a()).medals[0];
    assert.equal(medal.level, id === 17 ? 6 : Math.min(5, id - 10));
    assert.equal(medal.count, id - 9);
    assert.equal(medal.completed === medal.total, id === 17);
    assert.equal(medal.seal, true);
  }
  catalog.push(18);
  catalogAge += 16 * 60_000;
  assert.ok((await syncSaga(9)).saved);
  const revised = (await b()).medals[0];
  assert.equal(revised.level, 5);
  assert.equal(revised.total, 9);
  assert.equal(revised.count, 8);
  console.log("Imperial: 7/8 incomplete, 8/8 complete, 8/9 downgraded OK");
  console.log(
    "Playback A -> B: overlap, 53/60, 54/60, stale ticket, 2/2 seal, identical profiles OK",
  );
} finally {
  Date.now = now;
  globalThis.fetch = original;
  await db.close();
}
