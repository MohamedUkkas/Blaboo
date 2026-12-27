import type { VercelRequest, VercelResponse } from "@vercel/node";
import { FieldValue } from "firebase-admin/firestore";
import { loadInstagramConfig, missingAdminEnvVars } from "../../lib/instagram/config.ts";
import { getAdminDb, verifyFirebaseBearerToken } from "../../lib/instagram/firebaseAdmin.ts";
import { hashId, safeLog } from "../../lib/instagram/security.ts";

export default async function handler(req: VercelRequest, res: VercelResponse) {
  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    return res.status(405).json({ error: "Method not allowed" });
  }

  const cfg = loadInstagramConfig();
  if (missingAdminEnvVars(cfg).length > 0) {
    return res.status(503).json({ error: "Server configuration incomplete." });
  }

  let uid: string;
  try {
    const auth = await verifyFirebaseBearerToken(req.headers.authorization);
    uid = auth.uid;
  } catch {
    return res.status(401).json({ error: "Authentication required." });
  }

  const deleteMessages = Boolean(req.body?.deleteMessages);

  try {
    const db = getAdminDb();
    const connRef = db.collection("users").doc(uid).collection("instagramConnections").doc("default");
    const connSnap = await connRef.get();
    const igAccountId = String(connSnap.data()?.igAccountId ?? "");

    const userSnap = await db.collection("users").doc(uid).get();
    const usernameLower = String(userSnap.data()?.usernameLower ?? "");

    const batch = db.batch();
    batch.delete(db.collection("instagramSecrets").doc(uid));
    if (igAccountId) {
      batch.delete(db.collection("instagramAccountIndex").doc(igAccountId));
    }
    batch.set(
      connRef,
      {
        ownerUid: uid,
        status: "DISCONNECTED",
        igUsername: "",
        igAccountId: "",
        webhookStatus: "PENDING",
        permissionStatus: "MISSING",
        lastError: "",
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true },
    );
    if (usernameLower) {
      batch.set(
        db.collection("publicProfiles").doc(usernameLower),
        {
          instagramConnected: false,
          instagramUsername: FieldValue.delete(),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true },
      );
    }
    await batch.commit();

    if (deleteMessages) {
      const dmSnap = await db
        .collection("users")
        .doc(uid)
        .collection("messages")
        .where("source", "==", "instagram_dm")
        .get();
      if (!dmSnap.empty) {
        const delBatch = db.batch();
        dmSnap.docs.forEach((d) => delBatch.delete(d.ref));
        await delBatch.commit();
      }
      const idSnap = await db.collection("users").doc(uid).collection("instagramIdentities").get();
      if (!idSnap.empty) {
        const idBatch = db.batch();
        idSnap.docs.forEach((d) => idBatch.delete(d.ref));
        await idBatch.commit();
      }
      const convSnap = await db.collection("users").doc(uid).collection("instagramConversations").get();
      if (!convSnap.empty) {
        const convBatch = db.batch();
        convSnap.docs.forEach((d) => convBatch.delete(d.ref));
        await convBatch.commit();
      }
    }

    safeLog("info", "ig_disconnected", { uidHash: hashId(uid), deleteMessages });
    return res.status(200).json({ ok: true });
  } catch (err) {
    safeLog("error", "ig_disconnect_failed", {
      errName: err instanceof Error ? err.name : "UnknownError",
    });
    return res.status(500).json({ error: "Could not disconnect Instagram account." });
  }
}
