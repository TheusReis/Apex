import assert from "node:assert/strict";
import { readFileSync, readdirSync } from "node:fs";
import { PGlite } from "@electric-sql/pglite";

const db = new PGlite();
try {
  await db.exec("create role anon; create role authenticated; create role service_role; create schema vault; create table vault.decrypted_secrets(name text, decrypted_secret text)");
  const dir = "social/supabase/migrations";
  for (const file of readdirSync(dir).filter((name) => name.endsWith(".sql")).sort()) {
    await db.exec(readFileSync(`${dir}/${file}`, "utf8"));
  }
  const value = async (sql, params = []) => (await db.query(`select ${sql} as result`, params)).rows[0].result;
  const uuid = (number) => `00000000-0000-0000-0000-${String(number).padStart(12, "0")}`;
  const room = uuid(1);
  const members = { ana: uuid(2), bia: uuid(3), cai: uuid(4), dan: uuid(5) };
  const media = "tv:8:2:3";
  await db.exec("insert into nuvio.profiles (owner) values ('ana'), ('bia'), ('cai'), ('dan')");
  const newTicket = (owner, friends, { roomId = room, title = media, previous = null } = {}) => value(
    "public.social_friendship_ticket($1,$2,$3,$4,$5,$6,$7)",
    [owner, roomId, members[owner], friends, title, 1800, previous],
  );
  const tickets = {
    ana: await newTicket("ana", ["bia", "cai", "dan"]),
    bia: await newTicket("bia", ["ana", "cai"]),
    cai: await newTicket("cai", ["ana", "bia"]),
    dan: await newTicket("dan", ["bia"]),
  };
  await db.exec("update nuvio.friendship_tickets set issued_at = now() - interval '1 minute'");
  const sample = (owner, seq, position, {
    segment = 1, ticket = tickets[owner].ticket, rate = 1, duration = 1_800_000,
    peers = Object.entries(tickets).filter(([peer]) => peer !== owner).map(([, session]) => session.proof),
  } = {}) => value("public.social_friendship_sample($1,$2,$3,$4,$5,$6,$7)", [
    ticket, seq, segment, position, rate, duration, peers,
  ]);
  const progress = (owner, targets) => value("public.social_friendship_read($1, $2)", [owner, targets]);
  const totals = () => value("(select jsonb_object_agg(friend_a || ':' || friend_b, watched_ms) from nuvio.friendship_levels)");

  assert.deepEqual(await progress("ana", ["bia"]), { bia: { level: 0, watched_ms: 0 } });
  assert.equal(await sample("ana", 1, 0, { ticket: tickets.ana.proof }), false);
  assert.equal(await sample("ana", 1, 0, { duration: 600_000 }), false);
  assert.equal(await sample("ana", 1, 1_801_000), false);
  assert.equal(await sample("ana", 1, 0, { rate: 3 }), false);
  for (const person of Object.keys(members)) assert.equal(await sample(person, 1, 0, { peers: [] }), true);
  assert.equal(await totals(), null);
  await db.exec("update nuvio.friendship_samples set sampled_at = now() - interval '15 seconds'");
  for (const person of Object.keys(members)) {
    // The same room and title do not count until both sides have exchanged their proof.
    await sample(person, 2, 15_000, person === "ana" ? {} : { peers: [] });
  }
  assert.equal(await totals(), null);
  await db.exec("update nuvio.friendship_samples set sampled_at = now() - interval '15 seconds', interval_start = null");
  for (const person of Object.keys(members)) await sample(person, 3, 30_000);
  assert.equal(await totals(), null);
  await db.exec("update nuvio.friendship_samples set sampled_at = now() - interval '15 seconds', interval_start = null");
  for (const person of Object.keys(members)) assert.equal(await sample(person, 4, 45_000), true);
  const together = await totals();
  assert.deepEqual(Object.keys(together).sort(), ["ana:bia", "ana:cai", "bia:cai"]);
  for (const elapsed of Object.values(together)) assert.ok(elapsed >= 14_000 && elapsed <= 17_000);
  const firstTitle = await value(`(select jsonb_build_object('watched_ms', watched_ms, 'completed', completed,
    'coverage', coverage::text) from nuvio.friendship_titles where friend_a = 'ana' and friend_b = 'bia' and media = 'tv:8:2:3')`);
  assert.equal(firstTitle.watched_ms, together["ana:bia"]);
  assert.equal(firstTitle.completed, false);
  assert.match(firstTitle.coverage, /^\{\[\d+,\d+\)\}$/);
  assert.equal(await value("nuvio.friendship_title_completed('{[0,96000)}',100000)"), true);
  assert.equal(await value("nuvio.friendship_title_completed('{[0,90000),[97000,100000)}',100000)"), false);
  assert.deepEqual((await progress("ana", ["bia"])).bia, (await progress("bia", ["ana"])).ana);
  assert.deepEqual(await progress("dan", []), {});

  await sample("bia", 4, 60_000);
  await sample("ana", 5, 45_001, { segment: 2 });
  const nextEpisode = await newTicket("cai", ["ana", "bia"], { title: "tv:8:2:4", previous: tickets.cai.ticket });
  assert.notEqual(nextEpisode.proof, tickets.cai.proof);
  await sample("cai", 1, 50_000, { ticket: nextEpisode.ticket });
  assert.deepEqual(await totals(), together);
  await db.exec("update nuvio.friendship_samples set sampled_at = now() - interval '15 seconds', interval_start = null");
  await sample("ana", 6, 60_001, { segment: 3 });
  await sample("bia", 5, 95_000); // Seek rather than advancing by about 15 seconds.
  assert.deepEqual(await totals(), together);
  const otherTicket = await newTicket("ana", ["bia"], { roomId: uuid(20), previous: tickets.ana.ticket });
  assert.notEqual(otherTicket.proof, tickets.ana.proof);
  assert.equal(await sample("ana", 1, 0, { ticket: otherTicket.ticket }), false);
  await db.exec("update nuvio.friendship_samples set sampled_at = now() - interval '40 seconds', interval_start = null");
  assert.equal(await sample("ana", 7, 95_000, { segment: 4 }), true);
  assert.deepEqual(await totals(), together);

  await sample("bia", 6, 95_000, { segment: 4 });
  await db.exec(`update nuvio.friendship_samples set sampled_at = now() - interval '15 seconds',
    interval_start = null where owner in ('ana', 'bia');
    update nuvio.friendship_levels set credited_until = now() - interval '20 seconds'
    where friend_a = 'ana' and friend_b = 'bia'`);
  const renewed = await newTicket("ana", ["bia", "cai"], { previous: tickets.ana.ticket });
  assert.equal(renewed.proof, tickets.ana.proof);
  assert.equal(await sample("ana", 1, 110_000, { segment: 4, ticket: renewed.ticket }), true);
  assert.equal(await sample("bia", 7, 110_000, { segment: 4 }), true);
  const afterRenewal = await totals();
  assert.ok(afterRenewal["ana:bia"] - together["ana:bia"] >= 14_000);
  await sample("ana", 8, 120_000, { segment: 4 });
  assert.deepEqual(await totals(), afterRenewal);
  assert.equal(await value("(select watched_ms from nuvio.friendship_titles where friend_a = 'ana' and friend_b = 'bia')"),
    afterRenewal["ana:bia"]);

  const rank = (viewer, owner) => value("public.social_friendship_ranking($1, $2)", [viewer, owner]);
  assert.equal((await rank("ana", "ana"))[0].peer, "bia");
  assert.equal(await rank("dan", "ana"), null);
  await db.exec(`update nuvio.profiles set preferences = '{"share":true,"progress":true}' where owner in ('ana','bia')`);
  assert.deepEqual((await rank("dan", "ana")).map((entry) => entry.peer), ["bia"]);

  for (const [ms, level] of [[17_999_000, 0], [18_000_000, 1], [342_000_000, 19], [360_000_000, 20], [400_000_000, 20]]) {
    await db.query("update nuvio.friendship_levels set watched_ms = $1 where friend_a = 'ana' and friend_b = 'bia'", [ms]);
    assert.deepEqual((await progress("ana", ["bia"])).bia, { level, watched_ms: ms });
  }
  await db.exec("set role authenticated");
  await assert.rejects(progress("ana", ["bia"]), /permission denied/);
  await assert.rejects(rank("ana", "ana"), /permission denied/);
  await assert.rejects(newTicket("ana", ["bia"]), /permission denied/);
  assert.equal(await sample("ana", 1, 0, { ticket: uuid(99) }), false);
  assert.equal(await sample("ana", 1, 110_000, { segment: 4, ticket: renewed.ticket }), true);
  console.log("Friendship levels and joint playback passed");
} finally {
  await db.close();
}
