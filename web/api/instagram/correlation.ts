import type { VercelRequest, VercelResponse } from "@vercel/node";
import { FieldValue } from "firebase-admin/firestore";
import { loadInstagramConfig, missingAdminEnvVars } from "../../lib/instagram/config.ts";
import { getAdminDb } from "../../lib/instagram/firebaseAdmin.ts";
import { checkRateLimit, generateCorrelationCode } from "../../lib/instagram/security.ts";

export default async function handler(req: VercelRequest, res: VercelResponse) {
  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    return res.status(405).json({ error: "Method not allowed" });
  }

  const rawUsername = String(req.body?.username ?? "").trim().replace(/^@+/, "").toLowerCase();
  const promptTag = String(req.body?.promptTag ?? "").trim().slice(0, 80);
  if (!/^[a-z0-9_]{3,20}$/.test(rawUsername)) {
    return res.status(400).json({ error: "Invalid recipient username." });
  }

  if (!checkRateLimit(`corr_${rawUsername}`, 25, 60_000)) {
    return res.status(429).json({ error: "Too many codes generated right now. Try again shortly." });
  }

  const cfg = loadInstagramConfig();
  if (missingAdminEnvVars(cfg).length > 0) {
    return res.status(503).json({ error: "Attribution service is not configured yet." });
  }

  const db = getAdminDb();
  const profileSnap = await db.collection("publicProfiles").doc(rawUsername).get();
  if (!profileSnap.exists) {
    return res.status(404).json({ error: "Recipient profile not found." });
  }
  const profile = profileSnap.data()!;
  if (!profile.instagramConnected || !profile.instagramUsername) {
    return res.status(409).json({ error: "This user has not connected Instagram yet." });
  }

  const code = generateCorrelationCode();
  const expiresAtMs = Date.now() + 2 * 60 * 60_000; // 2 hours
  await db.collection("instagramCorrelations").doc(code).set({
    code,
    recipientUid: String(profile.ownerUid ?? ""),
    recipientUsernameLower: rawUsername,
    promptTag,
    matched: false,
    expiresAtMs,
    createdAt: FieldValue.serverTimestamp(),
  });

  return res.status(200).json({
    code,
    expiresAtMs,
    instagramUsername: String(profile.instagramUsername),
    dmLink: `https://ig.me/m/${encodeURIComponent(String(profile.instagramUsername))}`,
  });
}
