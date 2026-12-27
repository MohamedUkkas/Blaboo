import type { VercelRequest, VercelResponse } from "@vercel/node";
import { FieldValue, Timestamp } from "firebase-admin/firestore";
import { loadInstagramConfig, missingAdminEnvVars, missingMetaEnvVars } from "../../lib/instagram/config.ts";
import { getAdminDb, verifyFirebaseBearerToken } from "../../lib/instagram/firebaseAdmin.ts";
import { refreshLongLivedToken } from "../../lib/instagram/metaClient.ts";
import { decryptToken, encryptToken, hashId, safeLog } from "../../lib/instagram/security.ts";

export default async function handler(req: VercelRequest, res: VercelResponse) {
  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    return res.status(405).json({ error: "Method not allowed" });
  }

  const cfg = loadInstagramConfig();
  if (missingAdminEnvVars(cfg).length > 0 || missingMetaEnvVars(cfg).length > 0) {
    return res.status(503).json({ error: "Instagram integration is not configured yet." });
  }

  let uid: string;
  try {
    const auth = await verifyFirebaseBearerToken(req.headers.authorization);
    uid = auth.uid;
  } catch {
    return res.status(401).json({ error: "Authentication required." });
  }

  try {
    const db = getAdminDb();
    const secretSnap = await db.collection("instagramSecrets").doc(uid).get();
    if (!secretSnap.exists) {
      return res.status(404).json({ error: "No connected Instagram account found." });
    }
    const d = secretSnap.data()!;
    const currentToken = decryptToken(
      {
        ciphertext: String(d.ciphertext),
        iv: String(d.iv),
        authTag: String(d.authTag),
        keyVersion: Number(d.keyVersion ?? 1),
      },
      cfg.tokenEncryptionKey,
    );

    const refreshed = await refreshLongLivedToken({ longLivedToken: currentToken });
    const encrypted = encryptToken(refreshed.accessToken, cfg.tokenEncryptionKey);
    const expiresAt = Timestamp.fromMillis(Date.now() + refreshed.expiresInSeconds * 1000);

    const batch = db.batch();
    batch.update(db.collection("instagramSecrets").doc(uid), {
      ...encrypted,
      expiresAt,
      updatedAt: FieldValue.serverTimestamp(),
    });
    batch.set(
      db.collection("users").doc(uid).collection("instagramConnections").doc("default"),
      {
        status: "CONNECTED",
        tokenExpiresAt: expiresAt,
        lastError: "",
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true },
    );
    await batch.commit();

    safeLog("info", "ig_token_refreshed", { uidHash: hashId(uid) });
    return res.status(200).json({ ok: true, expiresAtMillis: expiresAt.toMillis() });
  } catch (err) {
    safeLog("error", "ig_token_refresh_failed", {
      uidHash: hashId(uid),
      errName: err instanceof Error ? err.name : "UnknownError",
    });
    return res.status(502).json({ error: "Instagram token refresh failed. Please reconnect." });
  }
}
