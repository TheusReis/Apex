import { medalLevel, verifiedAwards, verifiedCatalog } from "./verified.ts";
import type { VerifiedCollection } from "./verified.ts";

function expect(actual: unknown, expected: unknown) {
  if (JSON.stringify(actual) !== JSON.stringify(expected)) {
    throw new Error(`Expected ${JSON.stringify(expected)}, got ${JSON.stringify(actual)}`);
  }
}

Deno.test("two distinct verified films earn silver and a larger roster removes Imperial", () => {
  const group: VerifiedCollection = {
    id: "42", name: "Saga",
    parts: Array.from({ length: 8 }, (_, i) => ({
      id: i + 1, key: `movie:${i + 1}`, title: String(i + 1), date: "2025-01-01",
    })),
  };
  const [award] = verifiedAwards([group], new Set(["movie:1", "movie:2"]), {});
  expect(award.level, 1);
  expect(award.count, 2);
  expect(medalLevel(8, 8, false), 6);
  expect(medalLevel(8, 9, false), 5);
});

Deno.test("a verified episode supplies a seal but cannot award an incomplete season", async () => {
  const data: Record<string, unknown> = {
    "tv/14?append_to_response=external_ids": {
      name: "Among Us", external_ids: { imdb_id: "tt14" },
      seasons: [{ season_number: 1, air_date: "2025-01-01" }],
    },
    "tv/14/season/1": { episodes: [
      { id: 99, episode_number: 1, name: "One", air_date: "2025-01-01" },
      { id: 100, episode_number: 2, name: "Two", air_date: "2025-01-02" },
      { id: 101, episode_number: 3, name: "Future", air_date: "9999-01-01" },
    ] },
  };
  const catalog = await verifiedCatalog(["tv:14:1:1"], (path) => Promise.resolve(data[path]));
  const [award] = verifiedAwards(catalog.groups, new Set(["tv:14:1:1"]), {});
  expect(catalog.aliases.tt14, "tv:14");
  expect(award.episodes, { episodeTotal: 2, episodeVerified: 1 });
  expect(award.level, 0);
  const [finished] = verifiedAwards(catalog.groups, new Set(["tv:14:1:1", "tv:14:1:2"]),
    { "tv:14:1:2": "2026-12-21T12:00:00Z" });
  expect(finished.level, 1);
  expect(finished.events.map((event) => event.rank), [1]);
});

Deno.test("production and broadcast order share one credit without changing verification", () => {
  const pilot = { key: "tv:2692:1:1", id: 1, title: "Pilot", season: 1, episode: 1, date: "2001-01-01" };
  const old = { ...pilot, key: "tv:2692:1:12", id: 2, episode: 12, title: "Failure to Communicate" };
  const aired = { ...old, key: "tv:2692:2:19", id: 3, season: 2, episode: 19 };
  for (const parts of [[pilot, old, aired], [pilot, aired], [pilot, old]]) {
    for (const history of [[old.key], [aired.key], [old.key, aired.key]]) {
      const keys = new Set([pilot.key, ...history]);
      const [award] = verifiedAwards([{ id: "series:tmdb:2692", name: "Show", parts }], keys,
        { [old.key]: "2025-01-01", [aired.key]: "2025-02-01" });
      expect(award.episodes, { episodeTotal: 2, episodeVerified: 2 });
      expect(award.count, award.total);
      expect([...keys], [pilot.key, ...history]);
      expect(award.group.parts.length, parts.length);
    }
  }
});

Deno.test("identical titles need a shared episode ID in other shows", () => {
  const a = { key: "tv:99:1:1", id: 1, title: "Pilot", season: 1, episode: 1, date: "2001-01-01" };
  const b = { ...a, key: "tv:99:2:1", season: 2 };
  for (const id of [1, 2]) {
    const [award] = verifiedAwards([{ id: "series:tmdb:99", name: "Show", parts: [a, { ...b, id }] }],
      new Set([b.key]), {});
    expect(award.episodes, { episodeTotal: id, episodeVerified: 1 });
  }
});
