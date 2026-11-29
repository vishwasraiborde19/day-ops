// Local development only: serves this folder and forwards /api to the backend, so the browser sees one origin
// (exactly what nginx does in production). No dependencies: just `node dev-server.mjs`.
//   DAYOPS_API   backend address       (default http://localhost:8080)
//   PORT         where to listen       (default 5173)

import { createReadStream, existsSync, statSync } from "node:fs";
import http from "node:http";
import { dirname, extname, join, normalize, resolve, sep } from "node:path";
import { fileURLToPath } from "node:url";

const root = dirname(fileURLToPath(import.meta.url));
const backend = new URL(process.env.DAYOPS_API ?? "http://localhost:8080");
const port = Number(process.env.PORT ?? 5173);

const types = {
  ".html": "text/html; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".svg": "image/svg+xml",
};

http
  .createServer((req, res) => {
    const url = new URL(req.url, "http://localhost");

    if (url.pathname.startsWith("/api/")) {
      const upstream = http.request(
        { host: backend.hostname, port: backend.port, path: req.url, method: req.method, headers: { ...req.headers, host: backend.host } },
        (answer) => {
          res.writeHead(answer.statusCode, answer.headers);
          answer.pipe(res);
        },
      );
      upstream.on("error", () => {
        res.writeHead(502, { "Content-Type": "application/problem+json" });
        res.end(JSON.stringify({ detail: `The backend at ${backend.origin} is not reachable.` }));
      });
      req.pipe(upstream);
      return;
    }

    const file = resolve(join(root, normalize(url.pathname === "/" ? "/index.html" : url.pathname)));
    if (!file.startsWith(root + sep) || !existsSync(file) || !statSync(file).isFile()) {
      res.writeHead(404).end("Not found");
      return;
    }
    res.writeHead(200, { "Content-Type": types[extname(file)] ?? "application/octet-stream", "Cache-Control": "no-cache" });
    createReadStream(file).pipe(res);
  })
  .listen(port, () => console.log(`day-ops UI on http://localhost:${port}  (API -> ${backend.origin})`));
