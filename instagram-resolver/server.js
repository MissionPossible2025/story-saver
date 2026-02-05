import express from "express";
import fetch from "node-fetch";

const app = express();
const PORT = process.env.PORT || 4000;

app.use(express.json());

const USER_AGENT =
  "Mozilla/5.0 (Android 13; Mobile; rv:109.0) Gecko/20100101 Firefox/109.0";

function validateInstagramUrl(raw) {
  try {
    const url = new URL(raw);
    const host = url.hostname.toLowerCase();
    const supported = [
      "instagram.com",
      "www.instagram.com",
      "reels.instagram.com"
    ];
    if (!supported.some(h => host.endsWith(h))) {
      throw new Error("Only Instagram URLs are supported.");
    }
    return url;
  } catch {
    throw new Error("Invalid URL format.");
  }
}

function extractMeta(html, property) {
  const patterns = [
    new RegExp(
      `<meta[^>]*\\bproperty=["']${property}["'][^>]*\\bcontent=["']([^"']+)["'][^>]*>`,
      "i"
    ),
    new RegExp(
      `<meta[^>]*\\bcontent=["']([^"']+)["'][^>]*\\bproperty=["']${property}["'][^>]*>`,
      "i"
    )
  ];

  for (const re of patterns) {
    const m = re.exec(html);
    if (m && m[1]) return decodeHtmlEntities(m[1]);
  }
  return null;
}

function extractVideoUrlFromJson(html) {
  const re = /"video_url"\s*:\s*"([^"\\]*(?:\\.[^"\\]*)*)"/i;
  const m = re.exec(html);
  if (!m || !m[1]) return null;
  const unescaped = m[1].replace(/\\\//g, "/");
  return decodeHtmlEntities(unescaped);
}

function decodeHtmlEntities(str) {
  return str
    .replace(/&amp;/gi, "&")
    .replace(/&lt;/gi, "<")
    .replace(/&gt;/gi, ">")
    .replace(/&quot;/gi, '"')
    .replace(/&#39;/gi, "'");
}

async function fetchPageHtml(url, cookieHeader) {
  const res = await fetch(url.toString(), {
    headers: {
      "User-Agent": USER_AGENT,
      Accept: "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
      "Accept-Language": "en-US,en;q=0.9",
      ...(cookieHeader ? { Cookie: cookieHeader } : {})
    },
    redirect: "follow"
  });

  if (!res.ok) {
    const code = res.status;
    if (code === 401 || code === 403) {
      throw new Error(
        `Instagram blocked access (HTTP ${code}). The post may be private or login-only.`
      );
    }
    if (code === 404) throw new Error("Post not found (HTTP 404).");
    if (code === 429)
      throw new Error("Rate limited by Instagram (HTTP 429). Try again later.");
    throw new Error(`Failed to load page (HTTP ${code}).`);
  }

  const html = await res.text();
  const lower = html.toLowerCase();
  if (lower.includes("accounts/login") || lower.includes("checkpoint")) {
    if (cookieHeader) {
      // Cookie provided but still got login/checkpoint => session expired or checkpointed
      const err = new Error("AUTH_REQUIRED");
      err.code = "AUTH_REQUIRED";
      throw err;
    }
    throw new Error(
      "This post requires login or is not publicly accessible. Only public posts are supported."
    );
  }
  return html;
}

app.get("/resolve", async (req, res) => {
  try {
    const rawUrl = req.query.url;
    if (!rawUrl) {
      return res.status(400).json({ error: "Missing 'url' query parameter." });
    }

    // Optional: forward WebView session cookie (do not store)
    const cookieHeader = req.header("x-ig-cookie") || null;

    let url;
    try {
      url = validateInstagramUrl(rawUrl);
    } catch (e) {
      return res.status(400).json({ error: e.message });
    }

    let html;
    try {
      html = await fetchPageHtml(url, cookieHeader);
    } catch (e) {
      if (e && e.code === "AUTH_REQUIRED") {
        return res.status(401).json({
          error: "Instagram login expired or checkpointed. Please login again."
        });
      }
      throw e;
    }

    let videoUrl =
      extractMeta(html, "og:video:secure_url") ||
      extractMeta(html, "og:video") ||
      extractVideoUrlFromJson(html);

    const thumbnailUrl = extractMeta(html, "og:image");

    if (!videoUrl) {
      return res.status(422).json({
        error:
          "Unable to resolve a public video from this link. It may be private, removed, or unsupported."
      });
    }

    const durationStr =
      extractMeta(html, "video:duration") ||
      extractMeta(html, "og:video:duration");
    const widthStr =
      extractMeta(html, "og:video:width") || extractMeta(html, "video:width");
    const heightStr =
      extractMeta(html, "og:video:height") || extractMeta(html, "video:height");

    const duration = durationStr ? Number(durationStr) : null;
    const width = widthStr ? Number(widthStr) : null;
    const height = heightStr ? Number(heightStr) : null;

    return res.json({
      success: true,
      sourceUrl: url.toString(),
      videoUrl,
      thumbnailUrl: thumbnailUrl || null,
      durationSeconds: Number.isFinite(duration) ? duration : null,
      width: Number.isFinite(width) ? width : null,
      height: Number.isFinite(height) ? height : null
    });
  } catch (err) {
    console.error(err);
    return res.status(500).json({
      error: err.message || "Unexpected server error while resolving video."
    });
  }
});

app.get("/health", (_req, res) => {
  res.json({ ok: true });
});

app.listen(PORT,"0.0.0.0",() => {
  console.log(`Instagram resolver listening on port ${PORT}`);
});