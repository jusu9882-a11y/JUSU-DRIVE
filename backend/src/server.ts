import "dotenv/config";
import express, { type NextFunction, type Request, type Response } from "express";
import helmet from "helmet";
import rateLimit from "express-rate-limit";
import bcrypt from "bcryptjs";
import jwt, { type JwtPayload } from "jsonwebtoken";
import { randomUUID } from "node:crypto";
import { Pool } from "pg";

const app = express();
app.disable("x-powered-by");
app.use(helmet());
app.use(express.json({ limit: "32kb" }));

const pool = process.env.DATABASE_URL
  ? new Pool({
      connectionString: process.env.DATABASE_URL,
      ssl: process.env.DATABASE_SSL === "true" ? { rejectUnauthorized: true } : undefined
    })
  : null;

const authLimiter = rateLimit({ windowMs: 15 * 60 * 1000, limit: 10, standardHeaders: "draft-7", legacyHeaders: false });
const uploadLimiter = rateLimit({ windowMs: 60 * 1000, limit: 10, standardHeaders: "draft-7", legacyHeaders: false });

function configReady(res: Response): boolean {
  if (!pool || !process.env.AUTH_JWT_SECRET || process.env.AUTH_JWT_SECRET.length < 32) {
    res.status(503).json({ error: "Backend configuration is incomplete." });
    return false;
  }
  return true;
}

function issueToken(userId: string): string {
  return jwt.sign({}, process.env.AUTH_JWT_SECRET!, {
    subject: userId,
    issuer: "jusu-drive-api",
    audience: "jusu-drive-app",
    expiresIn: "15m"
  });
}

function requireAuth(req: Request, res: Response, next: NextFunction): void {
  const header = req.header("authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7) : "";
  if (!token || !process.env.AUTH_JWT_SECRET || process.env.AUTH_JWT_SECRET.length < 32) {
    res.status(401).json({ error: "Authentication required." });
    return;
  }
  try {
    const payload = jwt.verify(token, process.env.AUTH_JWT_SECRET, {
      issuer: "jusu-drive-api",
      audience: "jusu-drive-app"
    }) as JwtPayload;
    if (typeof payload.sub !== "string") {
      res.status(401).json({ error: "Invalid access token." });
      return;
    }
    res.locals.userId = payload.sub;
    next();
  } catch {
    res.status(401).json({ error: "Invalid or expired access token." });
  }
}

app.get("/health", (_req, res) => {
  res.json({ status: "ok", service: "JUSU DRIVE API" });
});

app.get("/", (_req, res) => {
  res.json({ name: "JUSU DRIVE API", status: "backend-v1", storage: "Pinata signed uploads" });
});

app.post("/v1/auth/register", authLimiter, async (req, res) => {
  if (!configReady(res)) return;
  const email = typeof req.body?.email === "string" ? req.body.email.trim().toLowerCase() : "";
  const password = typeof req.body?.password === "string" ? req.body.password : "";
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || password.length < 12 || password.length > 128) {
    res.status(400).json({ error: "Provide a valid email and a password of 12–128 characters." });
    return;
  }
  try {
    const passwordHash = await bcrypt.hash(password, 12);
    const result = await pool!.query<{ id: string; email: string }>(
      "INSERT INTO users (email, password_hash) VALUES ($1, $2) RETURNING id, email",
      [email, passwordHash]
    );
    const user = result.rows[0]!;
    res.status(201).json({ user: { id: user.id, email: user.email }, accessToken: issueToken(user.id), tokenType: "Bearer", expiresIn: 900 });
  } catch (error) {
    if ((error as { code?: string }).code === "23505") {
      res.status(409).json({ error: "An account with this email already exists." });
      return;
    }
    res.status(500).json({ error: "Account registration failed." });
  }
});

app.post("/v1/auth/login", authLimiter, async (req, res) => {
  if (!configReady(res)) return;
  const email = typeof req.body?.email === "string" ? req.body.email.trim().toLowerCase() : "";
  const password = typeof req.body?.password === "string" ? req.body.password : "";
  if (!email || !password || password.length > 128) {
    res.status(400).json({ error: "Email and password are required." });
    return;
  }
  try {
    const result = await pool!.query<{ id: string; email: string; password_hash: string }>(
      "SELECT id, email, password_hash FROM users WHERE email = $1",
      [email]
    );
    const user = result.rows[0];
    if (!user || !(await bcrypt.compare(password, user.password_hash))) {
      res.status(401).json({ error: "Invalid email or password." });
      return;
    }
    res.json({ user: { id: user.id, email: user.email }, accessToken: issueToken(user.id), tokenType: "Bearer", expiresIn: 900 });
  } catch {
    res.status(500).json({ error: "Login failed." });
  }
});

app.post("/v1/uploads/sign", uploadLimiter, requireAuth, async (req, res) => {
  if (!configReady(res)) return;
  const sizeBytes = Number(req.body?.sizeBytes);
  if (!Number.isSafeInteger(sizeBytes) || sizeBytes < 1 || sizeBytes > 25 * 1024 * 1024) {
    res.status(400).json({ error: "sizeBytes must be between 1 byte and 25 MiB." });
    return;
  }
  const pinataJwt = process.env.PINATA_JWT;
  if (!pinataJwt) {
    res.status(503).json({ error: "Cloud storage is not configured." });
    return;
  }
  try {
    const pinataResponse = await fetch("https://uploads.pinata.cloud/v3/files/sign", {
      method: "POST",
      headers: { Authorization: `Bearer ${pinataJwt}`, "Content-Type": "application/json" },
      body: JSON.stringify({
        date: Math.floor(Date.now() / 1000),
        expires: 300,
        max_file_size: sizeBytes,
        allow_mime_types: ["application/octet-stream"],
        filename: `${randomUUID()}.enc`,
        cid_version: "v1"
      }),
      signal: AbortSignal.timeout(15000)
    });
    if (!pinataResponse.ok) {
      res.status(502).json({ error: "Cloud storage could not create an upload URL." });
      return;
    }
    const body = await pinataResponse.json() as { data?: unknown };
    if (typeof body.data !== "string" || !body.data.startsWith("https://")) {
      res.status(502).json({ error: "Cloud storage returned an invalid upload URL." });
      return;
    }
    res.json({ uploadUrl: body.data, expiresIn: 300, maxFileSize: sizeBytes, contentType: "application/octet-stream" });
  } catch {
    res.status(502).json({ error: "Cloud storage is temporarily unavailable." });
  }
});

app.use((_req, res) => res.status(404).json({ error: "Not found." }));

const port = Number(process.env.PORT ?? 8080);
app.listen(port, () => {
  console.log(`JUSU DRIVE API listening on port ${port}`);
});
