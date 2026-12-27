const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

async function seedAlice(env) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastDate(20000);
    await db.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      username: "AliceVibes",
      usernameLower: "alicevibes",
      displayName: "Alice",
      bio: "Ask me anything!",
      avatarPreset: "electric",
      themeId: "ELECTRIC",
      onboardingComplete: true,
      accountStatus: "ACTIVE",
      totalReceived: 0,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("usernames").doc("alicevibes").set({
      ownerUid: ALICE_UID,
      username: "AliceVibes",
      usernameLower: "alicevibes",
      createdAt: ts,
    });
    await db.collection("publicProfiles").doc("alicevibes").set({
      ownerUid: ALICE_UID,
      username: "AliceVibes",
      usernameLower: "alicevibes",
      displayName: "Alice",
      bio: "Ask me anything!",
      avatarPreset: "electric",
      themeId: "ELECTRIC",
      acceptingMessages: true,
      filterSensitive: true,
      promptText: "Drop a hot take!",
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated web visitors can view public profile and drop notes, but cannot read private data", async () => {
  await seedAlice(testEnv);
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate(1000);

  // Private & list endpoints remain strictly blocked
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("usernames").doc("alicevibes").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(unauth.collection("publicProfiles").where("acceptingMessages", "==", true).get());
  await assertFails(unauth.collection("publishedCards").where("published", "==", true).get());
  await assertFails(unauth.collection("questionPrompts").where("active", "==", true).get());

  // Public profile single-doc get works for /u/{username} web links (zero PII)
  await assertSucceeds(unauth.collection("publicProfiles").doc("alicevibes").get());

  // Web visitor can send anonymous drop + safe notification + +1 totalReceived
  await assertSucceeds(
    unauth.collection("users").doc(ALICE_UID).collection("messages").doc("web_msg_1").set({
      recipientUid: ALICE_UID,
      content: "Sent from Instagram Story link!",
      promptTag: "Fun",
      status: "UNREAD",
      starred: false,
      moderationStatus: "CLEAN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    unauth.collection("users").doc(ALICE_UID).collection("notifications").doc("web_notif_1").set({
      recipientUid: ALICE_UID,
      type: "NEW_MESSAGE",
      title: "New anonymous drop",
      preview: "Open your inbox to read your new note privately.",
      referenceId: "web_msg_1",
      read: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    unauth.collection("users").doc(ALICE_UID).update({
      totalReceived: 1,
      updatedAt: ts,
    })
  );

  // Cannot read back sent message or tamper with user account
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("messages").doc("web_msg_1").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).update({ displayName: "Spoof", updatedAt: ts }));
  await assertFails(unauth.collection("users").doc(ALICE_UID).update({ totalReceived: 50, updatedAt: ts }));

  // Paused account rejects anonymous web drops
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({ accountStatus: "PAUSED" });
  });
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("messages").doc("web_msg_paused").set({
      recipientUid: ALICE_UID,
      content: "Should be blocked when paused",
      status: "UNREAD",
      starred: false,
      moderationStatus: "CLEAN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("User onboarding creates private account, username reservation, public profile, and settings", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      username: "AliceVibes",
      usernameLower: "alicevibes",
      displayName: "Alice",
      bio: "Say hi!",
      avatarPreset: "electric",
      themeId: "ELECTRIC",
      onboardingComplete: true,
      accountStatus: "ACTIVE",
      totalReceived: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("usernames").doc("alicevibes").set({
      ownerUid: ALICE_UID,
      username: "AliceVibes",
      usernameLower: "alicevibes",
      createdAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("publicProfiles").doc("alicevibes").set({
      ownerUid: ALICE_UID,
      username: "AliceVibes",
      usernameLower: "alicevibes",
      displayName: "Alice",
      bio: "Say hi!",
      avatarPreset: "electric",
      themeId: "ELECTRIC",
      acceptingMessages: true,
      filterSensitive: true,
      promptText: "What's your comfort song?",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      themeMode: "SYSTEM",
      accentTheme: "ELECTRIC",
      acceptingMessages: true,
      filterSensitive: true,
      requirePromptContext: false,
      blockLinksInMessages: true,
      lockScreenPrivacy: true,
      notifyNewMessages: true,
      notifyModeration: true,
      showWatermarkOnCards: true,
      updatedAt: ts,
    })
  );

  // Reject listing private users or usernames (anti-enumeration)
  await assertFails(alice.collection("users").get());
  await assertFails(alice.collection("usernames").get());

  // Reject cross-user private account read
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("settings").get());
});

test("Username squatting and ghost fields are rejected", async () => {
  await seedAlice(testEnv);
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);

  // Bob cannot overwrite Alice's username reservation
  await assertFails(
    bob.collection("usernames").doc("alicevibes").set({
      ownerUid: BOB_UID,
      username: "AliceVibes",
      usernameLower: "alicevibes",
      createdAt: ts,
    })
  );

  // Ghost field rejected on create
  await assertFails(
    bob.collection("usernames").doc("bobcool").set({
      ownerUid: BOB_UID,
      username: "BobCool",
      usernameLower: "bobcool",
      isAdmin: true,
      createdAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    bob.collection("usernames").doc("bobcool").set({
      ownerUid: BOB_UID,
      username: "BobCool",
      usernameLower: "bobcool",
      createdAt: new Date(Date.now() + 60000),
    })
  );
});

test("Anonymous message submission protects sender privacy and isolates inbox", async () => {
  await seedAlice(testEnv);
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(1000);

  // Valid anonymous message (NO senderUid, NO id)
  await assertSucceeds(
    bob.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      recipientUid: ALICE_UID,
      content: "What's the best song you discovered this week?",
      promptTag: "Fun",
      status: "UNREAD",
      starred: false,
      moderationStatus: "CLEAN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid privacy-safe notification (no raw message text)
  await assertSucceeds(
    bob.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      recipientUid: ALICE_UID,
      type: "NEW_MESSAGE",
      title: "New anonymous drop",
      preview: "Open your inbox to read your new note.",
      referenceId: "msg_1",
      read: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid atomic totalReceived increment
  await assertSucceeds(
    bob.collection("users").doc(ALICE_UID).update({
      totalReceived: 1,
      updatedAt: ts,
    })
  );

  // Sender CANNOT include senderUid or id field
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("messages").doc("msg_bad").set({
      recipientUid: ALICE_UID,
      senderUid: BOB_UID,
      content: "Trying to leak sender",
      status: "UNREAD",
      starred: false,
      moderationStatus: "CLEAN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Sender CANNOT tamper with recipient's profile fields
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: ts,
    })
  );

  // Sender CANNOT jump totalReceived by > 1
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      totalReceived: 99,
      updatedAt: ts,
    })
  );

  // Sender CANNOT read Alice's inbox
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").get());

  // Recipient CAN list inbox, mark read, star, attach replyId, and delete
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").update({
      status: "READ",
      starred: true,
      replyId: "reply_1",
      updatedAt: pastDate(500),
    })
  );

  // Recipient CANNOT mutate immutable message content
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").update({
      content: "Rewritten message",
      updatedAt: pastDate(200),
    })
  );
});

test("Replies, published cards, reports, blocks, and aligned queries", async () => {
  await seedAlice(testEnv);
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);

  // Reply creation & update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("replies").doc("reply_1").set({
      recipientUid: ALICE_UID,
      messageId: "msg_1",
      questionText: "What's your comfort show?",
      responseText: "Always rewatching classics on rainy nights!",
      templateId: "PLAYFUL",
      showIdentity: true,
      showWatermark: true,
      publicationStatus: "PUBLISHED",
      publishedAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("replies").get());

  // Consent-published showcase card
  await assertSucceeds(
    alice.collection("publishedCards").doc("card_1").set({
      ownerUid: ALICE_UID,
      username: "AliceVibes",
      displayName: "Alice",
      questionText: "What's your comfort show?",
      responseText: "Always rewatching classics on rainy nights!",
      templateId: "PLAYFUL",
      showIdentity: true,
      showWatermark: true,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered community query succeeds; unfiltered query fails
  await assertSucceeds(bob.collection("publishedCards").where("published", "==", true).get());
  await assertFails(bob.collection("publishedCards").get());

  // Public profiles filtered query succeeds; unfiltered query fails
  await assertSucceeds(bob.collection("publicProfiles").where("acceptingMessages", "==", true).get());
  await assertFails(bob.collection("publicProfiles").get());

  // Bob cannot delete Alice's published card
  await assertFails(bob.collection("publishedCards").doc("card_1").delete());

  // Reports and blocks
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      targetType: "MESSAGE",
      targetId: "msg_1",
      reason: "Harassment",
      details: "Unkind comment",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("blocks").doc("blk_1").set({
      recipientUid: ALICE_UID,
      sourceToken: "src_hash_98af",
      reason: "Repeated spam",
      createdAt: ts,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("reports").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("blocks").get());
});

test("Instagram DM security rules block spoofing, cross-user reads, and all client token access", async () => {
  await seedAlice(testEnv);
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate(1500);

  // Seed server-written Instagram docs with rules disabled
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("instagramSecrets").doc(ALICE_UID).set({
      ciphertext: "enc_secret",
      iv: "iv",
      authTag: "tag",
      keyVersion: 1,
    });
    await db.collection("instagramAccountIndex").doc("ig_100").set({
      ownerUid: ALICE_UID,
      igUsername: "alice_ig",
    });
    await db.collection("instagramWebhookEvents").doc("evt_1").set({
      ownerUid: ALICE_UID,
    });
    await db.collection("instagramOAuthStates").doc("st_1").set({
      uid: ALICE_UID,
    });
    await db.collection("instagramCorrelations").doc("BLAB-123456").set({
      recipientUid: ALICE_UID,
    });
    await db.collection("users").doc(ALICE_UID).collection("instagramConnections").doc("default").set({
      ownerUid: ALICE_UID,
      igUsername: "alice_ig",
      status: "CONNECTED",
    });
    await db.collection("users").doc(ALICE_UID).collection("instagramIdentities").doc("igsid_99").set({
      igsid: "igsid_99",
      username: "verified_friend",
      usernameVerified: true,
    });
  });

  // Unauthenticated and signed-in clients CANNOT spoof source=instagram_dm or identity fields
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("messages").doc("spoof_1").set({
      recipientUid: ALICE_UID,
      content: "Spoofed DM",
      source: "instagram_dm",
      status: "UNREAD",
      starred: false,
      moderationStatus: "CLEAN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("messages").doc("spoof_2").set({
      recipientUid: ALICE_UID,
      content: "Spoofed identity",
      source: "anonymous",
      instagramIdentityId: "igsid_99",
      status: "UNREAD",
      starred: false,
      moderationStatus: "CLEAN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Explicit anonymous source still works for public web drops
  await assertSucceeds(
    unauth.collection("users").doc(ALICE_UID).collection("messages").doc("anon_explicit").set({
      recipientUid: ALICE_UID,
      content: "Explicit anonymous drop",
      source: "anonymous",
      status: "UNREAD",
      starred: false,
      moderationStatus: "CLEAN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner can read connection status & verified identities, and disconnect/delete; cannot forge them
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("instagramConnections").doc("default").get());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("instagramIdentities").get());
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("instagramConnections").doc("default").set({
      status: "CONNECTED",
    })
  );

  // Other users strictly denied
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("instagramConnections").doc("default").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("instagramIdentities").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("instagramConversations").get());

  // Server-only collections are completely blocked to ALL clients (even owner)
  await assertFails(alice.collection("instagramSecrets").doc(ALICE_UID).get());
  await assertFails(alice.collection("instagramAccountIndex").doc("ig_100").get());
  await assertFails(alice.collection("instagramWebhookEvents").doc("evt_1").get());
  await assertFails(alice.collection("instagramOAuthStates").doc("st_1").get());
  await assertFails(alice.collection("instagramCorrelations").doc("BLAB-123456").get());
  await assertFails(unauth.collection("instagramSecrets").doc(ALICE_UID).get());
});

