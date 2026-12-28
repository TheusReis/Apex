import assert from "node:assert/strict";
import { readFileSync, readdirSync } from "node:fs";
import { PGlite } from "@electric-sql/pglite";

const db = new PGlite();
try {
  await db.exec("create role anon;create role authenticated;create role service_role bypassrls;create schema vault;create table vault.decrypted_secrets(name text,decrypted_secret text)");
  const dir = "social/supabase/migrations";
  for (const file of readdirSync(dir).filter(f => f.endsWith(".sql")).sort()) {
    await db.exec(readFileSync(dir + "/" + file, "utf8"));
  }
  const val = async (sql, args = []) => (await db.query("select " + sql + " as v", args)).rows[0]?.v;
  await db.exec("set role service_role");
  for (const owner of ["a", "b"]) assert(await val("social_save($1,'{}','[]',true)", [owner]));
  const id = await val("social_avatar_prepare('a')");
  assert.equal(await val("social_avatar_commit('b',$1,'{}')", [id]), false);
  assert(await val("social_imagekit_commit('a',$1,'{}','example')", [id]));
  assert.equal(await val("social_avatar_prepare('a')"), null);
  const photo = () => val("social_read('a')->'prefs'->>'avatar'");
  assert.equal(await photo(), "r2:" + id);
  await assert.rejects(val("social_save('b',$1,'[]',false)", [{ avatar: "r2:" + id }]));
  await db.exec("update nuvio.social_avatars set created_at=now()-interval '1 minute'");
  const next = await val("social_avatar_prepare('a')");
  assert.equal(await photo(), "r2:" + id);
  assert(await val("social_avatar_commit('a',$1,'{}')", [next]));
  assert.equal(await photo(), "r2:" + next);
  assert.equal(await val("(select file_id from social_imagekit_due())"), "example");
  assert.equal(await val("social_avatar_cleanup('{}')"), id);
  await val("social_avatar_cleanup($1)", [[id, next]]);
  assert.equal(await val("(select count(*) from nuvio.social_avatars)"), 1);
  await assert.rejects(val("social_save('a',$1,'[]',false)", [{avatar: "r2:" + id}]));
  assert(await val("social_save('a','{}','[]',false)"));
  assert.equal(await val("social_avatar_cleanup('{}')"), next);
  await val("social_avatar_cleanup($1)", [[next]]);
  assert.equal(await val("(select count(*) from nuvio.social_avatars)"), 0);
  await db.exec("reset role;set role anon");
  await assert.rejects(val("social_avatar_prepare('a')"));
  console.log("PASS avatar ownership, replacement, cleanup and Trakt reset");
} finally { await db.close(); }
