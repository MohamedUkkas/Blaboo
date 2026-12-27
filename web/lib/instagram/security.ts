import crypto from "node:crypto";

export interface EncryptedSecret {
  ciphertext: string;
  iv: string;
  authTag: string;
  keyVersion: number;
}

const CORRELATION_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const CORRELATION_REGEX = /\b(BLAB-[A-Z0-9]{4,8})\b/i;

/**
 * Verifies Meta's `X-Hub-Signature-256` header (`sha256=<hex>`) using HMAC-SHA256
 * and a constant-time buffer comparison to prevent timing attacks.
 */
export function verifyWebhookSignature(
  rawBody: Buffer | string,
  signatureHeader: string | undefined | null,
  appSecret: string,
): boolean {
  if (!rawBody || !signatureHeader || !appSecret) return false;
  const trimmed = signatureHeader.trim();
  if (!trimmed.startsWith("sha256=")) return false;

  const providedHex = trimmed.slice("sha256=".length).trim().toLowerCase();
  if (!/^[a-f0-9]{64}$/.test(providedHex)) return false;

  const expectedHex = crypto
    .createHmac("sha256", appSecret)
    .update(rawBody)
    .digest("hex");

  const provided = Buffer.from(providedHex, "hex");
  const expected = Buffer.from(expectedHex, "hex");
  if (provided.length !== expected.length) return false;
  return crypto.timingSafeEqual(provided, expected);
}

function parseEncryptionKey(rawKey: string): Buffer {
  const trimmed = rawKey.trim();
  if (/^[a-fA-F0-9]{64}$/.test(trimmed)) {
    return Buffer.from(trimmed, "hex");
  }
  const asBase64 = Buffer.from(trimmed, "base64");
  if (asBase64.length === 32) return asBase64;
  throw new Error(
    "INSTAGRAM_TOKEN_ENCRYPTION_KEY must be a 32-byte key encoded as 64 hex chars or base64.",
  );
}

export function encryptToken(plaintext: string, rawKey: string, keyVersion = 1): EncryptedSecret {
  const key = parseEncryptionKey(rawKey);
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv("aes-256-gcm", key, iv);
  const encrypted = Buffer.concat([cipher.update(plaintext, "utf8"), cipher.final()]);
  const authTag = cipher.getAuthTag();
  return {
    ciphertext: encrypted.toString("base64"),
    iv: iv.toString("base64"),
    authTag: authTag.toString("base64"),
    keyVersion,
  };
}

export function decryptToken(secret: EncryptedSecret, rawKey: string): string {
  const key = parseEncryptionKey(rawKey);
  const iv = Buffer.from(secret.iv, "base64");
  const authTag = Buffer.from(secret.authTag, "base64");
  const ciphertext = Buffer.from(secret.ciphertext, "base64");
  const decipher = crypto.createDecipheriv("aes-256-gcm", key, iv);
  decipher.setAuthTag(authTag);
  return Buffer.concat([decipher.update(ciphertext), decipher.final()]).toString("utf8");
}

export function hashId(input: string): string {
  return crypto.createHash("sha256").update(input).digest("hex").slice(0, 32);
}

export function generateOpaqueState(): string {
  return crypto.randomBytes(24).toString("base64url");
}

export function generateCorrelationCode(): string {
  const bytes = crypto.randomBytes(6);
  let suffix = "";
  for (let i = 0; i < 6; i++) {
    suffix += CORRELATION_ALPHABET[bytes[i] % CORRELATION_ALPHABET.length];
  }
  return `BLAB-${suffix}`;
}

export function extractCorrelationCode(text: string): string | null {
  if (!text) return null;
  const match = text.match(CORRELATION_REGEX);
  return match ? match[1].toUpperCase() : null;
}

const rateBuckets = new Map<string, { count: number; resetAt: number }>();

export function checkRateLimit(key: string, maxRequests: number, windowMs: number): boolean {
  const now = Date.now();
  const existing = rateBuckets.get(key);
  if (!existing || now >= existing.resetAt) {
    rateBuckets.set(key, { count: 1, resetAt: now + windowMs });
    return true;
  }
  if (existing.count >= maxRequests) return false;
  existing.count += 1;
  return true;
}

const REDACTED_KEYS = /(token|secret|password|authorization|cookie|privatekey|ciphertext|text|content|body|message)/i;

export function safeLog(
  level: "info" | "warn" | "error",
  event: string,
  meta: Record<string, unknown> = {},
): void {
  const sanitized: Record<string, unknown> = { event, ts: new Date().toISOString() };
  for (const [k, v] of Object.entries(meta)) {
    sanitized[k] = REDACTED_KEYS.test(k) ? "[REDACTED]" : v;
  }
  const line = JSON.stringify(sanitized);
  if (level === "error") console.error(line);
  else if (level === "warn") console.warn(line);
  else console.log(line);
}
