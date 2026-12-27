export interface InstagramServerConfig {
  graphApiVersion: string;
  instagramAppId: string;
  instagramAppSecret: string;
  webhookVerifyToken: string;
  oauthRedirectUri: string;
  tokenEncryptionKey: string;
  publicWebOrigin: string;
  firebaseProjectId: string;
  firebaseClientEmail: string;
  firebasePrivateKey: string;
  firebaseDatabaseId: string;
}

export function loadInstagramConfig(): InstagramServerConfig {
  const rawPrivateKey = process.env.FIREBASE_PRIVATE_KEY ?? "";
  return {
    graphApiVersion: (process.env.META_GRAPH_API_VERSION ?? "v27.0").trim(),
    instagramAppId: (process.env.META_INSTAGRAM_APP_ID ?? "").trim(),
    instagramAppSecret: (process.env.META_INSTAGRAM_APP_SECRET ?? "").trim(),
    webhookVerifyToken: (process.env.META_WEBHOOK_VERIFY_TOKEN ?? "").trim(),
    oauthRedirectUri: (process.env.META_OAUTH_REDIRECT_URI ?? "").trim(),
    tokenEncryptionKey: (process.env.INSTAGRAM_TOKEN_ENCRYPTION_KEY ?? "").trim(),
    publicWebOrigin: (process.env.PUBLIC_WEB_ORIGIN ?? "").trim().replace(/\/+$/, ""),
    firebaseProjectId: (process.env.FIREBASE_PROJECT_ID ?? process.env.VITE_FIREBASE_PROJECT_ID ?? "").trim(),
    firebaseClientEmail: (process.env.FIREBASE_CLIENT_EMAIL ?? "").trim(),
    firebasePrivateKey: rawPrivateKey.replace(/\\n/g, "\n"),
    firebaseDatabaseId: (process.env.FIREBASE_DATABASE_ID ?? process.env.VITE_FIREBASE_DATABASE_ID ?? "").trim(),
  };
}

export function missingMetaEnvVars(cfg: InstagramServerConfig): string[] {
  const missing: string[] = [];
  if (!cfg.instagramAppId) missing.push("META_INSTAGRAM_APP_ID");
  if (!cfg.instagramAppSecret) missing.push("META_INSTAGRAM_APP_SECRET");
  if (!cfg.webhookVerifyToken) missing.push("META_WEBHOOK_VERIFY_TOKEN");
  if (!cfg.oauthRedirectUri) missing.push("META_OAUTH_REDIRECT_URI");
  if (!cfg.tokenEncryptionKey) missing.push("INSTAGRAM_TOKEN_ENCRYPTION_KEY");
  return missing;
}

export function missingAdminEnvVars(cfg: InstagramServerConfig): string[] {
  const missing: string[] = [];
  if (!cfg.firebaseProjectId) missing.push("FIREBASE_PROJECT_ID");
  if (!cfg.firebaseClientEmail) missing.push("FIREBASE_CLIENT_EMAIL");
  if (!cfg.firebasePrivateKey) missing.push("FIREBASE_PRIVATE_KEY");
  if (!cfg.firebaseDatabaseId) missing.push("FIREBASE_DATABASE_ID");
  return missing;
}
