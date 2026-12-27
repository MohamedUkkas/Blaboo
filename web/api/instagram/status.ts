import type { VercelRequest, VercelResponse } from "@vercel/node";
import { loadInstagramConfig, missingAdminEnvVars } from "../../lib/instagram/config.ts";
import { getAdminDb, verifyFirebaseBearerToken } from "../../lib/instagram/firebaseAdmin.ts";

export default async function handler(req: VercelRequest, res: VercelResponse) {
  if (req.method !== "GET") {
    res.setHeader("Allow", "GET");
    return res.status(405).json({ error: "Method not allowed" });
  }

  const cfg = loadInstagramConfig();
  if (missingAdminEnvVars(cfg).length > 0) {
    return res.status(200).json({
      configured: false,
      status: "DISCONNECTED",
      message: "Instagram server integration awaits Meta & Firebase Admin environment variables.",
    });
  }

  let uid: string;
  try {
    const auth = await verifyFirebaseBearerToken(req.headers.authorization);
    uid = auth.uid;
  } catch {
    return res.status(401).json({ error: "Authentication required." });
  }

  const snap = await getAdminDb()
    .collection("users")
    .doc(uid)
    .collection("instagramConnections")
    .doc("default")
    .get();

  if (!snap.exists) {
    return res.status(200).json({ configured: true, status: "DISCONNECTED" });
  }
  const d = snap.data()!;
  return res.status(200).json({
    configured: true,
    status: String(d.status ?? "DISCONNECTED"),
    igUsername: String(d.igUsername ?? ""),
    permissionStatus: String(d.permissionStatus ?? "MISSING"),
    webhookStatus: String(d.webhookStatus ?? "PENDING"),
    lastError: String(d.lastError ?? ""),
    lastSyncedAt: d.lastSyncedAt ?? null,
    tokenExpiresAt: d.tokenExpiresAt ?? null,
  });
}
