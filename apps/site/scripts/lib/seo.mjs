// Indexable pages, the sitemap and IndexNow. One list feeds both, so a page added to the
// sitemap is also pinged to search engines on deploy.

export const SITEMAP_PAGES = [
  { path: "/", priority: "1.0" },
  { path: "/android/", priority: "0.9" },
  { path: "/security/", priority: "0.8" },
  { path: "/privacy/", priority: "0.5" },
  { path: "/terms/", priority: "0.5" },
];

export const INDEXNOW_ENDPOINT = "https://api.indexnow.org/indexnow";

// IndexNow keys are public by design (served at /<key>.txt): 8-128 of a-z, A-Z, 0-9 and "-".
const INDEXNOW_KEY = /^[A-Za-z0-9-]{8,128}$/u;

export function validateIndexNowKey(key) {
  if (key === undefined || key === null) return null;
  if (typeof key !== "string" || !INDEXNOW_KEY.test(key)) {
    throw new Error("site.config.json: indexNowKey must be 8-128 characters of a-z, A-Z, 0-9 or - (or null)");
  }
  return key;
}

export function indexableUrls(origin) {
  return SITEMAP_PAGES.map((page) => `${origin}${page.path}`);
}

export function buildSitemap(origin) {
  const lines = [
    '<?xml version="1.0" encoding="UTF-8"?>',
    '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">',
  ];
  for (const page of SITEMAP_PAGES) {
    lines.push("  <url>");
    lines.push(`    <loc>${origin}${page.path}</loc>`);
    lines.push(`    <priority>${page.priority}</priority>`);
    lines.push("  </url>");
  }
  lines.push("</urlset>");
  return `${lines.join("\n")}\n`;
}

export function indexNowPayload(origin, key, urls = indexableUrls(origin)) {
  return {
    host: new URL(origin).host,
    key,
    keyLocation: `${origin}/${key}.txt`,
    urlList: urls,
  };
}
