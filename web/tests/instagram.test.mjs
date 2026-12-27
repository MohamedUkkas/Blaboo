import assert from "node:assert/strict";
import crypto from "node:crypto";
import test from "node:test";
import { buildInstagramAuthorizeUrl, fetchSenderProfile } from "../lib/instagram/metaClient.ts";
import {
  decryptToken,
  encryptToken,
  extractCorrelationCode,
  generateCorrelationCode,
  verifyWebhookSignature,
} from "../lib/instagram/security.ts";
import { processInstagramWebhook } from "../lib/instagram/webhookProcessor.ts";

const TEST_KEY_HEX = crypto.randomBytes(32).toString("hex");
const TEST_APP_SECRET = "test_meta_app_secret_12345";

function signBody(rawBody, secret = TEST_APP_SECRET) {
  return "sha256=" + crypto.createHmac("sha256", secret).update(rawBody).digest("hex");
}

function createInMemoryStore(seed = {}) {
  const accounts = new Map(Object.entries(seed.accounts ?? {}));
  const tokens = new Map(Object.entries(seed.tokens ?? {}));
  const correlations = new Map(Object.entries(seed.correlations ?? {}));
  const events = new Set();
  const identities = new Map();
  const messages = new Map();
  const conversations = new Map();
  const notifications = [];
  const statuses = new Map();

  return {
    identities,
    messages,
    conversations,
    notifications,
    statuses,
    correlations,
    async findRecipientByIgAccountId(id) {
      return accounts.get(id) ?? null;
    },
    async getEncryptedToken(uid) {
      return tokens.get(uid) ?? null;
    },
    async claimEvent(eventKey) {
      if (events.has(eventKey)) return false;
      events.add(eventKey);
      return true;
    },
    async getCorrelation(code) {
      return correlations.get(code) ?? null;
    },
    async markCorrelationMatched(code, messageId) {
      const c = correlations.get(code);
      if (c) c.matched = messageId;
    },
    async upsertIdentity(ownerUid, identity) {
      identities.set(`${ownerUid}:${identity.igsid}`, identity);
    },
    async saveInstagramMessage(ownerUid, msg) {
      messages.set(`${ownerUid}:${msg.id}`, msg);
    },
    async upsertConversation(ownerUid, conv) {
      conversations.set(`${ownerUid}:${conv.igsid}`, conv);
    },
    async createSafeNotification(ownerUid, messageId, hasVerifiedUsername) {
      notifications.push({ ownerUid, messageId, hasVerifiedUsername });
    },
    async updateConnectionStatus(ownerUid, update) {
      statuses.set(ownerUid, { ...(statuses.get(ownerUid) ?? {}), ...update });
    },
  };
}

test("HMAC-SHA256 webhook signature verification accepts valid and rejects tampered payloads", () => {
  const raw = JSON.stringify({ object: "instagram", entry: [] });
  const validSig = signBody(raw);

  assert.equal(verifyWebhookSignature(raw, validSig, TEST_APP_SECRET), true);
  assert.equal(verifyWebhookSignature(raw + " ", validSig, TEST_APP_SECRET), false);
  assert.equal(verifyWebhookSignature(raw, "sha256=" + "0".repeat(64), TEST_APP_SECRET), false);
  assert.equal(verifyWebhookSignature(raw, "invalid-header", TEST_APP_SECRET), false);
  assert.equal(verifyWebhookSignature(raw, undefined, TEST_APP_SECRET), false);
  assert.equal(verifyWebhookSignature(raw, validSig, "wrong_secret"), false);
});

test("AES-256-GCM token encryption roundtrips and rejects tampering", () => {
  const plaintext = "IGQWRP_long_lived_test_token_abc123";
  const encrypted = encryptToken(plaintext, TEST_KEY_HEX);
  assert.notEqual(encrypted.ciphertext, plaintext);
  assert.equal(decryptToken(encrypted, TEST_KEY_HEX), plaintext);

  const tampered = { ...encrypted, ciphertext: Buffer.from("tampered").toString("base64") };
  assert.throws(() => decryptToken(tampered, TEST_KEY_HEX));
});

test("Correlation code generation and extraction work reliably", () => {
  const code = generateCorrelationCode();
  assert.match(code, /^BLAB-[A-Z0-9]{6}$/);
  assert.equal(extractCorrelationCode(`Hey! ${code.toLowerCase()} love your posts`), code);
  assert.equal(extractCorrelationCode("Just a normal DM with no code"), null);
});

test("OAuth authorize URL uses official Instagram Login endpoint and current scopes", () => {
  const url = new URL(
    buildInstagramAuthorizeUrl({
      appId: "1234567890",
      redirectUri: "https://web-five-tan-62.vercel.app/api/instagram/oauth/callback",
      state: "opaque_state_token",
    }),
  );
  assert.equal(url.origin + url.pathname, "https://www.instagram.com/oauth/authorize");
  assert.equal(url.searchParams.get("scope"), "instagram_business_basic,instagram_business_manage_messages");
  assert.equal(url.searchParams.get("state"), "opaque_state_token");
});

test("Incoming DM retrieves verified username, attributes correlation code, and stores identity separately", async () => {
  const code = "BLAB-7K4M9P";
  const store = createInMemoryStore({
    accounts: { ig_acc_1: { ownerUid: "user_alice", igUsername: "alice_creator" } },
    tokens: { user_alice: encryptToken("valid_tok", TEST_KEY_HEX) },
    correlations: {
      [code]: { code, recipientUid: "user_alice", promptTag: "Fun", expiresAtMs: Date.now() + 60_000 },
    },
  });

  const payload = {
    object: "instagram",
    entry: [
      {
        id: "ig_acc_1",
        messaging: [
          {
            sender: { id: "igsid_sender_42" },
            recipient: { id: "ig_acc_1" },
            timestamp: 1735300000000,
            message: { mid: "mid.1001", text: `${code} What is your go-to coffee?` },
          },
        ],
      },
    ],
  };

  const summary = await processInstagramWebhook({
    payload,
    store,
    tokenEncryptionKey: TEST_KEY_HEX,
    apiVersion: "v27.0",
    fetchProfile: async ({ igsid }) => ({
      igsid,
      username: "real_sender_handle",
      usernameVerified: true,
      displayName: "Maya",
      profilePicUrl: "https://example.com/pic.jpg",
      tokenExpired: false,
    }),
  });

  assert.equal(summary.processed, 1);
  assert.equal(summary.duplicates, 0);

  const savedMsg = [...store.messages.values()][0];
  assert.equal(savedMsg.source, "instagram_dm");
  assert.equal(savedMsg.originVerified, true);
  assert.equal(savedMsg.correlationCode, code);
  assert.equal(savedMsg.promptTag, "Fun");
  assert.equal(savedMsg.instagramIdentityId, "igsid_sender_42");
  // Sender username must live separately in instagramIdentities, NOT inside message body metadata
  assert.equal("username" in savedMsg, false);

  const identity = store.identities.get("user_alice:igsid_sender_42");
  assert.equal(identity.username, "real_sender_handle");
  assert.equal(identity.usernameVerified, true);
});

test("Missing username from Meta never fabricates a handle and unattributed DM sets originVerified=false", async () => {
  const store = createInMemoryStore({
    accounts: { ig_acc_1: { ownerUid: "user_alice", igUsername: "alice_creator" } },
    tokens: { user_alice: encryptToken("valid_tok", TEST_KEY_HEX) },
  });

  const payload = {
    object: "instagram",
    entry: [
      {
        id: "ig_acc_1",
        messaging: [
          {
            sender: { id: "igsid_private_9" },
            recipient: { id: "ig_acc_1" },
            timestamp: 1735300001000,
            message: { mid: "mid.2002", text: "Hello from regular DM" },
          },
        ],
      },
    ],
  };

  const summary = await processInstagramWebhook({
    payload,
    store,
    tokenEncryptionKey: TEST_KEY_HEX,
    apiVersion: "v27.0",
    fetchProfile: async ({ igsid }) => ({
      igsid,
      username: null,
      usernameVerified: false,
      displayName: null,
      profilePicUrl: null,
      tokenExpired: false,
    }),
  });

  assert.equal(summary.processed, 1);
  const savedMsg = [...store.messages.values()][0];
  assert.equal(savedMsg.originVerified, false);
  assert.equal(savedMsg.correlationCode, undefined);
  const identity = store.identities.get("user_alice:igsid_private_9");
  assert.equal(identity.username, null);
  assert.equal(identity.usernameVerified, false);
});

test("Duplicate webhook events and message echoes are skipped cleanly", async () => {
  const store = createInMemoryStore({
    accounts: { ig_acc_1: { ownerUid: "user_alice", igUsername: "alice_creator" } },
    tokens: { user_alice: encryptToken("valid_tok", TEST_KEY_HEX) },
  });

  const payload = {
    object: "instagram",
    entry: [
      {
        id: "ig_acc_1",
        messaging: [
          {
            sender: { id: "ig_acc_1" },
            recipient: { id: "igsid_sender_42" },
            message: { mid: "mid.echo", text: "Outbound echo", is_echo: true },
          },
          {
            sender: { id: "igsid_sender_42" },
            recipient: { id: "ig_acc_1" },
            message: { mid: "mid.dup", text: "Hi there" },
          },
        ],
      },
    ],
  };

  const first = await processInstagramWebhook({
    payload,
    store,
    tokenEncryptionKey: TEST_KEY_HEX,
    apiVersion: "v27.0",
    fetchProfile: async ({ igsid }) => ({
      igsid,
      username: "dup_user",
      usernameVerified: true,
      displayName: null,
      profilePicUrl: null,
      tokenExpired: false,
    }),
  });
  const second = await processInstagramWebhook({
    payload,
    store,
    tokenEncryptionKey: TEST_KEY_HEX,
    apiVersion: "v27.0",
    fetchProfile: async ({ igsid }) => ({
      igsid,
      username: "dup_user",
      usernameVerified: true,
      displayName: null,
      profilePicUrl: null,
      tokenExpired: false,
    }),
  });

  assert.equal(first.processed, 1);
  assert.equal(first.echoesIgnored, 1);
  assert.equal(second.processed, 0);
  assert.equal(second.duplicates, 1);
  assert.equal(second.echoesIgnored, 1);
  assert.equal(store.messages.size, 1);
});

test("Expired Meta access token marks connection EXPIRED without losing the DM", async () => {
  const store = createInMemoryStore({
    accounts: { ig_acc_1: { ownerUid: "user_alice", igUsername: "alice_creator" } },
    tokens: { user_alice: encryptToken("expired_tok", TEST_KEY_HEX) },
  });

  const payload = {
    object: "instagram",
    entry: [
      {
        id: "ig_acc_1",
        messaging: [
          {
            sender: { id: "igsid_x" },
            recipient: { id: "ig_acc_1" },
            message: { mid: "mid.exp", text: "Still delivered" },
          },
        ],
      },
    ],
  };

  const res = await processInstagramWebhook({
    payload,
    store,
    tokenEncryptionKey: TEST_KEY_HEX,
    apiVersion: "v27.0",
    fetchProfile: async ({ igsid }) =>
      fetchSenderProfile({
        igsid,
        accessToken: "expired_tok",
        apiVersion: "v27.0",
        fetchImpl: async () =>
          new Response(JSON.stringify({ error: { code: 190, message: "Session expired" } }), {
            status: 401,
          }),
      }),
  });

  assert.equal(res.processed, 1);
  assert.equal(res.tokenExpired, 1);
  assert.equal(store.statuses.get("user_alice").status, "EXPIRED");
  assert.equal(store.messages.size, 1);
});
