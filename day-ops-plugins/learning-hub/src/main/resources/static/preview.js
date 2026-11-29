// Decides how a resource is shown, from its ref type and link. Pure functions, no DOM.
//
// Safety: we never put an arbitrary URL into an iframe. An embed is built by us, from a video id, on a fixed
// host (YouTube / Vimeo). Anything else is a plain card with a link that opens in a new tab.

const YT_HOSTS = new Set(["youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com"]);
const YT_ID = /^[A-Za-z0-9_-]{11}$/;
const VIDEO_FILE = /\.(mp4|webm|ogv|m4v)$/i;

function parse(url) {
  try {
    const u = new URL(url);
    return u.protocol === "http:" || u.protocol === "https:" ? u : null;
  } catch {
    return null;
  }
}

function youtubeId(u) {
  let id = null;
  if (u.hostname === "youtu.be") {
    id = u.pathname.split("/")[1];
  } else if (YT_HOSTS.has(u.hostname)) {
    const m = u.pathname.match(/^\/(?:embed|shorts|live|v)\/([^/?#]+)/);
    id = m ? m[1] : u.searchParams.get("v");
  }
  return id && YT_ID.test(id) ? id : null;
}

function vimeoId(u) {
  if (u.hostname !== "vimeo.com" && u.hostname !== "www.vimeo.com") return null;
  const m = u.pathname.match(/^\/(\d+)(?:\/|$)/);
  return m ? m[1] : null;
}

/**
 * @returns {{kind: "youtube"|"vimeo"|"video"|"card", src?: string, host: string}|null}
 *   kind "youtube"/"vimeo": show an iframe at `src`; "video": show a native <video> at `src`;
 *   "card": show title + link only. null: no usable link.
 */
export function previewFor(refType, url) {
  const u = url && parse(url);
  if (!u) return null;
  const host = u.hostname.replace(/^www\./, "");
  if ((refType || "LINK") === "VIDEO") {
    const yt = youtubeId(u);
    if (yt) return { kind: "youtube", src: `https://www.youtube-nocookie.com/embed/${yt}`, host };
    const vm = vimeoId(u);
    if (vm) return { kind: "vimeo", src: `https://player.vimeo.com/video/${vm}`, host };
    if (VIDEO_FILE.test(u.pathname)) return { kind: "video", src: u.href, host };
  }
  return { kind: "card", host };
}
