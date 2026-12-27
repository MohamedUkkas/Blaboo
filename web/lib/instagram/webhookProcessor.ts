import type { SenderProfileResult } from "./metaClient.ts";
import { decryptToken, extractCorrelationCode, hashId, safeLog, type EncryptedSecret } from "./security.ts";

export interface InstagramWebhookEvent {
  object?: string;
  entry?: Array<{
    id?: string;
    time?: number;
    messaging?: Array<{
      sender?: { id?: string };
      recipient?: { id?: string };
      timestamp?: number;
      message?: {
        mid?: string;
        text?: string;
        is_echo?: boolean;
        attachments?: Array<{ type?: string }>;
      };
    }>;
  }>;
}

export interface StoredCorrelation {
  code: string;
  recipientUid: string;
  promptTag?: string;
  expiresAtMs: number;
  matched?: boolean;
}

export interface WebhookStore {
  findRecipientByIgAccountId(igAccountId: string): Promise<{ ownerUid: string; igUsername: string } | null>;
  getEncryptedToken(ownerUid: string): Promise<EncryptedSecret | null>;
  claimEvent(eventKey: string, meta: { igAccountId: string; ownerUid: string; isEcho: boolean }): Promise<boolean>;
  getCorrelation(code: string): Promise<StoredCorrelation | null>;
  markCorrelationMatched(code: string, messageId: string): Promise<void>;
  upsertIdentity(ownerUid: string, identity: {
    igsid: string;
    username: string | null;
    usernameVerified: boolean;
    displayName: string | null;
    profilePicUrl: string | null;
    connectedAccountId: string;
  }): Promise<void>;
  saveInstagramMessage(ownerUid: string, msg: {
    id: string;
    recipientUid: string;
    content: string;
    promptTag?: string;
    source: "instagram_dm";
    instagramMessageId: string;
    instagramConversationId: string;
    instagramIdentityId: string;
    correlationCode?: string;
    originVerified: boolean;
    deliveryStatus: "RECEIVED";
  }): Promise<void>;
  upsertConversation(ownerUid: string, conv: {
    igsid: string;
    connectedAccountId: string;
    preview: string;
  }): Promise<void>;
  createSafeNotification(ownerUid: string, messageId: string, hasVerifiedUsername: boolean): Promise<void>;
  updateConnectionStatus(ownerUid: string, update: {
    status?: "CONNECTED" | "EXPIRED" | "ERROR";
    webhookStatus?: "SUBSCRIBED" | "ERROR";
    lastSyncedAt?: boolean;
    lastError?: string | null;
  }): Promise<void>;
}

export interface WebhookProcessSummary {
  processed: number;
  duplicates: number;
  echoesIgnored: number;
  unmatchedAccounts: number;
  invalidItems: number;
  tokenExpired: number;
}

export async function processInstagramWebhook(params: {
  payload: InstagramWebhookEvent;
  store: WebhookStore;
  tokenEncryptionKey: string;
  apiVersion: string;
  fetchProfile: (args: {
    igsid: string;
    accessToken: string;
    apiVersion: string;
  }) => Promise<SenderProfileResult>;
  nowMs?: number;
}): Promise<WebhookProcessSummary> {
  const { payload, store, tokenEncryptionKey, apiVersion, fetchProfile } = params;
  const nowMs = params.nowMs ?? Date.now();

  const summary: WebhookProcessSummary = {
    processed: 0,
    duplicates: 0,
    echoesIgnored: 0,
    unmatchedAccounts: 0,
    invalidItems: 0,
    tokenExpired: 0,
  };

  if (payload?.object !== "instagram" || !Array.isArray(payload.entry)) {
    return summary;
  }

  for (const entry of payload.entry) {
    const entryAccountId = typeof entry.id === "string" ? entry.id.trim() : "";
    if (!Array.isArray(entry.messaging)) continue;

    for (const item of entry.messaging) {
      const senderId = typeof item.sender?.id === "string" ? item.sender.id.trim() : "";
      const recipientId = typeof item.recipient?.id === "string" ? item.recipient.id.trim() : entryAccountId;
      const msg = item.message;

      if (!senderId || !recipientId || !msg) {
        summary.invalidItems += 1;
        continue;
      }

      // Handle echoes separately so outbound replies never loop back as incoming drops
      if (msg.is_echo === true || senderId === recipientId) {
        summary.echoesIgnored += 1;
        continue;
      }

      const rawText = typeof msg.text === "string" ? msg.text.trim() : "";
      const attachmentNote =
        !rawText && Array.isArray(msg.attachments) && msg.attachments.length > 0
          ? `[Instagram ${msg.attachments[0]?.type ?? "media"} attachment]`
          : "";
      const content = (rawText || attachmentNote).slice(0, 300);
      if (!content) {
        summary.invalidItems += 1;
        continue;
      }

      const recipient = await store.findRecipientByIgAccountId(recipientId);
      if (!recipient) {
        summary.unmatchedAccounts += 1;
        safeLog("info", "ig_webhook_unmatched_account", { igAccountIdHash: hashId(recipientId) });
        continue;
      }

      const mid = typeof msg.mid === "string" && msg.mid.trim() ? msg.mid.trim() : "";
      const eventSeed = mid || `${recipientId}_${senderId}_${item.timestamp ?? 0}_${hashId(content)}`;
      const eventKey = `ig_${hashId(eventSeed)}`;

      const claimed = await store.claimEvent(eventKey, {
        igAccountId: recipientId,
        ownerUid: recipient.ownerUid,
        isEcho: false,
      });
      if (!claimed) {
        summary.duplicates += 1;
        continue;
      }

      // Decrypt server-stored token to query Meta's User Profile API
      let profile: SenderProfileResult = {
        igsid: senderId,
        username: null,
        usernameVerified: false,
        displayName: null,
        profilePicUrl: null,
        tokenExpired: false,
      };

      const encryptedSecret = await store.getEncryptedToken(recipient.ownerUid);
      if (encryptedSecret) {
        try {
          const accessToken = decryptToken(encryptedSecret, tokenEncryptionKey);
          profile = await fetchProfile({ igsid: senderId, accessToken, apiVersion });
          if (profile.tokenExpired) {
            summary.tokenExpired += 1;
            await store.updateConnectionStatus(recipient.ownerUid, {
              status: "EXPIRED",
              lastError: "Instagram access token expired. Please reconnect your account.",
            });
          }
        } catch {
          safeLog("error", "ig_token_decrypt_or_lookup_failed", { ownerUidHash: hashId(recipient.ownerUid) });
          await store.updateConnectionStatus(recipient.ownerUid, {
            status: "ERROR",
            lastError: "Could not read Instagram access token. Try reconnecting.",
          });
        }
      } else {
        await store.updateConnectionStatus(recipient.ownerUid, {
          status: "EXPIRED",
          lastError: "Missing Instagram credentials. Please reconnect your account.",
        });
      }

      // Optional Blaboo attribution: only mark originVerified=true if correlation code matches
      const code = extractCorrelationCode(content);
      let verifiedCode: string | undefined;
      let promptTag: string | undefined;
      let originVerified = false;
      if (code) {
        const correlation = await store.getCorrelation(code);
        if (
          correlation &&
          correlation.recipientUid === recipient.ownerUid &&
          correlation.expiresAtMs > nowMs
        ) {
          verifiedCode = correlation.code;
          promptTag = correlation.promptTag;
          originVerified = true;
        }
      }

      const messageId = `igdm_${hashId(eventSeed)}`;

      await store.upsertIdentity(recipient.ownerUid, {
        igsid: senderId,
        username: profile.username,
        usernameVerified: profile.usernameVerified,
        displayName: profile.displayName,
        profilePicUrl: profile.profilePicUrl,
        connectedAccountId: recipientId,
      });

      await store.saveInstagramMessage(recipient.ownerUid, {
        id: messageId,
        recipientUid: recipient.ownerUid,
        content,
        promptTag,
        source: "instagram_dm",
        instagramMessageId: mid || eventKey,
        instagramConversationId: senderId,
        instagramIdentityId: senderId,
        correlationCode: verifiedCode,
        originVerified,
        deliveryStatus: "RECEIVED",
      });

      await store.upsertConversation(recipient.ownerUid, {
        igsid: senderId,
        connectedAccountId: recipientId,
        preview: "New Instagram DM",
      });

      if (verifiedCode) {
        await store.markCorrelationMatched(verifiedCode, messageId);
      }

      await store.createSafeNotification(recipient.ownerUid, messageId, profile.usernameVerified);
      await store.updateConnectionStatus(recipient.ownerUid, {
        status: profile.tokenExpired ? "EXPIRED" : "CONNECTED",
        webhookStatus: "SUBSCRIBED",
        lastSyncedAt: true,
        lastError: profile.tokenExpired ? "Instagram token expired. Please reconnect." : null,
      });

      summary.processed += 1;
      safeLog("info", "ig_dm_ingested", {
        ownerUidHash: hashId(recipient.ownerUid),
        hasVerifiedUsername: profile.usernameVerified,
        originVerified,
      });
    }
  }

  return summary;
}
