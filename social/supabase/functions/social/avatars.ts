type Rpc = (name: string, args: Record<string, unknown>) => Promise<any>;
export function avatarConfig() {
  const origin = Deno.env.get("IMAGEKIT_URL_ENDPOINT")?.trim().replace(/\/$/, "");
  const privateKey = Deno.env.get("IMAGEKIT_PRIVATE_KEY")?.trim();
  if (!privateKey || !origin || !/^https:\/\/ik\.imagekit\.io\/[A-Za-z0-9_-]+$/.test(origin)) return;
  return { origin, privateKey };
}
type Config = NonNullable<ReturnType<typeof avatarConfig>>;

// Accept only the opaque 256px VP8 frames produced by the desktop encoder.
// Reject extra metadata, oversized frame counts, long animations and malformed containers.
export function unpackAvatar(input: unknown): Uint8Array | undefined {
  if (typeof input !== "string" || input.length > 666668) return;
  try {
    const b = Uint8Array.from(atob(input), c => c.charCodeAt(0));
    const view = new DataView(b.buffer);
    const tag = (p: number) => String.fromCharCode(...b.subarray(p, p + 4));
    const u32 = (p: number) => view.getUint32(p, true);
    const u24 = (p: number) => view.getUint16(p, true) + b[p + 2] * 65536;
    const frame = (p: number, end: number) => {
      const n = u32(p + 4);
      return tag(p) === "VP8 " && n >= 10 && p + 8 + n + (n % 2) === end &&
        !(b[p + 8] & 1) && u24(p + 11) === 0x2a019d &&
        view.getUint16(p + 14, true) === 256 && view.getUint16(p + 16, true) === 256;
    };
    if (b.length > 500000 || tag(0) !== "RIFF" || u32(4) !== b.length - 8 || tag(8) !== "WEBP") return;
    if (b.length <= 30000 && frame(12, b.length)) return b;
    if (tag(12) !== "VP8X" || u32(16) !== 10 || u32(20) !== 2 || u24(24) !== 255 || u24(27) !== 255 ||
        tag(30) !== "ANIM" || u32(34) !== 6) return;
    let count = 0, duration = 0;
    for (let p = 44; p < b.length;) {
      const end = p + 8 + u32(p + 4);
      if (tag(p) !== "ANMF" || end > b.length || u24(p + 8) || u24(p + 11) ||
          u24(p + 14) !== 255 || u24(p + 17) !== 255 || b[p + 23] !== 2 ||
          !frame(p + 24, end) || !u24(p + 20)) return;
      duration += u24(p + 20);
      count++;
      p = end;
    }
    if (count >= 2 && count <= 50 && duration <= 5000) return b;
  } catch { return; }
}

// The r2: prefix is an opaque legacy reference used by the existing SQL ownership checks.
async function objectRequest(cfg: Config, key: string, bytes?: Uint8Array, fileId?: string) {
  if (!/^[a-f0-9-]{36}$/.test(key)) throw Error("avatar key");
  const headers = { Authorization: "Basic " + btoa(cfg.privateKey + ":") };
  const options = { headers, redirect: "error" as const, signal: AbortSignal.timeout(12000) };
  const name = key + ".webp";
  const path = "/avatars/" + name;
  if (bytes) {
    const body = new FormData();
    body.set("file", new Blob([new Uint8Array(bytes)], {type:"image/webp"}), name);
    body.set("fileName", name);
    body.set("folder", "/avatars");
    body.set("useUniqueFileName", "false");
    body.set("overwriteFile", "false");
    const response = await fetch("https://upload.imagekit.io/api/v1/files/upload", { ...options, method:"POST", body });
    if (!response.ok) throw Error("avatar upload");
    const file = await response.json();
    if (!file.fileId || file.filePath !== path || file.url !== cfg.origin + path) throw Error("avatar endpoint");
    return String(file.fileId);
  }
  const api = "https://api.imagekit.io/v1/files";
  const query = new URLSearchParams({path:"/avatars/", type:"file", sort:"DESC_CREATED"});
  // A newly uploaded file may not appear in the search index immediately.
  const lookup = async (recent: boolean) => {
    const params = new URLSearchParams(query);
    if (!recent) params.set("name", name);
    const listing = await fetch(api + "?" + params, options);
    if (!listing.ok) throw Error("avatar lookup");
    const rows = await listing.json();
    if (!Array.isArray(rows)) throw Error("avatar lookup");
    return rows.filter(file => file.filePath === path);
  };
  let rows = fileId ? [{fileId}] : await lookup(false);
  if (!rows.length) rows = await lookup(true);
  if (!rows.length) return false;
  for (const file of rows) {

    if (!file.fileId) throw Error("avatar id");
    const deleted = await fetch(api + "/" + encodeURIComponent(file.fileId), { ...options, method:"DELETE" });
    if (!deleted.ok && deleted.status !== 404) throw Error("avatar deletion");
  }
  return true;
}
// Keys come exclusively from the database, never the client. Failed deletes remain queued.
export async function cleanAvatars(cfg: Config, rpc: Rpc) {
  const keys: {object_id:string;file_id:string|null;expired:boolean}[] = await rpc("social_imagekit_due", {});
  const done: string[] = [];
  for (let i = 0; i < keys.length; i += 4) {
    await Promise.all(keys.slice(i, i + 4).map(async ({object_id:key,file_id,expired}) => {
      await objectRequest(cfg, key, undefined, file_id ?? undefined).then(found => {
        if (found || (!file_id && expired)) done.push(key);
      }).catch(() => {});
    }));
  }
  if (done.length) await rpc("social_avatar_cleanup", { p_done: done });
}

export async function storeAvatar(cfg: Config, rpc: Rpc, owner: string, prefs: Record<string, unknown>, bytes: Uint8Array) {
  const key = await rpc("social_avatar_prepare", { p_owner: owner });
  if (!key) return;
  const fileId = await objectRequest(cfg, key, bytes);
  const saved = await rpc("social_imagekit_commit", { p_owner: owner, p_id: key, p_prefs: prefs, p_file: fileId });
  if (!saved) throw Error("avatar commit");
  return "r2:" + key;
}

export async function saveGroupPhoto(input: any, rpc: Rpc) {
  const cfg = avatarConfig();
  if (!cfg) return false;
  const { ticket, group, cover } = input;
  if (typeof cover !== "string" || !/^($|tt[0-9]{1,12}|\/[A-Za-z0-9_-]{1,100}[.](jpg|png|webp))$/.test(cover)) return false;
  let key: string | null = null;
  let file: string | null = null;
  if (input.photoWebp !== null) {
    const bytes = unpackAvatar(input.photoWebp);
    if (!bytes) return false;
    const reservation = await rpc("social_group_photo_prepare", { p_ticket: ticket, p_group: group });
    if (typeof reservation !== "string") return false;
    key = reservation;
    file = String(await objectRequest(cfg, key, bytes));
  }
  const saved = await rpc("social_group_photo_commit", {
    p_ticket: ticket, p_group: group, p_cover: cover, p_id: key, p_file: file,
  });
  if (saved) await cleanAvatars(cfg, rpc).catch(() => {});
  return saved === true;
}
