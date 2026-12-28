/**
 * Optional Server-Side Live Shopping Price Proxy for SnapPrice
 *
 * Keeps third-party Shopping Search API credentials strictly off the Android APK.
 * Deploy to Cloud Run, Cloud Functions, or Node 18+ with:
 *   SERPAPI_API_KEY=<your_serpapi_key> node backend/price-proxy-server.js
 * Then paste your deployed endpoint (e.g. https://your-host/api/prices) into
 * SnapPrice Settings -> Live Market Price Provider.
 */

const http = require("http");
const { URL } = require("url");

const PORT = process.env.PORT || 8080;
const SERPAPI_API_KEY = process.env.SERPAPI_API_KEY || "";

const COUNTRY_DOMAINS = {
  pk: "google.com.pk",
  us: "google.com",
  uk: "google.co.uk",
  de: "google.de",
  in: "google.co.in",
  ae: "google.ae",
  sa: "google.com.sa",
  ca: "google.ca",
  au: "google.com.au",
};

const server = http.createServer(async (req, res) => {
  res.setHeader("Content-Type", "application/json");

  const parsed = new URL(req.url, `http://localhost:${PORT}`);
  if (parsed.pathname !== "/api/prices") {
    res.writeHead(404);
    res.end(JSON.stringify({ error: "Not found" }));
    return;
  }

  const query = (parsed.searchParams.get("q") || "").trim();
  const currency = (parsed.searchParams.get("currency") || "PKR").toUpperCase();
  const country = (parsed.searchParams.get("country") || "pk").toLowerCase();

  if (!query) {
    res.writeHead(400);
    res.end(JSON.stringify({ error: "Missing query parameter 'q'" }));
    return;
  }

  if (!SERPAPI_API_KEY) {
    res.writeHead(503);
    res.end(JSON.stringify({ error: "SERPAPI_API_KEY is not configured on proxy server" }));
    return;
  }

  try {
    const domain = COUNTRY_DOMAINS[country] || "google.com";
    const upstream = new URL("https://serpapi.com/search.json");
    upstream.searchParams.set("engine", "google_shopping");
    upstream.searchParams.set("q", query);
    upstream.searchParams.set("gl", country);
    upstream.searchParams.set("hl", "en");
    upstream.searchParams.set("google_domain", domain);
    upstream.searchParams.set("api_key", SERPAPI_API_KEY);

    const response = await fetch(upstream.toString());
    if (!response.ok) {
      res.writeHead(response.status);
      res.end(JSON.stringify({ error: `Upstream shopping API error ${response.status}` }));
      return;
    }

    const payload = await response.json();
    const listings = (payload.shopping_results || [])
      .filter((item) => item.title && typeof item.extracted_price === "number")
      .slice(0, 8)
      .map((item) => ({
        title: item.title,
        seller: item.source || "Online Retailer",
        price: item.extracted_price,
        currency,
        url: item.link || item.product_link || "",
        condition: item.second_hand_condition || null,
      }));

    res.writeHead(200);
    res.end(
      JSON.stringify({
        currency,
        sourceLabel: "Live Shopping Proxy (Google Shopping)",
        listings,
      })
    );
  } catch (err) {
    res.writeHead(500);
    res.end(JSON.stringify({ error: err.message || "Proxy lookup failed" }));
  }
});

server.listen(PORT, () => {
  console.log(`SnapPrice proxy listening on port ${PORT}`);
});
