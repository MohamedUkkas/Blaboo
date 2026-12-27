import type { VercelRequest, VercelResponse } from "@vercel/node";
import { FieldValue } from "firebase-admin/firestore";
import { loadInstagramConfig, missingAdminEnvVars, missingMetaEnvVars } from "../../../lib/instagram/config.ts";
import { getAdminDb, verifyFirebaseBearerToken } from "../../../lib/instagram/firebaseAdmin.ts";
import { buildInstagramAuthorizeUrl } from "../../../lib/instagram/metaClient.ts";
import { checkRateLimit, generateOpaqueState, hashId, safeLog } from "../../../lib/instagram/security.ts";

export default async function handler(req: VercelRequest, res: VercelResponse) {
  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    return res.status(405).json({ error: "Method not allowed" });
  }

  const cfg = loadInstagramConfig();
  const missing = [...missingMetaEnvVars(cfg), ...missingAdminEnvVars(cfg)];
  if (missing.length > 0) {
    return res.status(503).json({
      error: "Instagram integration is not yet configured on the server.",
      setupRequired: true,
      missing,
    });
  }

  let uid: string;
  try {
    const auth = await verifyFirebaseBearerToken(req.headers.authorization);
    uid = auth.uid;
  } catch {
    return res.status(401).json({ error: "Authentication required." });
  }

  if (!checkRateLimit(`oauth_start_${uid}`, 8, 60_000)) {
    return res.status(429).json({ error: "Too many connection attempts. Try again in a minute." });
  }

  try {
    const state = generateOpaqueState();
    const stateHash = hashId(state);
    const db = getAdminDb();

    await db.collection("instagramOAuthStates").doc(stateHash).set({
      uid,
      expiresAtMs: Date.now() + 10 * 60_000,
      used: false,
      createdAt: FieldValue.serverTimestamp(),
    });

    const authorizeUrl = buildInstagramAuthorizeUrl({
      appId: cfg.instagramAppId,
      redirectUri: cfg.oauthRedirectUri,
      state,
    });

    safeLog("info", "ig_oauth_started", { uidHash: hashId(uid) });
    return res.status(200).json({ authorizeUrl });
  } catch (err) {
    safeLog("error", "ig_oauth_start_failed", {
      errName: err instanceof Error ? err.name : "UnknownError",
    });
    return res.status(500).json({ error: "Could not start Instagram authorization." });
  }
}
