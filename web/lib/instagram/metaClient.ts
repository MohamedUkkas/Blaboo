export const REQUIRED_INSTAGRAM_SCOPES = [
  "instagram_business_basic",
  "instagram_business_manage_messages",
] as const;

export interface OwnInstagramProfile {
  userId: string;
  username: string;
  name?: string;
  accountType?: string;
}

export interface SenderProfileResult {
  igsid: string;
  username: string | null;
  usernameVerified: boolean;
  displayName: string | null;
  profilePicUrl: string | null;
  tokenExpired: boolean;
  errorCode?: number;
}

export function buildInstagramAuthorizeUrl(params: {
  appId: string;
  redirectUri: string;
  state: string;
  scopes?: readonly string[];
}): string {
  const scopes = (params.scopes ?? REQUIRED_INSTAGRAM_SCOPES).join(",");
  const url = new URL("https://www.instagram.com/oauth/authorize");
  url.searchParams.set("client_id", params.appId);
  url.searchParams.set("redirect_uri", params.redirectUri);
  url.searchParams.set("response_type", "code");
  url.searchParams.set("scope", scopes);
  url.searchParams.set("state", params.state);
  return url.toString();
}

export async function exchangeCodeForShortLivedToken(params: {
  appId: string;
  appSecret: string;
  redirectUri: string;
  code: string;
  fetchImpl?: typeof fetch;
}): Promise<{ accessToken: string; userId: string }> {
  const f = params.fetchImpl ?? fetch;
  const cleanCode = params.code.replace(/#_$/, "").trim();
  const body = new URLSearchParams({
    client_id: params.appId,
    client_secret: params.appSecret,
    grant_type: "authorization_code",
    redirect_uri: params.redirectUri,
    code: cleanCode,
  });

  const resp = await f("https://api.instagram.com/oauth/access_token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: body.toString(),
  });

  const json = (await resp.json().catch(() => ({}))) as Record<string, unknown>;
  if (!resp.ok || typeof json.access_token !== "string") {
    throw new Error(`Meta short-lived token exchange failed (HTTP ${resp.status}).`);
  }
  return {
    accessToken: json.access_token,
    userId: String(json.user_id ?? ""),
  };
}

export async function exchangeForLongLivedToken(params: {
  appSecret: string;
  shortLivedToken: string;
  fetchImpl?: typeof fetch;
}): Promise<{ accessToken: string; expiresInSeconds: number }> {
  const f = params.fetchImpl ?? fetch;
  const url = new URL("https://graph.instagram.com/access_token");
  url.searchParams.set("grant_type", "ig_exchange_token");
  url.searchParams.set("client_secret", params.appSecret);
  url.searchParams.set("access_token", params.shortLivedToken);

  const resp = await f(url.toString(), { method: "GET" });
  const json = (await resp.json().catch(() => ({}))) as Record<string, unknown>;
  if (!resp.ok || typeof json.access_token !== "string") {
    throw new Error(`Meta long-lived token exchange failed (HTTP ${resp.status}).`);
  }
  return {
    accessToken: json.access_token,
    expiresInSeconds: Number(json.expires_in ?? 5_184_000),
  };
}

export async function refreshLongLivedToken(params: {
  longLivedToken: string;
  fetchImpl?: typeof fetch;
}): Promise<{ accessToken: string; expiresInSeconds: number }> {
  const f = params.fetchImpl ?? fetch;
  const url = new URL("https://graph.instagram.com/refresh_access_token");
  url.searchParams.set("grant_type", "ig_refresh_token");
  url.searchParams.set("access_token", params.longLivedToken);

  const resp = await f(url.toString(), { method: "GET" });
  const json = (await resp.json().catch(() => ({}))) as Record<string, unknown>;
  if (!resp.ok || typeof json.access_token !== "string") {
    throw new Error(`Meta token refresh failed (HTTP ${resp.status}).`);
  }
  return {
    accessToken: json.access_token,
    expiresInSeconds: Number(json.expires_in ?? 5_184_000),
  };
}

export async function fetchOwnInstagramProfile(params: {
  accessToken: string;
  apiVersion: string;
  fetchImpl?: typeof fetch;
}): Promise<OwnInstagramProfile> {
  const f = params.fetchImpl ?? fetch;
  const url = new URL(`https://graph.instagram.com/${encodeURIComponent(params.apiVersion)}/me`);
  url.searchParams.set("fields", "user_id,username,name,account_type");
  url.searchParams.set("access_token", params.accessToken);

  const resp = await f(url.toString(), { method: "GET" });
  const json = (await resp.json().catch(() => ({}))) as Record<string, unknown>;
  if (!resp.ok || typeof json.username !== "string") {
    throw new Error(`Failed to fetch connected Instagram profile (HTTP ${resp.status}).`);
  }
  return {
    userId: String(json.user_id ?? json.id ?? ""),
    username: json.username,
    name: typeof json.name === "string" ? json.name : undefined,
    accountType: typeof json.account_type === "string" ? json.account_type : undefined,
  };
}

/**
 * Looks up a messaging sender's profile from Meta's official Instagram User Profile API
 * using the Instagram-scoped ID (IGSID) from the webhook event.
 * Never fabricates or guesses a username if Meta does not return one.
 */
export async function fetchSenderProfile(params: {
  igsid: string;
  accessToken: string;
  apiVersion: string;
  fetchImpl?: typeof fetch;
}): Promise<SenderProfileResult> {
  const f = params.fetchImpl ?? fetch;
  const url = new URL(
    `https://graph.instagram.com/${encodeURIComponent(params.apiVersion)}/${encodeURIComponent(params.igsid)}`,
  );
  url.searchParams.set("fields", "name,username,profile_pic");
  url.searchParams.set("access_token", params.accessToken);

  try {
    const resp = await f(url.toString(), { method: "GET" });
    const json = (await resp.json().catch(() => ({}))) as {
      username?: unknown;
      name?: unknown;
      profile_pic?: unknown;
      error?: { code?: unknown };
    };

    if (!resp.ok) {
      const code = Number(json.error?.code ?? 0);
      return {
        igsid: params.igsid,
        username: null,
        usernameVerified: false,
        displayName: null,
        profilePicUrl: null,
        tokenExpired: code === 190 || resp.status === 401,
        errorCode: code || resp.status,
      };
    }

    const username =
      typeof json.username === "string" && json.username.trim().length > 0
        ? json.username.trim()
        : null;
    const displayName =
      typeof json.name === "string" && json.name.trim().length > 0 ? json.name.trim() : null;
    const profilePicUrl =
      typeof json.profile_pic === "string" && /^https:\/\//i.test(json.profile_pic)
        ? json.profile_pic
        : null;

    return {
      igsid: params.igsid,
      username,
      usernameVerified: Boolean(username),
      displayName,
      profilePicUrl,
      tokenExpired: false,
    };
  } catch {
    return {
      igsid: params.igsid,
      username: null,
      usernameVerified: false,
      displayName: null,
      profilePicUrl: null,
      tokenExpired: false,
    };
  }
}

export async function subscribeAccountWebhooks(params: {
  igAccountId: string;
  accessToken: string;
  apiVersion: string;
  fetchImpl?: typeof fetch;
}): Promise<boolean> {
  const f = params.fetchImpl ?? fetch;
  const url = new URL(
    `https://graph.instagram.com/${encodeURIComponent(params.apiVersion)}/${encodeURIComponent(params.igAccountId)}/subscribed_apps`,
  );
  url.searchParams.set("subscribed_fields", "messages,message_echoes");
  url.searchParams.set("access_token", params.accessToken);

  try {
    const resp = await f(url.toString(), { method: "POST" });
    return resp.ok;
  } catch {
    return false;
  }
}
