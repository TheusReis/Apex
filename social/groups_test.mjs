import assert from "node:assert/strict";
import { readdirSync, readFileSync } from "node:fs";
import { PGlite } from "@electric-sql/pglite";
const db = new PGlite();
try {
  await db.exec(
    `create role anon; create role authenticated; create role service_role;
    create schema vault; create table vault.decrypted_secrets(name text, decrypted_secret text);`,
  );
  const dir = "social/supabase/migrations";
  for (
    const file of readdirSync(dir).filter((x) => x.endsWith(".sql")).sort()
  ) {
    if (file === "20261228150000_social_group_remove_member.sql") {
      await db.exec(
        `insert into nuvio.watch_groups(owner,name) values ('legacy','Existing');
        insert into nuvio.watch_members
          select id,'legacy','Creator',true from nuvio.watch_groups where owner='legacy'
          union all select id,'guest','Guest',true from nuvio.watch_groups where owner='legacy'`,
      );
    }
    await db.exec(readFileSync(dir + "/" + file, "utf8"));
  }
  const scalar = async (sql, ...args) =>
    (await db.query("select " + sql + " as v", args)).rows[0].v;
  assert.equal(
    await scalar(
      "(select count(distinct member_id)::int from nuvio.watch_members)",
    ),
    2,
  );
  const ticket = (name, friends = {}) =>
    scalar(
      "public.social_room_session($1,$1,null,$2)",
      name,
      JSON.stringify(friends),
    );
  const a = await ticket("Ana", { bia: "Bia", "bia-trakt": "Bia" }),
    b = await ticket("Bia", { caio: "Caio", "caio-slug": "Caio" }),
    c = await ticket("Caio");
  const creator = await ticket("Ana", { caio: "Caio" });
  await db.exec("set role anon");
  const room = (t, action, data = {}) =>
    scalar("public.social_room($1,$2,$3)", t, action, JSON.stringify(data));
  let group;
  const act = (t, action, data = {}) =>
    scalar(
      "public.social_group($1,$2,$3)",
      t,
      "group_" + action,
      JSON.stringify({ group, ...data }),
    );
  assert.equal((await act(crypto.randomUUID(), "list")).error, "session");
  assert.equal((await act(a, "create", { name: "  " })).error, "name");
  group = (await act(a, "create", { name: "Cinema" })).selected;
  assert.ok(group);
  assert.equal((await act(a, "invite", { slug: "caio" })).error, "friend");
  await act(a, "invite", { slug: "bia" });
  assert.equal((await act(a, "invite", { slug: "bia-trakt" })).error, "member");
  const pending = (await act(a, "list")).groups[0].members.find((x) =>
    !x.accepted
  );
  assert.deepEqual(pending.aliases.sort(), ["bia", "bia-trakt"]);
  await act(a, "cancel", { slug: "bia" });
  assert.equal((await act(b, "list")).groups.length, 0);
  await db.exec(
    "reset role; update nuvio.room_limits set last_sent=now()-interval '1 minute'; set role anon",
  );
  await act(a, "invite", { slug: "bia" });
  assert.equal((await act(b, "list")).groups[0].members, null);
  assert.equal((await act(b, "start")).error, "membership");
  await act(b, "accept");
  const members = (await act(a, "list")).groups[0].members;
  const reserve = (t) => scalar("public.social_group_photo_prepare($1,$2)", t, group);
  const commit = (t, key) =>
    scalar("public.social_group_photo_commit($1,$2,'tt123',$3,'imagekit-file')", t, group, key);
  await assert.rejects(reserve(a));
  await db.exec("reset role; set role service_role");
  assert.equal(await reserve(b), null);
  const key = await reserve(a);
  assert.ok(key);
  assert.equal(await reserve(a), null);
  assert.equal(await commit(b, key), false);
  assert.equal(await commit(a, key), true);
  assert.equal(await commit(a, key), false);
  assert.equal((await act(b, "list")).groups[0].picture, "r2:" + key);
  assert.equal((await act(a, "appearance", { picture: "r2:" + crypto.randomUUID() })).error, "appearance");
  assert.equal((await act(a, "appearance", { picture: "r2:" + key, cover: "tt1" })).groups[0].picture, "r2:" + key);
  assert.equal(await scalar("(select count(*)::int from social_imagekit_due() where object_id=$1)", key), 0);
  await act(a, "appearance", {picture: ""});
  assert.equal(await scalar("(select count(*)::int from social_imagekit_due() where object_id=$1)", key), 1);
  await db.exec("reset role; set role anon");
  const appearance = { cover: "tt0816692", picture: "avatar:catalog-3" };
  assert.equal((await act(b, "appearance", appearance)).error, "owner");
  assert.equal((await act(a, "appearance", {cover:"https://example.org/image.jpg"})).error, "appearance");
  assert.equal((await act(a, "appearance", {picture:"../local.jpg"})).error, "appearance");
  assert.equal((await act(a, "appearance", appearance)).groups[0].cover, appearance.cover);
  assert.equal((await act(b, "list")).groups[0].picture, appearance.picture);
  assert.equal((await act(a, "appearance", {cover:"/still-x.jpg",picture:"/still-y.png"})).groups[0].picture, "/still-y.png");
  assert.equal((await act(a, "appearance", {cover:"",picture:""})).groups[0].cover, null);
  const target = { memberId: members.find((m) => !m.owner).memberId };
  assert.ok(target.memberId);
  assert.equal(members.find((m) => m.owner).memberId, null);
  assert.ok((await act(b, "list")).groups[0].members.every((m) => !m.memberId));
  assert.equal((await act(b, "remove_member", target)).error, "owner");
  assert.equal((await act(c, "remove_member", target)).error, "membership");
  assert.equal(
    (await act(b, "invite", { slug: "caio" })).groups[0].members.length,
    3,
  );
  assert.equal((await act(b, "cancel", { slug: "caio" })).error, "owner");
  assert.equal((await act(c, "invite", { slug: "ana" })).error, "membership");
  const title = { kind: "movie", media: "tt123", name: "Filme" };
  await act(b, "add", title);
  assert.equal((await act(a, "list")).groups[0].titles[0].name, title.name);
  assert.equal((await act(c, "remove", title)).error, "membership");
  await act(a, "remove", title);
  assert.equal((await act(b, "list")).groups[0].titles, null);
  await act(b, "add", title);
  const live = await act(a, "start");
  assert.ok(live.room);
  assert.equal((await room(a, "suggest", { room: live.room, title: "Duna" })).error, "active");
  assert.equal((await room(a, "handoff", { room: live.room, seat: "x" })).error, "active");
  assert.equal((await room(a, "poll")).members[0].seat, undefined);
  assert.equal((await act(c, "join")).error, "membership");
  assert.equal((await act(b, "start")).error, "active");
  assert.equal((await act(a, "leave")).error, "active");
  assert.equal((await room(b, "poll")).incoming, null);
  assert.equal((await act(b, "join")).room, live.room);
  await act(c, "accept");
  assert.equal((await act(c, "join")).room, live.room);
  const data = { room: live.room, playback: "ABCDEF", title: "Filme" };
  await room(a, "publish", data);
  assert.equal((await room(b, "poll")).playback, data.playback);
  const progress = { ...data, ...title, position: "58000", video: "tt123", duration: "168000" };
  assert.equal((await act(b, "progress", progress)).error, "host");
  assert.deepEqual(await act(a, "progress", progress), {});
  const caio = (await act(a, "list")).groups[0].members.find((m) =>
    m.name === "Caio"
  );
  await act(a, "remove_member", { memberId: caio.memberId });
  assert.equal(
    (await act(b, "invite", { slug: "caio" })).error,
    "reinvite_owner",
  );
  assert.deepEqual((await act(b, "list")).groups[0].removedFriends, [
    "caio",
    "caio-slug",
  ]);
  const kicked = await room(c, "poll");
  assert.equal(kicked.room, null);
  assert.equal(kicked.removedRoom, live.room);
  assert.equal((await room(b, "poll")).playback, data.playback);
  assert.equal((await act(c, "list")).groups.length, 0);
  await db.exec(
    "reset role; update nuvio.room_people set last_join=null; set role anon",
  );
  assert.equal((await room(c, "join", { code: live.code })).error, "removed");
  await room(a, "leave", data);
  assert.equal((await room(b, "poll")).room, live.room);
  await room(b, "leave", data);
  const saved = (await act(b, "list")).groups[0];
  assert.equal(saved.progress.position, "58000");
  assert.equal(saved.progress.duration, "168000");
  assert.equal(saved.room, null);
  assert.equal(saved.members.length, 2);
  assert.equal(saved.titles.length, 1);
  assert.equal((await act(a, "progress", progress)).error, "host");
  await db.exec(
    "reset role; update nuvio.watch_groups set last_start=now()-interval '1 minute'; set role anon",
  );
  const next = await act(b, "start");
  assert.ok(next.room && next.room !== live.room);
  assert.equal(
    (await act(b, "invite", { slug: "caio-slug" })).error,
    "reinvite_owner",
  );
  assert.equal(
    (await room(b, "invite", { room: next.room, slug: "caio" })).error,
    "removed",
  );
  await db.exec(
    "reset role; update nuvio.room_people set last_join=null; set role anon",
  );
  assert.equal((await room(c, "join", { code: next.code })).error, "removed");
  assert.equal((await room(a, "poll")).incoming, null);
  assert.equal((await act(a, "join")).room, next.room);
  await room(b, "publish", { ...data, room: next.room });
  await act(a, "remove_member", target);
  const promoted = await room(a, "poll");
  assert.equal(promoted.host, true);
  assert.equal(promoted.transferred, true);
  assert.equal(promoted.playback, data.playback);
  assert.equal((await room(b, "poll")).removedRoom, next.room);
  await room(a, "leave", { room: next.room });
  await db.exec(
    "reset role; update nuvio.watch_groups set last_start=null; update nuvio.room_limits set last_sent=now()-interval '1 minute'; set role anon",
  );
  await act(a, "invite", { slug: "bia" });
  await act(b, "accept");
  target.memberId = (await act(a, "list")).groups[0].members.find((m) =>
    !m.owner
  ).memberId;
  const last = await act(a, "start");
  await db.exec("reset role; update nuvio.room_limits set last_sent=now()-interval '1 minute'; set role anon");
  await room(a, "invite", { room: last.room, slug: "bia" });
  const invite = (await room(b, "poll")).incoming[0];
  const updated = (await act(a, "remove_member", target)).groups[0];
  assert.equal(updated.members.length, 1);
  assert.equal(updated.progress.position, "58000");
  assert.equal(updated.titles.length, 1);
  assert.equal((await act(b, "list")).groups.length, 0);
  assert.equal((await act(b, "join")).error, "membership");
  assert.equal((await room(b, "accept", { id: invite.id })).error, "expired");
  await room(a, "leave", { room: last.room });
  await db.exec(
    "reset role; update nuvio.room_limits set last_sent=now()-interval '1 minute'; set role anon",
  );
  await act(a, "invite", { slug: "bia" });
  await act(b, "accept");
  assert.equal((await act(a, "remove_member", target)).error, "missing_member");
  assert.equal((await act(b, "list")).groups.length, 1);
  const resetLimits = () =>
    db.exec(
      "reset role; update nuvio.room_limits set last_sent=now()-interval '1 minute'; set role anon",
    );
  await resetLimits();
  const other = (await act(b, "create", { name: "Outro grupo" })).selected;
  assert.equal(
    (await act(b, "invite", { group: other, slug: "caio" })).groups.find((g) =>
      g.id === other
    ).members.length,
    2,
  );
  await act(b, "leave", { group: other });
  await act(creator, "invite", { slug: "caio" });
  await act(creator, "cancel", { slug: "caio" });
  assert.equal(
    (await act(b, "invite", { slug: "caio" })).error,
    "reinvite_owner",
  );
  await resetLimits();
  await act(creator, "invite", { slug: "caio" });
  await act(c, "leave");
  assert.equal(
    (await act(b, "invite", { slug: "caio" })).error,
    "reinvite_owner",
  );
  await resetLimits();
  await act(creator, "invite", { slug: "caio" });
  assert.equal((await act(c, "accept")).groups[0].accepted, true);
  assert.equal((await act(b, "list")).groups[0].removedFriends, null);
  await act(c, "leave");
  assert.equal(
    (await act(b, "invite", { slug: "caio" })).groups[0].members.length,
    3,
  );
  await act(c, "accept");
  const returning = (await act(a, "list")).groups[0].members.find((m) =>
    m.name === "Caio"
  );
  await act(a, "remove_member", { memberId: returning.memberId });
  await act(b, "leave");
  assert.equal((await act(b, "list")).groups.length, 0);
  await act(a, "leave");
  assert.equal((await act(a, "list")).groups.length, 0);
  await db.exec("reset role");
  assert.equal(
    await scalar("(select count(*)::int from nuvio.watch_removals)"),
    0,
  );
  await db.exec("set role anon");
  const lobby = await room(a, "create");
  assert.ok(lobby.host);
  const guest = await room(b, "join", { code: lobby.code });
  const id = lobby.room;
  const seat = guest.members.find((m) => m.self).seat;
  assert.ok(seat);
  const option = (await room(a, "suggest", { room: id, title: "Duna" }))
    .members.find((m) => m.self).option;
  assert.ok(option);
  assert.equal((await room(b, "suggest", { room: id, title: " dUna " })).error, "duplicate");
  assert.equal((await room(b, "suggest", { room: id, title: "" })).error, "suggestion");
  assert.equal((await room(c, "vote", { room: id, option })).error, "expired");
  const vote = () => room(b, "vote", { room: id, option });
  assert.equal((await vote()).members[0].selected, true);
  assert.equal((await vote()).members[0].votes, 1);
  const hostView = (await room(a, "poll")).members;
  assert.ok(hostView.every((member) => !member.selected));
  assert.equal(hostView[0].votes, 1);
  const otherOption = (await room(b, "suggest", { room: id, title: "Alien" })).members[1].option;
  const changed = await room(b, "vote", { room: id, option: otherOption });
  assert.deepEqual(changed.members.map((member) => member.votes), [0, 1]);
  assert.equal((await room(b, "vote", { room: id, option: "" })).members[0].votes, 0);
  await vote();
  assert.equal((await room(a, "suggest", { room: id, title: "Outro" })).members[0].votes, 0);
  assert.equal((await vote()).error, "stale");
  assert.equal((await room(b, "handoff", { room: id, seat })).error, "host");
  assert.equal((await room(a, "handoff", { room: id, seat: "missing" })).error, "stale");
  assert.equal((await room(a, "handoff", { room: id, seat })).host, false);
  assert.ok((await room(b, "poll")).host);
  const publish = { room: id, playback: "K7M2QX" };
  assert.equal((await room(a, "publish", publish)).error, "host");
  assert.equal((await room(b, "publish", publish)).playback, publish.playback);
  assert.equal((await vote()).error, "active");
  assert.equal((await room(b, "handoff", { room: id, seat })).error, "active");
  await room(b, "leave", { room: id });
  assert.equal((await room(a, "create")).members[0].suggestion, null);
  console.log("Group lifecycle, access, playback and quick room OK");
} finally {
  await db.close();
}
