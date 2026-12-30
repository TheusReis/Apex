export const released = (date: string | undefined) =>
  !!date && date <= new Date().toISOString().slice(0, 10);

type Part = {
  key: string;
  id: number;
  title: string;
  date: string;
  poster?: string;
  backdrop?: string;
  season?: number;
  episode?: number;
};

export type VerifiedCollection = {
  id: string;
  name: string;
  artwork?: string;
  imdb?: string;
  genres?: string[];
  parts: Part[];
};

type Tmdb = (path: string) => Promise<any>;

export function medalLevel(completed: number, total: number, series: boolean) {
  if (series && total === 1 && completed === 1) return 1;
  if (total === 0) return 0;
  if (total <= 8) return completed === 8 ? 6 : Math.max(0, Math.min(5, completed - 1));
  return Math.floor(completed * 6 / total);
}

async function readInBatches<T, R>(items: T[], fetch: (item: T) => Promise<R>) {
  const values: R[] = [];
  for (let start = 0; start < items.length; start += 6) {
    const batch = await Promise.allSettled(items.slice(start, start + 6).map(fetch));
    for (const result of batch) {
      if (result.status === "rejected") throw result.reason;
      values.push(result.value);
    }
  }
  return values;
}

export async function verifiedCatalog(keys: string[], tmdb: Tmdb) {
  const movies = keys.filter((key) => /^movie:\d+$/.test(key));
  const shows = [...new Set(keys.filter((key) => /^tv:\d+:\d+:\d+$/.test(key))
    .map((key) => key.split(":")[1]))];
  const aliases: Record<string, string> = {};
  const films = await readInBatches(movies, async (key) => {
    const movie = await tmdb("movie/" + key.slice(6));
    if (movie.imdb_id) aliases[movie.imdb_id] = key;
    return movie.belongs_to_collection?.id as number | undefined;
  });
  const groups = await readInBatches([...new Set(films.filter((id): id is number => !!id))],
    async (id): Promise<VerifiedCollection> => {
      const group = await tmdb("collection/" + id);
      return {
        id: String(id),
        name: group.name,
        artwork: group.backdrop_path ?? group.poster_path,
        parts: group.parts.filter((part: any) => released(part.release_date)).map((part: any) => ({
          key: "movie:" + part.id, id: part.id, title: part.title, date: part.release_date,
          poster: part.poster_path, backdrop: part.backdrop_path,
        })),
      };
    });
  const series = await readInBatches(shows, async (id): Promise<VerifiedCollection> => {
    const show = await tmdb("tv/" + id + "?append_to_response=external_ids");
    const imdb = show.external_ids?.imdb_id;
    if (imdb) aliases[imdb] = "tv:" + id;
    const seasons = show.seasons.filter((season: any) =>
      season.season_number > 0 && released(season.air_date)
    );
    const parts: Part[][] = await readInBatches(seasons, async (season: any) => {
      const data = await tmdb("tv/" + id + "/season/" + season.season_number);
      return data.episodes.filter((ep: any) => released(ep.air_date)).map((ep: any) => ({
        key: "tv:" + id + ":" + season.season_number + ":" + ep.episode_number,
        id: ep.id, title: ep.name, date: ep.air_date, season: season.season_number,
        episode: ep.episode_number, poster: season.poster_path ?? show.poster_path,
        backdrop: ep.still_path ?? show.backdrop_path,
      }));
    });
    return {
      id: "series:tmdb:" + id, imdb, name: show.name,
      artwork: show.backdrop_path ?? show.poster_path,
      genres: show.genres?.map((genre: any) => genre.name),
      parts: parts.flat(),
    };
  });
  return { aliases, groups: [...groups, ...series] };
}

export function verifiedAwards(
  groups: VerifiedCollection[],
  keys: Set<string>,
  verifiedAt: Record<string, string>,
) {
  return groups.map((group) => {
    const episodic = group.id.startsWith("series:");
    const catalog = [...new Map(group.parts.map((part) => [part.key, part])).values()];
    const aliases = new Map<string, string>();
    if (episodic) {
      // Failure to Communicate appears in both production and broadcast order.
      if (group.id === "series:tmdb:2692" || group.imdb === "tt0273855") {
        const prefix = group.id.replace("series:tmdb:", "tv:");
        const old = prefix + ":1:12";
        const aired = prefix + ":2:19";
        if (catalog.some(p => p.key === aired)) aliases.set(old, aired);
        else if (catalog.some(p => p.key === old)) aliases.set(aired, old);
      }
      const identities = new Map<number, string>();
      for (const part of catalog) {
        if (!(part.id > 0)) continue;
        const first = identities.get(part.id);
        if (!first) identities.set(part.id, aliases.get(part.key) ?? part.key);
        else if (first !== part.key && !aliases.has(part.key)) aliases.set(part.key, first);
      }
    }
    const parts = catalog.filter(part => !aliases.has(part.key));
    const credit = new Map<string, string>();
    for (const part of parts) if (keys.has(part.key)) credit.set(part.key, part.key);
    for (const [alias, target] of aliases) {
      if (!keys.has(alias)) continue;
      const prior = credit.get(target);
      if (!prior || (verifiedAt[alias] && (!verifiedAt[prior] || verifiedAt[alias] < verifiedAt[prior]))) {
        credit.set(target, alias);
      }
    }
    const units = new Map<number, Part[]>();
    for (const part of parts) {
      const id = part.season ?? part.id;
      units.set(id, [...(units.get(id) ?? []), part]);
    }
    const completed = [...units.values()].filter((unit) => unit.every((part) => credit.has(part.key)));
    const total = units.size;
    const count = completed.length;
    const level = medalLevel(count, total, episodic);
    const dates = completed.map((unit) =>
      unit.map((part) => verifiedAt[credit.get(part.key)!]).filter(Boolean).sort().at(-1)
    ).sort((a, b) => (a ?? "").localeCompare(b ?? ""));
    const events = [];
    for (let i = 0; i < dates.length; i++) {
      const happened = dates[i];
      const rank = medalLevel(i + 1, total, episodic);
      if (happened && rank > medalLevel(i, total, episodic)) {
        events.push({ name: group.name, collection: group.id, rank, happened });
      }
    }
    return {
      collection: group.id, name: group.name, count, total, completed: count, level,
      seal: level > 0, episodes: episodic
        ? { episodeTotal: parts.length, episodeVerified: parts.filter((part) => credit.has(part.key)).length }
        : {},
      events, group: { ...group, parts: catalog },
    };
  });
}
