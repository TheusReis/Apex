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
