import { PGlite } from "@electric-sql/pglite";
import assert from "node:assert/strict";
import { readdirSync, readFileSync } from "node:fs";
const db = new PGlite();
await db.exec(
  "create role anon; create role authenticated; create role service_role; create schema vault; create table vault.decrypted_secrets(name text, decrypted_secret text);",
);
const migrations = "social/supabase/migrations";
for (
  const file of readdirSync(migrations).filter((f) => f.endsWith(".sql")).sort()
) {
  await db.exec(readFileSync(migrations + "/" + file, "utf8"));
}
const val = async (sql) =>
  Object.values((await db.query("select " + sql)).rows[0])[0];
const save = (n, init) =>
  val(
    `social_save('a','{"share":true,"feed":true}','[{"id":"1","name":"Saga","completed":${n},"total":8}]',${init})`,
  );
assert.equal(await save(2, true), true);
assert.equal(await save(4, true), false);
assert.equal(await val("count(*) from nuvio.events"), 0);
await save(5, false);
await save(8, false);
// Verified awards superseded client-reported collection totals in 20261222010000.
assert.equal(await val("count(*) from nuvio.events"), 0);
assert.deepEqual(await val("social_read('a')->'verified'"), []);
assert.equal(await val("nuvio.rank_for(8,9)"), 5);
let ticket = await val("social_start('a','tt1',100)");
async function tick(seq, from, to, elapsed) {
  await db.exec(
    `update nuvio.sessions set last_seen=now()-interval '${elapsed} seconds'`,
  );
  return val(`social_tick('${ticket}',${seq},'[[${from},${to}]]')`);
}
assert.equal(await tick(1, 0, 89, 2), "invalid");
assert.equal(await tick(1, 0, 89, 89), "ok");
assert.equal(await tick(1, 0, 89, 89), "sequence");
assert.equal(await tick(2, 80, 89, 30), "ok");
assert.equal(await tick(3, 89, 90, 901), "expired");
ticket = await val("social_start('a','tt1',100)");
assert.equal(await tick(1, 88, 90, 899), "verified");
assert.equal(await val("social_read('a')->'verified'->>0"), "tt1");
assert.equal(await val("social_save('b','{}','[]',true)"), true);
assert.equal(await val("social_read('b')->'verified'->>0"), null);
ticket = await val("social_start('b','tt1',1000)");
assert.equal(await tick(1, 0, 899, 500), "ok");
assert.equal(await tick(2, 899, 900, 10), "verified");
const oldTicket = ticket;
ticket = await val("social_start('b','tt2',1000)");
await assert.rejects(val("social_tick('" + oldTicket + "',3,'[]')"));
await db.exec("set role anon");
await assert.rejects(val("social_start('b','tt3',60)"));
await assert.rejects(val("social_save('b','{}','[]',false)"));
await assert.rejects(val("social_tmdb_key()"));
await assert.rejects(val("social_read('a')"));
await assert.rejects(val("count(*) from nuvio.medals"));
await db.close();
console.log("Social SQL OK");
