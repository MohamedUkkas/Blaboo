import { cert, getApps, initializeApp, type App } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore, type Firestore } from "firebase-admin/firestore";
import { loadInstagramConfig, missingAdminEnvVars } from "./config.ts";
import type { EncryptedSecret } from "./security.ts";
import type { StoredCorrelation, WebhookStore } from "./webhookProcessor.ts";

let adminApp: App | null = null;
let adminDb: Firestore | null = null;

export function getAdminApp(): App {
  const cfg = loadInstagramConfig();
  const missing = missingAdminEnvVars(cfg);
  if (missing.length > 0) {
    throw new Error(`Missing Firebase Admin env vars: ${missing.join(", ")}`);
  }
  if (!adminApp) {
    adminApp =
      getApps()[0] ??
      initializeApp({
        credential: cert({
          projectId: cfg.firebaseProjectId,
          clientEmail: cfg.firebaseClientEmail,
          privateKey: cfg.firebasePrivateKey,
        }),
      });
  }
  return adminApp;
}

export function getAdminDb(): Firestore {
  const cfg = loadInstagramConfig();
  if (!adminDb) {
    // Always target the named Firestore database shared with Blaboo Android & Web
    adminDb = getFirestore(getAdminApp(), cfg.firebaseDatabaseId);
  }
  return adminDb;
}

export async function verifyFirebaseBearerToken(authHeader: string | undefined): Promise<{ uid: string }> {
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    throw new Error("UNAUTHORIZED");
  }
  const token = authHeader.slice("Bearer ".length).trim();
  if (!token) throw new Error("UNAUTHORIZED");
  const decoded = await getAuth(getAdminApp()).verifyIdToken(token);
  return { uid: decoded.uid };
}

export function createFirestoreWebhookStore(db: Firestore): WebhookStore {
  return {
    async findRecipientByIgAccountId(igAccountId) {
      const snap = await db.collection("instagramAccountIndex").doc(igAccountId).get();
      if (!snap.exists) return null;
      const d = snap.data();
      if (!d || typeof d.ownerUid !== "string") return null;
      return {
        ownerUid: d.ownerUid,
        igUsername: typeof d.igUsername === "string" ? d.igUsername : "",
      };
    },

    async getEncryptedToken(ownerUid) {
      const snap = await db.collection("instagramSecrets").doc(ownerUid).get();
      if (!snap.exists) return null;
      const d = snap.data();
      if (!d || typeof d.ciphertext !== "string" || typeof d.iv !== "string" || typeof d.authTag !== "string") {
        return null;
      }
      return {
        ciphertext: d.ciphertext,
        iv: d.iv,
        authTag: d.authTag,
        keyVersion: Number(d.keyVersion ?? 1),
      } satisfies EncryptedSecret;
    },

    async claimEvent(eventKey, meta) {
      const ref = db.collection("instagramWebhookEvents").doc(eventKey);
      try {
        await ref.create({
          igAccountId: meta.igAccountId,
          ownerUid: meta.ownerUid,
          isEcho: meta.isEcho,
          processedAt: FieldValue.serverTimestamp(),
        });
        return true;
      } catch (err) {
        const code = typeof err === "object" && err !== null && "code" in err ? (err as { code?: unknown }).code : "";
        if (code === 6 || code === "already-exists") return false;
        throw err;
      }
    },

    async getCorrelation(code): Promise<StoredCorrelation | null> {
      const snap = await db.collection("instagramCorrelations").doc(code).get();
      if (!snap.exists) return null;
      const d = snap.data();
      if (!d || typeof d.recipientUid !== "string") return null;
      return {
        code,
        recipientUid: d.recipientUid,
        promptTag: typeof d.promptTag === "string" ? d.promptTag : undefined,
        expiresAtMs: Number(d.expiresAtMs ?? 0),
        matched: Boolean(d.matched),
      };
    },

    async markCorrelationMatched(code, messageId) {
      await db.collection("instagramCorrelations").doc(code).update({
        matched: true,
        matchedMessageId: messageId,
        matchedAt: FieldValue.serverTimestamp(),
      });
    },

    async upsertIdentity(ownerUid, identity) {
      const ref = db.collection("users").doc(ownerUid).collection("instagramIdentities").doc(identity.igsid);
      const payload: Record<string, unknown> = {
        igsid: identity.igsid,
        usernameVerified: identity.usernameVerified,
        connectedAccountId: identity.connectedAccountId,
        updatedAt: FieldValue.serverTimestamp(),
      };
      if (identity.username) payload.username = identity.username;
      if (identity.displayName) payload.displayName = identity.displayName;
      if (identity.profilePicUrl) payload.profilePicUrl = identity.profilePicUrl;
      await ref.set(payload, { merge: true });
    },

    async saveInstagramMessage(ownerUid, msg) {
      const ref = db.collection("users").doc(ownerUid).collection("messages").doc(msg.id);
      const payload: Record<string, unknown> = {
        recipientUid: msg.recipientUid,
        content: msg.content,
        status: "UNREAD",
        starred: false,
        moderationStatus: "CLEAN",
        source: msg.source,
        instagramMessageId: msg.instagramMessageId,
        instagramConversationId: msg.instagramConversationId,
        instagramIdentityId: msg.instagramIdentityId,
        originVerified: msg.originVerified,
        deliveryStatus: msg.deliveryStatus,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      };
      if (msg.promptTag) payload.promptTag = msg.promptTag;
      if (msg.correlationCode) payload.correlationCode = msg.correlationCode;
      await ref.set(payload);

      await db.collection("users").doc(ownerUid).update({
        totalReceived: FieldValue.increment(1),
        updatedAt: FieldValue.serverTimestamp(),
      });
    },

    async upsertConversation(ownerUid, conv) {
      await db
        .collection("users")
        .doc(ownerUid)
        .collection("instagramConversations")
        .doc(conv.igsid)
        .set(
          {
            igsid: conv.igsid,
            connectedAccountId: conv.connectedAccountId,
            lastMessagePreview: conv.preview,
            messageCount: FieldValue.increment(1),
            lastMessageAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true },
        );
    },

    async createSafeNotification(ownerUid, messageId, hasVerifiedUsername) {
      await db
        .collection("users")
        .doc(ownerUid)
        .collection("notifications")
        .add({
          recipientUid: ownerUid,
          type: "NEW_MESSAGE",
          title: "New Instagram DM",
          preview: hasVerifiedUsername
            ? "Open your inbox to view your new Instagram message."
            : "Open your inbox to view your new message.",
          referenceId: messageId,
          read: false,
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
    },

    async updateConnectionStatus(ownerUid, update) {
      const payload: Record<string, unknown> = {
        updatedAt: FieldValue.serverTimestamp(),
      };
      if (update.status) payload.status = update.status;
      if (update.webhookStatus) payload.webhookStatus = update.webhookStatus;
      if (update.lastSyncedAt) payload.lastSyncedAt = FieldValue.serverTimestamp();
      if ("lastError" in update) payload.lastError = update.lastError ?? "";
      await db
        .collection("users")
        .doc(ownerUid)
        .collection("instagramConnections")
        .doc("default")
        .set(payload, { merge: true });
    },
  };
}
