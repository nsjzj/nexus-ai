const http = require("node:http");
const fs = require("node:fs");
const path = require("node:path");
const { spawn } = require("node:child_process");
const crypto = require("node:crypto");

const ROOT = __dirname;
const OUT = path.join(ROOT, "downloads");
const PORT = Number(process.env.PORT || 8787);
const HOST = process.env.HOST || "127.0.0.1";
const jobs = new Map();
fs.mkdirSync(OUT, { recursive: true });

function json(res, status, data) {
  res.writeHead(status, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
  res.end(JSON.stringify(data));
}
function safeUrl(raw) {
  let u;
  try { u = new URL(raw); } catch { throw new Error("أدخل رابطاً صحيحاً."); }
  if (!["http:", "https:"].includes(u.protocol)) throw new Error("يسمح بروابط HTTP وHTTPS فقط.");
  const h = u.hostname.toLowerCase();
  if (h === "localhost" || h.endsWith(".localhost") || h === "::1" || /^127\./.test(h) || /^10\./.test(h) || /^192\.168\./.test(h) || /^169\.254\./.test(h) || /^172\.(1[6-9]|2\d|3[01])\./.test(h)) {
    throw new Error("هذا العنوان غير مسموح به.");
  }
  return u.toString();
}
function body(req) {
  return new Promise((resolve, reject) => {
    let raw = "";
    req.on("data", chunk => { raw += chunk; if (raw.length > 16000) reject(new Error("الطلب كبير جداً.")); });
    req.on("end", () => { try { resolve(JSON.parse(raw || "{}")); } catch { reject(new Error("بيانات الطلب غير صالحة.")); } });
    req.on("error", reject);
  });
}
function runYt(args, timeout = 120000) {
  return new Promise((resolve, reject) => {
    const p = spawn(process.env.YTDLP_BIN || "yt-dlp", args, { cwd: ROOT, windowsHide: true });
    let stdout = "", stderr = "";
    const timer = setTimeout(() => { p.kill("SIGTERM"); reject(new Error("انتهت مهلة فحص الرابط.")); }, timeout);
    p.stdout.on("data", d => stdout += d.toString());
    p.stderr.on("data", d => stderr += d.toString());
    p.on("error", e => { clearTimeout(timer); reject(new Error("تعذر تشغيل yt-dlp. تأكد من تثبيته وإضافته إلى PATH.")); });
    p.on("close", code => { clearTimeout(timer); code === 0 ? resolve(stdout) : reject(new Error(stderr.slice(-1200) || "فشل yt-dlp.")); });
  });
}
function publicJob(job) {
  return { id: job.id, title: job.title, status: job.status, progress: job.progress, speed: job.speed, eta: job.eta, error: job.error, filename: job.filename };
}
function startDownload(url, format, title) {
  const id = crypto.randomUUID();
  const job = { id, title: title || "جاري التحميل", status: "queued", progress: 0, speed: "", eta: "", error: "", filename: "" };
  jobs.set(id, job);
  const output = path.join(OUT, "%(title).120B [%(id)s].%(ext)s");
  const args = ["--newline", "--no-warnings", "--progress", "--restrict-filenames", "-f", format, "-o", output, url];
  job.status = "downloading";
  const p = spawn(process.env.YTDLP_BIN || "yt-dlp", args, { cwd: ROOT, windowsHide: true });
  job.process = p;
  p.stdout.on("data", d => parseProgress(job, d.toString()));
  p.stderr.on("data", d => parseProgress(job, d.toString()));
  p.on("error", () => { job.status = "failed"; job.error = "تعذر تشغيل yt-dlp. تحقق من التثبيت."; });
  p.on("close", code => {
    if (job.status === "cancelled") return;
    if (code === 0) { job.status = "completed"; job.progress = 100; }
    else { job.status = "failed"; if (!job.error) job.error = "تعذر إكمال التحميل. تحقق من الرابط والصيغة."; }
    job.process = null;
  });
  return job;
}
function parseProgress(job, s) {
  const m = s.match(/(\d+(?:\.\d+)?)%/);
  if (m) job.progress = Math.min(100, Number(m[1]));
  const speed = s.match(/ at ([\d.]+\s*[KMG]?i?B\/s)/i);
  if (speed) job.speed = speed[1];
  const eta = s.match(/ETA\s+([\d:]+)/);
  if (eta) job.eta = eta[1];
  const dest = s.match(/Destination:\s*(.+)/);
  if (dest) job.filename = path.basename(dest[1].trim());
}
const types = { ".mp4":"video/mp4", ".webm":"video/webm", ".mkv":"video/x-matroska", ".mp3":"audio/mpeg", ".m4a":"audio/mp4", ".opus":"audio/ogg", ".wav":"audio/wav" };
const server = http.createServer(async (req, res) => {
  const u = new URL(req.url, "http://localhost");
  try {
    if (req.method === "GET" && u.pathname === "/api/health") return json(res, 200, { ok: true, engine: "yt-dlp" });
    if (req.method === "POST" && u.pathname === "/api/info") {
      const data = await body(req); const url = safeUrl(data.url);
      const raw = await runYt(["--dump-single-json", "--skip-download", "--no-warnings", "--no-playlist", url]);
      const info = JSON.parse(raw);
      return json(res, 200, { id: info.id, title: info.title, uploader: info.uploader, duration: info.duration, thumbnail: info.thumbnail, formats: (info.formats || []).filter(f => f.url && (f.vcodec !== "none" || f.acodec !== "none")).map(f => ({ id: String(f.format_id), ext: f.ext, resolution: f.resolution || f.format_note || (f.height ? f.height + "p" : "Audio"), note: f.format_note || "", size: f.filesize || f.filesize_approx || null, hasVideo: f.vcodec !== "none", hasAudio: f.acodec !== "none" })).slice(-80) });
    }
    if (req.method === "POST" && u.pathname === "/api/download") {
      const data = await body(req); const url = safeUrl(data.url);
      const format = typeof data.format === "string" && /^[\w.+-]+$/.test(data.format) ? data.format : "bestvideo*+bestaudio/best";
      const job = startDownload(url, format, String(data.title || "").slice(0, 180));
      return json(res, 202, publicJob(job));
    }
    if (req.method === "GET" && u.pathname.startsWith("/api/jobs/")) {
      const job = jobs.get(u.pathname.split("/").pop());
      return job ? json(res, 200, publicJob(job)) : json(res, 404, { error: "التحميل غير موجود." });
    }
    if (req.method === "POST" && u.pathname.startsWith("/api/jobs/") && u.pathname.endsWith("/cancel")) {
      const id = u.pathname.split("/")[3]; const job = jobs.get(id);
      if (!job) return json(res, 404, { error: "التحميل غير موجود." });
      if (job.process) { job.status = "cancelled"; job.process.kill("SIGTERM"); }
      return json(res, 200, publicJob(job));
    }
    if (req.method === "GET" && u.pathname === "/api/files") {
      const files = fs.readdirSync(OUT, { withFileTypes: true }).filter(x => x.isFile()).map(x => {
        const p = path.join(OUT, x.name); const st = fs.statSync(p);
        return { name: x.name, size: st.size, modified: st.mtimeMs };
      }).sort((a,b) => b.modified-a.modified);
      return json(res, 200, files);
    }
    if (req.method === "GET" && u.pathname.startsWith("/files/")) {
      const name = path.basename(decodeURIComponent(u.pathname.slice(7)));
      const file = path.join(OUT, name);
      if (!fs.existsSync(file) || !fs.statSync(file).isFile()) return json(res, 404, { error: "الملف غير موجود." });
      res.writeHead(200, { "Content-Type": types[path.extname(name).toLowerCase()] || "application/octet-stream", "Content-Disposition": "attachment; filename*=UTF-8''" + encodeURIComponent(name) });
      return fs.createReadStream(file).pipe(res);
    }
    if (req.method === "GET") {
      const requested = u.pathname === "/" ? "index.html" : decodeURIComponent(u.pathname.slice(1));
      const file = path.resolve(ROOT, requested);
      if (!file.startsWith(ROOT + path.sep) || !fs.existsSync(file) || !fs.statSync(file).isFile()) return json(res, 404, { error: "Not found" });
      const ext = path.extname(file);
      const mime = { ".html":"text/html; charset=utf-8", ".css":"text/css; charset=utf-8", ".js":"text/javascript; charset=utf-8", ".json":"application/json", ".svg":"image/svg+xml" }[ext] || "application/octet-stream";
      res.writeHead(200, { "Content-Type": mime }); return fs.createReadStream(file).pipe(res);
    }
    return json(res, 404, { error: "Not found" });
  } catch (e) { return json(res, 400, { error: e.message || "حدث خطأ غير متوقع." }); }
});
server.listen(PORT, HOST, () => console.log("Nova Downloader running at http://" + HOST + ":" + PORT));