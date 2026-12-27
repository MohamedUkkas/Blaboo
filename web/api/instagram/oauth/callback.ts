import type { VercelRequest, VercelResponse } from "@vercel/node";
import { FieldValue, Timestamp } from "firebase-admin/firestore";
import { loadInstagramConfig, missingAdminEnvVars, missingMetaEnvVars } from "../../../lib/instagram/config.ts";
import { getAdminDb } from "../../../lib/instagram/firebaseAdmin.ts";
import {
  exchangeCodeForShortLivedToken,
  exchangeForLongLivedToken,
  fetchOwnInstagramProfile,
  subscribeAccountWebhooks,
} from "../../../lib/instagram/metaClient.ts";
import { encryptToken, hashId, safeLog } from "../../../lib/instagram/security.ts";

function redirectStatus(res: VercelResponse, origin: string, status: string, detail?: string) {
  const base = origin || "https://web-five-tan-62.vercel.app";
  const url = new URL(`${base}/instagram-connected`);
  url.searchParams.set("status", status);
  if (detail) url.searchParams.set("detail", detail.slice(0, 120));
  return res.redirect(302, url.toString());
}

export default async function handler(req: VercelRequest, res: VercelResponse) {
  if (req.method !== "GET") {
    res.setHeader("Allow", "GET");
    return res.status(405).send("Method not allowed");
  }

  const cfg = loadInstagramConfig();
  const origin = cfg.publicWebOrigin;

  if (req.query.error) {
    return redirectStatus(res, origin, "cancelled", String(req.query.error_description ?? "Authorization cancelled."));
  }

  const code = String(req.query.code ?? "").trim();
  const state = String(req.query.state ?? "").trim();
  if (!code || !state) {
    return redirectStatus(res, origin, "error", "Missing authorization code or state.");
  }

  const missing = [...missingMetaEnvVars(cfg), ...missingAdminEnvVars(cfg)];
  if (missing.length > 0) {
    return redirectStatus(res, origin, "error", "Server Instagram configuration is incomplete.");
  }

  const db = getAdminDb();
  const stateRef = db.collection("instagramOAuthStates").doc(hashId(state));

  let uid = "";
  try {
    await db.runTransaction(async (tx) => {
      const snap = await tx.get(stateRef);
      if (!snap.exists) throw new Error("INVALID_STATE");
      const d = snap.data()!;
      if (d.used === true || Number(d.expiresAtMs ?? 0) < Date.now()) {
        throw new Error("EXPIRED_STATE");
      }
      uid = String(d.uid ?? "");
      if (!uid) throw new Error("INVALID_STATE");
      tx.update(stateRef, { used: true, usedAt: FieldValue.serverTimestamp() });
    });
  } catch {
    return redirectStatus(res, origin, "error", "Invalid or expired connection link. Please retry.");
  }

  try {
    const shortLived = await exchangeCodeForShortLivedToken({
      appId: cfg.instagramAppId,
      appSecret: cfg.instagramAppSecret,
      redirectUri: cfg.oauthRedirectUri,
      code,
    });

    const longLived = await exchangeForLongLivedToken({
      appSecret: cfg.instagramAppSecret,
      shortLivedToken: shortLived.accessToken,
    });

    const profile = await fetchOwnInstagramProfile({
      accessToken: longLived.accessToken,
      apiVersion: cfg.graphApiVersion,
    });

    const igAccountId = profile.userId || shortLived.userId;
    if (!igAccountId) {
      throw new Error("Meta did not return an Instagram account ID.");
    }

    const subscribed = await subscribeAccountWebhooks({
      igAccountId,
      accessToken: longLived.accessToken,
      apiVersion: cfg.graphApiVersion,
    });

    const encrypted = encryptToken(longLived.accessToken, cfg.tokenEncryptionKey);
    const expiresAt = Timestamp.fromMillis(Date.now() + longLived.expiresInSeconds * 1000);

    const userSnap = await db.collection("users").doc(uid).get();
    const usernameLower = String(userSnap.data()?.usernameLower ?? "");

    const batch = db.batch();
    batch.set(db.collection("instagramSecrets").doc(uid), {
      ...encrypted,
      igAccountId,
      expiresAt,
      updatedAt: FieldValue.serverTimestamp(),
    });
    batch.set(db.collection("instagramAccountIndex").doc(igAccountId), {
      ownerUid: uid,
      igUsername: profile.username,
      connectedAt: FieldValue.serverTimestamp(),
    });
    batch.set(db.collection("users").doc(uid).collection("instagramConnections").doc("default"), {
      ownerUid: uid,
      igAccountId,
      igUsername: profile.username,
      accountType: profile.accountType ?? "PROFESSIONAL",
      status: "CONNECTED",
      permissionStatus: subscribed ? "GRANTED" : "PENDING_REVIEW",
      webhookStatus: subscribed ? "SUBSCRIBED" : "PENDING",
      tokenExpiresAt: expiresAt,
      lastSyncedAt: FieldValue.serverTimestamp(),
      lastError: "",
      updatedAt: FieldValue.serverTimestamp(),
    });
    if (usernameLower) {
      batch.set(
        db.collection("publicProfiles").doc(usernameLower),
        {
          instagramConnected: true,
          instagramUsername: profile.username,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true },
      );
    }
    await batch.commit();

    safeLog("info", "ig_oauth_connected", {
      uidHash: hashId(uid),
      webhookSubscribed: subscribed,
    });
    return redirectStatus(res, origin, "connected", profile.username);
  } catch (err) {
    safeLog("error", "ig_oauth_callback_failed", {
      uidHash: hashId(uid),
      errName: err instanceof Error ? err.name : "UnknownError",
    });
    return redirectStatus(res, origin, "error", "Could not complete Instagram connection.");
  }
}
