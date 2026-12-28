import assert from "node:assert/strict";
import { PGlite } from "@electric-sql/pglite";
import { readdirSync, readFileSync } from "node:fs";

const db = new PGlite();
try {
  await db.exec(
    `create role anon; create role authenticated; create role service_role bypassrls;
     create schema vault; create table vault.decrypted_secrets(name text, decrypted_secret text);`,
  );
  const dir = "social/supabase/migrations";
  for (const file of readdirSync(dir).filter((x) => x.endsWith(".sql")).sort()) {
    await db.exec(readFileSync(dir + "/" + file, "utf8"));
  }
  const scalar = async (sql, ...args) =>
    (await db.query("select " + sql + " as v", args)).rows[0].v;
  const ticket = (who) =>
    scalar("public.social_room_session($1,$1,null,$2)", who, '{"bia":"Bia"}');
  const a = await ticket("Ana"), b = await ticket("Bia"), c = await ticket("Caio");
  const b2 = await ticket("Bia");
  const run = (t, action, data = {}) =>
    scalar(
      "public.social_" + (action.startsWith("group_") ? "group" : "room") + "($1,$2,$3)",
      t, action, JSON.stringify({ inbox: true, ...data }),
    );
  await db.exec("set role anon");
  const group = (await run(a, "group_create", { name: "Cinema" })).selected;
  await run(a, "group_invite", { group, slug: "bia" });
  const first = await run(b, "poll");
  assert.ok(first.unread && first.inbox[0].active);
  const invite = first.inbox[0].id;
  assert.deepEqual((await run(c, "inbox_read", { ids: invite })).inbox, []);
  assert.ok((await run(b2, "poll")).unread);
  assert.equal((await run(b, "group_leave", { group, invite: crypto.randomUUID() })).error, "expired");
  const room = (await run(c, "create")).room;
  await run(c, "invite", { room, slug: "bia" });
  const delivery = await run(b, "inbox_read", { ids: invite });
  assert.ok(delivery.unread && delivery.inbox.length === 2);
  const quick = delivery.incoming[0].id;
  assert.equal((await run(b2, "inbox_read", { ids: [invite, quick].join(",") })).unread, false);
  assert.ok((await run(b, "poll")).incoming[0].read);
  assert.equal((await run(b, "accept", { id: quick })).room, room);
  await run(c, "leave", { room });
  assert.ok((await run(b, "group_accept", { group, invite })).groups[0].accepted);
  assert.equal((await run(b, "group_leave", { group, invite })).error, "expired");
  const live = (await run(a, "group_start", { group })).room;
  const silent = await run(b, "poll");
  assert.ok(live && !silent.unread && !silent.incoming);
  assert.equal(silent.inbox.length, 2);
  await run(a, "leave", { room: live });
  const expired = await run(b, "poll");
  assert.ok(!expired.unread && expired.inbox.every((n) => !n.active));
  await db.exec("reset role; insert into nuvio.inbox(id,recipient,actor) select gen_random_uuid(),'Bia','Test' from generate_series(1,55)");
  assert.equal((await run(b, "poll")).inbox.length, 50);
  console.log("Inbox isolation, multiple devices, stale invites, read race, expiry and retention OK");
} finally {
  await db.close();
}
