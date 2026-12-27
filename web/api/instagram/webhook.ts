import type { VercelRequest, VercelResponse } from "@vercel/node";
import crypto from "node:crypto";
import { loadInstagramConfig, missingMetaEnvVars } from "../../lib/instagram/config.ts";
import { createFirestoreWebhookStore, getAdminDb } from "../../lib/instagram/firebaseAdmin.ts";
import { fetchSenderProfile } from "../../lib/instagram/metaClient.ts";
import { safeLog, verifyWebhookSignature } from "../../lib/instagram/security.ts";
import { processInstagramWebhook, type InstagramWebhookEvent } from "../../lib/instagram/webhookProcessor.ts";

// Keep raw body untouched so HMAC-SHA256 matches Meta's exact request bytes
export const config = {
  api: {
    bodyParser: false,
  },
};

async function readRawBody(req: VercelRequest): Promise<Buffer> {
  const chunks: Buffer[] = [];
  for await (const chunk of req) {
    chunks.push(typeof chunk === "string" ? Buffer.from(chunk, "utf8") : Buffer.from(chunk));
  }
  return Buffer.concat(chunks);
}

function timingSafeStringEquals(a: string, b: string): boolean {
  const ab = Buffer.from(a, "utf8");
  const bb = Buffer.from(b, "utf8");
  if (ab.length !== bb.length) return false;
  return crypto.timingSafeEqual(ab, bb);
}

export default async function handler(req: VercelRequest, res: VercelResponse) {
  const cfg = loadInstagramConfig();

  // 1. Meta Webhook Verification Challenge (GET)
  if (req.method === "GET") {
    const mode = String(req.query["hub.mode"] ?? "");
    const token = String(req.query["hub.verify_token"] ?? "");
    const challenge = String(req.query["hub.challenge"] ?? "");

    if (!cfg.webhookVerifyToken) {
      safeLog("error", "ig_webhook_missing_verify_token");
      return res.status(503).send("Webhook verify token not configured");
    }
    if (mode === "subscribe" && timingSafeStringEquals(token, cfg.webhookVerifyToken)) {
      res.setHeader("Content-Type", "text/plain");
      return res.status(200).send(challenge);
    }
    safeLog("warn", "ig_webhook_verify_failed", { mode });
    return res.status(403).send("Verification failed");
  }

  // 2. Incoming Instagram Messaging Webhook Events (POST)
  if (req.method !== "POST") {
    res.setHeader("Allow", "GET, POST");
    return res.status(405).json({ error: "Method not allowed" });
  }

  const missing = missingMetaEnvVars(cfg);
  if (missing.length > 0) {
    safeLog("error", "ig_webhook_not_configured", { missingCount: missing.length });
    return res.status(503).json({ error: "Instagram webhook integration is not configured yet." });
  }

  const rawBody = await readRawBody(req);
  const sigHeader = req.headers["x-hub-signature-256"];
  const signature = Array.isArray(sigHeader) ? sigHeader[0] : sigHeader;

  if (!verifyWebhookSignature(rawBody, signature, cfg.instagramAppSecret)) {
    safeLog("warn", "ig_webhook_invalid_signature");
    return res.status(401).json({ error: "Invalid webhook signature" });
  }

  let payload: InstagramWebhookEvent;
  try {
    payload = JSON.parse(rawBody.toString("utf8")) as InstagramWebhookEvent;
  } catch {
    return res.status(400).json({ error: "Invalid JSON payload" });
  }

  if (payload?.object !== "instagram") {
    return res.status(200).json({ ignored: true, reason: "unsupported_object" });
  }

  try {
    const db = getAdminDb();
    const store = createFirestoreWebhookStore(db);
    const summary = await processInstagramWebhook({
      payload,
      store,
      tokenEncryptionKey: cfg.tokenEncryptionKey,
      apiVersion: cfg.graphApiVersion,
      fetchProfile: fetchSenderProfile,
    });
    return res.status(200).json({ ok: true, summary });
  } catch (err) {
    safeLog("error", "ig_webhook_processing_error", {
      errName: err instanceof Error ? err.name : "UnknownError",
    });
    return res.status(500).json({ error: "Webhook processing failed" });
  }
}
