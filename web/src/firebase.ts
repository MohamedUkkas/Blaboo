import { initializeApp, type FirebaseApp } from "firebase/app";
import {
  collection,
  doc,
  getDoc,
  getFirestore,
  increment,
  serverTimestamp,
  writeBatch,
  type Firestore,
} from "firebase/firestore";
import type { ModerationStatus } from "./config";

const firebaseConfig = {
  apiKey: (import.meta.env.VITE_FIREBASE_API_KEY as string | undefined)?.trim() || "",
  authDomain: (import.meta.env.VITE_FIREBASE_AUTH_DOMAIN as string | undefined)?.trim() || "",
  projectId: (import.meta.env.VITE_FIREBASE_PROJECT_ID as string | undefined)?.trim() || "",
  storageBucket: (import.meta.env.VITE_FIREBASE_STORAGE_BUCKET as string | undefined)?.trim() || "",
  messagingSenderId:
    (import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID as string | undefined)?.trim() || "",
};

const databaseId = (import.meta.env.VITE_FIREBASE_DATABASE_ID as string | undefined)?.trim() || "";

export const isFirebaseConfigured = Boolean(
  firebaseConfig.apiKey && firebaseConfig.projectId && databaseId,
);

let appInstance: FirebaseApp | null = null;
let dbInstance: Firestore | null = null;

function getDb(): Firestore {
  if (!isFirebaseConfigured) {
    throw new Error("This website is missing its Firebase environment variables.");
  }
  if (!appInstance) {
    appInstance = initializeApp(firebaseConfig);
  }
  if (!dbInstance) {
    // Always target the named Firestore database shared with the Android app
    dbInstance = getFirestore(appInstance, databaseId);
  }
  return dbInstance;
}

export interface PublicProfile {
  ownerUid: string;
  username: string;
  usernameLower: string;
  displayName: string;
  bio: string;
  avatarPreset: string;
  themeId: string;
  acceptingMessages: boolean;
  filterSensitive: boolean;
  promptText: string;
  instagramConnected: boolean;
  instagramUsername: string;
}

export async function fetchPublicProfile(rawUsername: string): Promise<PublicProfile | null> {
  const db = getDb();
  const usernameLower = rawUsername.trim().replace(/^@+/, "").toLowerCase();
  const ref = doc(db, "publicProfiles", usernameLower);
  const snap = await getDoc(ref);
  if (!snap.exists()) return null;

  const data = snap.data();
  return {
    ownerUid: String(data.ownerUid ?? ""),
    username: String(data.username ?? usernameLower),
    usernameLower: String(data.usernameLower ?? usernameLower),
    displayName: String(data.displayName ?? usernameLower),
    bio: typeof data.bio === "string" ? data.bio : "",
    avatarPreset: typeof data.avatarPreset === "string" ? data.avatarPreset : "electric",
    themeId: typeof data.themeId === "string" ? data.themeId : "ELECTRIC",
    acceptingMessages: Boolean(data.acceptingMessages),
    filterSensitive: Boolean(data.filterSensitive),
    promptText: typeof data.promptText === "string" ? data.promptText : "",
    instagramConnected: Boolean(data.instagramConnected),
    instagramUsername: typeof data.instagramUsername === "string" ? data.instagramUsername : "",
  };
}

/**
 * Atomically delivers an anonymous drop to the recipient's private inbox,
 * records a lock-screen-safe notification (no raw message text), and
 * increments totalReceived by +1. Zero sender identity is stored.
 */
export async function sendAnonymousDrop(params: {
  recipient: PublicProfile;
  content: string;
  promptTag: string;
  moderationStatus: ModerationStatus;
}): Promise<void> {
  const { recipient, content, promptTag, moderationStatus } = params;
  const db = getDb();

  const messageRef = doc(collection(db, "users", recipient.ownerUid, "messages"));
  const notificationRef = doc(collection(db, "users", recipient.ownerUid, "notifications"));
  const userAccountRef = doc(db, "users", recipient.ownerUid);

  const trimmedTag = promptTag.trim().slice(0, 120);
  const messagePayload: Record<string, unknown> = {
    recipientUid: recipient.ownerUid,
    content,
    source: "anonymous",
    status: "UNREAD",
    starred: false,
    moderationStatus,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  if (trimmedTag.length > 0) {
    messagePayload.promptTag = trimmedTag;
  }

  const isFlagged = moderationStatus === "FLAGGED";
  const notificationPayload: Record<string, unknown> = {
    recipientUid: recipient.ownerUid,
    type: isFlagged ? "MODERATION" : "NEW_MESSAGE",
    title: isFlagged ? "Filtered drop received" : "New anonymous drop",
    preview: isFlagged
      ? "A sensitive note was placed in your filtered tab for review."
      : "Open your inbox to read your new note privately.",
    referenceId: messageRef.id,
    read: false,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  const batch = writeBatch(db);
  batch.set(messageRef, messagePayload);
  batch.set(notificationRef, notificationPayload);
  batch.update(userAccountRef, {
    totalReceived: increment(1),
    updatedAt: serverTimestamp(),
  });
  await batch.commit();
}

export function friendlyFirebaseError(error: unknown): string {
  const code =
    typeof error === "object" && error !== null && "code" in error
      ? String((error as { code?: unknown }).code ?? "")
      : "";
  if (code === "permission-denied") {
    return "This inbox is currently paused or not accepting drops right now.";
  }
  if (code === "unavailable" || code === "deadline-exceeded") {
    return "Network issue — please check your connection and try again.";
  }
  if (code === "resource-exhausted") {
    return "Too many requests right now. Please wait a moment and retry.";
  }
  return error instanceof Error && error.message
    ? error.message
    : "Something went wrong. Please try again.";
}

export interface InstagramCorrelationResponse {
  code: string;
  expiresAtMs: number;
  instagramUsername: string;
  dmLink: string;
}

export async function requestInstagramCorrelation(
  usernameLower: string,
  promptTag = "",
): Promise<InstagramCorrelationResponse> {
  const resp = await fetch("/api/instagram/correlation", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username: usernameLower, promptTag }),
  });
  const json = (await resp.json().catch(() => ({}))) as Partial<InstagramCorrelationResponse> & {
    error?: string;
  };
  if (!resp.ok || !json.code || !json.dmLink) {
    throw new Error(json.error || "Could not prepare Instagram DM attribution code.");
  }
  return {
    code: json.code,
    expiresAtMs: Number(json.expiresAtMs ?? Date.now() + 7_200_000),
    instagramUsername: String(json.instagramUsername ?? ""),
    dmLink: json.dmLink,
  };
}
