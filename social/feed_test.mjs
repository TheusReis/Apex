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
  await db.exec(`insert into nuvio.profiles(owner,preferences) values
    ('a','{}'),('b','{"share":true,"feed":true,"progress":true}'),('c','{"share":false,"feed":true}'),('d','{"share":true,"feed":true}');
    insert into nuvio.friendship_trakt_identities(trakt_id,owner,slug) values(2,'b','bia');
    insert into nuvio.progress(owner,film,duration,verified,verified_at)
      values('b','movie:1',100,true,now()),('b','movie:2',100,true,now())`);
  const ticket = await scalar(`social_room_session('1','ana',null,'{"bia":"2","caio":"c"}')`);
  const poll = (feed, t = ticket) => scalar("social_room_poll($1,$2)", [t,JSON.stringify({feed})]);
  let auth = 0, following = 0, checks = 0, sql = 0, access = 200;
  globalThis.fetch = async (input, init) => {
    const req = new Request(input,init);
    const path = new URL(req.url).pathname;
    if (path === "/users/settings") { auth++; return Response.json({ user: {username:"ana",ids:{uuid:"a"}} }); }
    if (path === "/users/me/following") {
      following++;
      return Response.json(["bia","caio","dan"].map((slug,i) => ({user:{ids:{slug,uuid:"bcd"[i]}}})));
    }
    if (path.endsWith("/history")) {
      checks++;
      const status = path.includes("/dan/") ? 403 : access;
      return status === 200 ? Response.json([]) : new Response(null,{status});
    }
    if (path.startsWith("/3/movie/")) return Response.json({belongs_to_collection:{id:55}});
    if (path === "/3/collection/55") return Response.json({name:"Saga",parts:[1,2].map(id=>({id,release_date:"2001-01-01"}))});
    if (path.endsWith("/social_feed_batch")) {
      sql++;
      const {p_targets} = await req.json();
      assert(!p_targets.dan && !p_targets.stranger);
      return Response.json(await scalar("social_feed_batch($1)",[JSON.stringify(p_targets)]));
    }
    throw Error(path);
  };
  const run = (opts={}) => handle(new Request("https://social.invalid",{
    method:"POST",headers:{"x-trakt-token":"test"},
    body: JSON.stringify({action:"feed_events",username:"ana",slugs:["bia","caio","dan","stranger"],page:1,...opts}),
  }));
  await db.exec("set role service_role");
  assert.equal(await scalar("social_feed_active('b')"),true);
  const first = (await (await run()).json()).results;
  assert.deepEqual([auth,following,checks,sql],[1,1,3,1]);
  assert.equal(first.bia.events.length,1);
  assert.equal(first.bia.events[0].name,"Saga");
  assert.deepEqual(Object.keys(first.bia).sort(),["events","revision"]);
  for (const key of ["caio","dan","stranger"]) assert.deepEqual(first[key].events,[]);
  const revisions = {bia:first.bia.revision,caio:"-"};
  assert.deepEqual((await (await run({revisions})).json()).results.bia,{revision:revisions.bia,same:true});
  assert.equal(checks,6);
  access=403;
  assert.deepEqual((await (await run({revisions})).json()).results.bia.events,[]);
  access=503;
  assert.equal((await (await run({revisions})).json()).results.bia,undefined);
  assert.equal((await run({slugs:Array(11).fill("bia")})).status,400);
  assert.equal((await run({username:"another"})).status,403);
  assert.equal((await run({slugs:["../private"]})).status,400);
  await db.exec("set role anon");
  await assert.rejects(scalar("social_feed_batch('{}')"));
  await assert.rejects(scalar("social_feed_active('b')"));
  assert.equal((await poll({},crypto.randomUUID())).error,"session");
  assert.deepEqual((await poll({...revisions,dan:"-"})).feedChanged,[]);
  await db.exec("reset role; insert into nuvio.progress(owner,film,duration) values('b','movie:3',60)");
  assert.deepEqual((await poll(revisions)).feedChanged,[]);
  await db.exec("update nuvio.progress set verified=true where film='movie:3'");
  assert.deepEqual((await poll(revisions)).feedChanged,["bia"]);
  access=200;
  await db.exec("update nuvio.profiles set preferences=preferences-'progress' where owner='b'");
  const limited = (await (await run({revisions})).json()).results.bia;
  assert.equal(limited.revision,null);
  assert.equal(limited.events.length,1);
  assert.deepEqual((await poll({bia:"-"})).feedChanged,[]);
  await db.exec("update nuvio.profiles set preferences='{}' where owner='b'");
  assert.deepEqual((await (await run({revisions})).json()).results.bia,{events:[],revision:"-"});
  assert.deepEqual((await poll({bia:"-"})).feedChanged,[]);
  console.log("PASS feed batch, privacy, stale and changed revisions, ticket scope");
} finally {
  globalThis.fetch = original;
  await db.close();
}
