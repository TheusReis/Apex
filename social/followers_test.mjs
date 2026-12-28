// Real migrations and edge handler. All HTTP requests terminate in this fixture.
import { PGlite } from "@electric-sql/pglite";
import assert from "node:assert/strict";
import { readdirSync, readFileSync } from "node:fs";
Deno.env.set("SUPABASE_URL", "https://social.invalid");
Deno.env.set("SUPABASE_SERVICE_ROLE_KEY", "test");
Deno.env.set("TRAKT_CLIENT_ID", "test");
Deno.env.set("TMDB_READ_TOKEN", "test");
const { handle } = await import("./supabase/functions/social/index.ts");
const db = new PGlite();
const scalar = async (sql, args = []) => (await db.query("select " + sql + " as result", args)).rows[0].result;
const original = globalThis.fetch;
try {
  await db.exec("create role anon; create role authenticated; create role service_role bypassrls; create schema vault; create table vault.decrypted_secrets(name text,decrypted_secret text)");
  const dir = "social/supabase/migrations";
  for (const f of readdirSync(dir).filter(f => f.endsWith(".sql")).sort()) await db.exec(readFileSync(dir+"/"+f,"utf8"));
  const ticket = await scalar("social_room_session('1','ana',null,'{}')");
  const other = await scalar("social_room_session('2','bia',null,'{}')");
  const user = (key, slug) => ({ user: { ids: { trakt: key, slug }, username: slug } });
  let source = [user(2, "bia")], partial = false;
  globalThis.fetch = async (input, init) => {
    const req = new Request(input, init);
    const url = new URL(req.url);
    if (url.hostname === "api.trakt.tv") {
      if (url.pathname === "/users/settings") return Response.json(user(1, "ana"));
      assert.equal(url.pathname, "/users/me/followers");
      const i = Number(url.searchParams.get("page")) - 1;
      if (partial && i === 1) return new Response("", {status: 503});
      return Response.json(source.slice(i, i + 1), {
        headers: { "x-pagination-page-count": String(source.length), "x-pagination-item-count": String(source.length) },
      });
    }
    assert.equal(url.href, "https://social.invalid/rest/v1/rpc/social_followers");
    const body = await req.json();
    assert.equal(body.p_owner, "1");
    return Response.json(await scalar("public.social_followers($1,$2,$3)",
      [body.p_owner, body.p_checked, JSON.stringify(body.p_followers)]));
  };
  const sync = async () => {
    await new Promise((resolve) => setTimeout(resolve, 3));
    return handle(new Request("http://local", {
      method:"POST", headers:{"x-trakt-token":"mock"},
      body: JSON.stringify({action:"sync_followers",username:"ana",followers:{spoof:"fake"}}),
    }));
  };
  const inbox = (t = ticket, followers = true) => scalar("social_room($1,'poll',$2)",
    [t,JSON.stringify({inbox:true,followers})]);
  await db.exec("set role service_role");
  assert.equal((await sync()).status, 200);
  assert.deepEqual((await inbox()).inbox, []);
  source.push(user(3, "caio"));
  partial = true;
  assert.ok(!(await sync()).ok);
  assert.equal((await inbox()).unread, false);
  partial = false;
  assert.equal((await (await sync()).json()).changed, true);
  const first = await inbox();
  assert.ok(first.unread && first.inbox.length === 1);
  assert.equal(first.inbox[0].kind, "follow");
  assert.equal(first.inbox[0].slug, "caio");
  assert.equal(first.inbox[0].follower, "3");
  assert.equal((await inbox(ticket, false)).unread, false);
  assert.deepEqual((await inbox(ticket, false)).inbox, []);
  assert.deepEqual((await inbox(other)).inbox, []);
  assert.equal((await (await sync()).json()).changed, false);
  source[1] = user(3, "renamed");
  await sync();
  assert.equal((await inbox()).inbox[0].slug, "renamed");
  assert.equal((await inbox()).inbox.length, 1);
  await scalar("social_room($1,'inbox_read',$2)", [ticket, JSON.stringify({ids:first.inbox[0].id,followers:true})]);
  assert.equal((await inbox()).unread, false);
  source = [];
  await sync();
  assert.equal((await inbox()).inbox[0].slug, null);
  source = [user(3, "again")];
  await sync();
  assert.equal((await inbox()).inbox.length, 2);
  assert.equal(await scalar("social_followers('1','2000-01-01','{}')"), false);
  assert.equal((await inbox()).inbox[0].slug, "again");
  console.log("PASS follower baseline, multiple pages, partial failure, old clients, privacy, rename, read and refollow");
} finally {
  globalThis.fetch = original;
  await db.close();
}
