import http from "node:http";

const port = Number(process.env.PORT || 3000);

const html = `<!doctype html>
<html lang="en">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <title>CineVault Android TV (Kotlin + ExoPlayer)</title>
    <style>
      body {
        margin: 0;
        min-height: 100vh;
        display: grid;
        place-items: center;
        background: #07070a;
        color: #f4f1ea;
        font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
        padding: 24px;
      }
      main {
        max-width: 600px;
        border: 1px solid rgba(255, 255, 255, 0.12);
        border-radius: 16px;
        padding: 28px;
        background: rgba(255, 255, 255, 0.03);
      }
      h1 {
        margin: 0 0 12px;
        font-size: 22px;
        color: #d4af63;
      }
      p {
        margin: 0 0 12px;
        line-height: 1.55;
        color: rgba(244, 241, 234, 0.82);
      }
      ul {
        margin: 0 0 14px;
        padding-left: 20px;
        line-height: 1.6;
        color: rgba(244, 241, 234, 0.78);
      }
      code {
        background: rgba(255, 255, 255, 0.08);
        padding: 2px 6px;
        border-radius: 6px;
        color: #f4f1ea;
      }
    </style>
  </head>
  <body>
    <main>
      <h1>CineVault — Native Kotlin Android TV App</h1>
      <p>The native Kotlin + Jetpack Compose for TV + AndroidX Media3 ExoPlayer project lives in <code>android/</code>.</p>
      <ul>
        <li>10-foot D-pad UI with ambient color extraction (<code>androidx.tv:tv-material</code> + Palette)</li>
        <li>Native <code>Media3 ExoPlayer</code> with HLS, DASH, MKV, MP4, WebM, MediaSession, and D-pad ±10s seek</li>
        <li>Embedded audio/subtitle tracks, external Stremio addon subtitles, and <code>DownloadManager</code> offline cache</li>
      </ul>
      <p>Open <code>android/</code> in Android Studio or run the GitHub Actions workflow in <code>.github/workflows/build-android-tv-apk.yml</code> to build the Android TV APK.</p>
    </main>
  </body>
</html>
`;

const server = http.createServer((req, res) => {
  res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
  if (req.method === "HEAD") {
    res.end();
    return;
  }
  res.end(html);
});

server.on("error", (err) => {
  console.error("Preview server error:", err);
  process.exit(1);
});

function shutdown() {
  server.closeAllConnections?.();
  server.close(() => process.exit(0));
  setTimeout(() => process.exit(0), 250).unref();
}

process.on("SIGINT", shutdown);
process.on("SIGTERM", shutdown);

server.listen(port, "0.0.0.0", () => {
  console.log(`CineVault Android TV preview placeholder listening on http://0.0.0.0:${port}`);
});
