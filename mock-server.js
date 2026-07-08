const http = require("http");
const fs = require("fs");
const path = require("path");

const WEB_DIR = path.join(__dirname, "src", "main", "resources", "web");
const PORT = process.env.PORT || 9003;

const MIME = {
  ".html": "text/html; charset=UTF-8",
  ".css": "text/css; charset=UTF-8",
  ".js": "application/javascript; charset=UTF-8",
  ".json": "application/json; charset=UTF-8",
  ".svg": "image/svg+xml",
  ".png": "image/png",
  ".ico": "image/x-icon",
};

const MOCK_RULES = {
  version: 1,
  rules: {
    messages: [
      { id: "msg_global", enabled: true, pattern: "\\[Global\\].*" },
      { id: "msg_admin", enabled: false, pattern: "\\[Admin\\].*" },
    ],
    scoreboard: [
      { id: "sb_deaths", enabled: true, objective: "deaths", trigger: "poll", interval: 5000 },
    ],
    player_info: [
      { id: "pi_health", enabled: true, fields: ["health", "level"], trigger: "event" },
    ],
  },
};

let currentRules = JSON.parse(JSON.stringify(MOCK_RULES));

function serveStatic(res, urlPath) {
  let filePath = urlPath === "/" ? "/index.html" : urlPath;
  const fullPath = path.join(WEB_DIR, filePath);

  if (!fullPath.startsWith(WEB_DIR)) {
    res.writeHead(403);
    res.end("Forbidden");
    return;
  }

  fs.readFile(fullPath, (err, data) => {
    if (err) {
      res.writeHead(404);
      res.end("Not found");
      return;
    }
    const ext = path.extname(filePath);
    res.writeHead(200, { "Content-Type": MIME[ext] || "application/octet-stream" });
    res.end(data);
  });
}

function readBody(req) {
  return new Promise((resolve) => {
    let body = "";
    req.on("data", (chunk) => (body += chunk));
    req.on("end", () => resolve(body));
  });
}

function sendJson(res, status, data) {
  res.writeHead(status, { "Content-Type": "application/json; charset=UTF-8" });
  res.end(JSON.stringify(data, null, 2));
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host}`);
  const pathname = url.pathname;
  const method = req.method;

  if (method === "POST" && pathname === "/api/login") {
    const body = await readBody(req);
    const { password } = JSON.parse(body);
    if (!password) {
      sendJson(res, 400, { error: "Missing password" });
      return;
    }
    sendJson(res, 200, { token: "mock-token-" + Date.now() });
    return;
  }

  if (method === "GET" && pathname === "/api/rules") {
    sendJson(res, 200, currentRules);
    return;
  }

  if (method === "PUT" && pathname === "/api/rules") {
    const body = await readBody(req);
    currentRules = JSON.parse(body);
    sendJson(res, 200, { status: "ok", message: "Rules saved (mock)" });
    return;
  }

  if (method === "GET" && pathname === "/api/status") {
    sendJson(res, 200, {
      status: "running",
      connections: 3,
      pushes: 42,
    });
    return;
  }

  serveStatic(res, pathname);
});

server.listen(PORT, () => {
  console.log(`Mock ServerAPI Editor running at http://localhost:${PORT}`);
  console.log(`Static files: ${WEB_DIR}`);
});
