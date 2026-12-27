# Blaboo — Official Meta Instagram Messaging API Setup & Deployment Guide

This guide documents how to configure, deploy, and test the **official Instagram DM integration** for Blaboo (`https://web-five-tan-62.vercel.app`) without compromising secrets or breaking anonymous messaging.

---

## Architecture Overview (and Firebase Spark vs Blaze Note)

Blaboo uses **Vercel Serverless Functions** inside `web/api/instagram/` rather than Firebase Cloud Functions.

- **Why:** Firebase Cloud Functions require upgrading your Firebase project to the **Blaze (pay-as-you-go)** billing plan. Your existing Vercel deployment (`web-five-tan-62.vercel.app`) already hosts the companion website and supports Serverless Functions on the free **Vercel Hobby** tier.
- Both the Vercel backend and the Android app talk to the same Cloud Firestore Enterprise database (`FIREBASE_DATABASE_ID`) using `firebase-admin` on the server (never exposing tokens or secrets to clients).
- If you later upgrade Firebase to Blaze and want to move endpoints to Cloud Functions, `web/lib/instagram/webhookProcessor.ts`, `metaClient.ts`, and `security.ts` are framework-agnostic TypeScript modules you can reuse directly.

### API Endpoints

| Route | Purpose |
| --- | --- |
| `POST /api/instagram/oauth/start` | Authenticated (Firebase ID token). Generates one-time CSRF `state` and returns Meta Business Login authorization URL. |
| `GET /api/instagram/oauth/callback` | Exchanges `code` → short-lived token → 60-day long-lived token, fetches `/me`, subscribes account to webhooks, encrypts token (AES-256-GCM), stores connection metadata & public IG handle. |
| `GET /api/instagram/webhook` | Meta webhook verification challenge (`hub.mode`, `hub.verify_token`, `hub.challenge`). |
| `POST /api/instagram/webhook` | Verifies raw-body `X-Hub-Signature-256` HMAC-SHA256 signature, skips `is_echo` events, enforces idempotency, fetches sender profile (`GET /{IGSID}?fields=name,username,profile_pic`), matches optional `BLAB-XXXXXX` correlation code, writes `source: "instagram_dm"` message + separate `instagramIdentities` record. |
| `GET /api/instagram/status` | Authenticated. Returns non-secret connection status, username, permission status, webhook status, and last sync time. |
| `POST /api/instagram/refresh` | Authenticated. Refreshes a long-lived Instagram access token (valid 60 days). |
| `POST /api/instagram/disconnect` | Authenticated. Deletes stored token, account index, public IG handle, and optionally removes imported Instagram DMs. |
| `POST /api/instagram/correlation` | Rate-limited. Generates a 2-hour `BLAB-XXXXXX` correlation code for transparent "Send with Instagram" attribution. |

---

## 1. Instagram Professional Account Setup

The official Instagram Messaging API **does not support personal Instagram accounts**.

1. In the Instagram mobile app: **Settings & activity → Account type and tools → Switch to professional account**.
2. Choose **Creator** or **Business**.
3. Confirm message access is enabled: **Settings & activity → Messages and story replies → Message controls → Connected tools → Allow access to messages** = **ON**.

---

## 2. Meta Developer App Configuration (Instagram API with Instagram Login)

Blaboo uses **Instagram API with Instagram Login** (`graph.instagram.com`), which does **not** require linking a Facebook Page.

1. Go to [Meta for Developers](https://developers.facebook.com/) → **Create App**.
2. Select use case: **Manage messaging & content on Instagram** (Business app type).
3. Under **Instagram → API setup with Instagram business login**:
   - Note your **Instagram App ID** (`META_APP_ID`) and **Instagram App Secret** (`META_APP_SECRET`).
   - Add OAuth Redirect URI:
     ```
     https://web-five-tan-62.vercel.app/api/instagram/oauth/callback
     ```
4. Under **Webhooks** (object: `instagram`):
   - **Callback URL:**
     ```
     https://web-five-tan-62.vercel.app/api/instagram/webhook
     ```
   - **Verify Token:** Use the exact random secret configured in `META_WEBHOOK_VERIFY_TOKEN`.
   - Subscribe to the **`messages`** webhook field.
5. Note the API version (default configurable via `META_GRAPH_API_VERSION`, currently `v27.0` in Meta docs — update in Vercel env vars without editing code whenever Meta releases a new version).

### Required Permissions & App Review

| Permission | Purpose | App Review Required? |
| --- | --- | --- |
| `instagram_business_basic` | Read connected account ID, username, and account type. | Yes for public users (test users work in Development mode). |
| `instagram_business_manage_messages` | Receive incoming DM webhooks and fetch sender IGSID profile (`name`, `username`, `profile_pic`). | Yes for public users (requires screencast + privacy policy + test credentials). |

**Before App Review approval:** Only accounts added as **Instagram Testers** in your Meta App Dashboard can connect and trigger webhook events. Standard users will receive an authorization error until App Review is approved and the app is switched to **Live** mode.

**Username Availability Notice:** Meta only returns sender profile details (`username`, `name`, `profile_pic`) after a user has sent a message to your connected Professional account and subject to Meta's privacy/consent rules. When Meta omits `username`, Blaboo stores `usernameVerified: false` and displays **`Instagram username unavailable`** — usernames are never fabricated or guessed.

---

## 3. Environment Variables (Vercel — Server-Only Secrets)

**Never commit real secrets to GitHub. Never prefix private secrets with `VITE_`.**

In **Vercel Dashboard → Your Project → Settings → Environment Variables**, add:

### Public Client Vars (already used by Vite)
- `VITE_FIREBASE_API_KEY`
- `VITE_FIREBASE_AUTH_DOMAIN`
- `VITE_FIREBASE_PROJECT_ID`
- `VITE_FIREBASE_STORAGE_BUCKET`
- `VITE_FIREBASE_APP_ID`
- `VITE_FIREBASE_DATABASE_ID` (`ai-studio-android-askdrop-6cb67722-2dfd-4552-bcfb-05018c50a06e`)

### Server-Only Secrets (for `web/api/instagram/*`)
| Variable | How to Generate / Find |
| --- | --- |
| `META_APP_ID` | Meta Developer Console → Instagram → API setup with Instagram business login |
| `META_APP_SECRET` | Same screen (used for OAuth exchange & HMAC-SHA256 webhook verification) |
| `META_GRAPH_API_VERSION` | e.g. `v27.0` (verify latest in Meta docs) |
| `META_WEBHOOK_VERIFY_TOKEN` | `node -e "console.log(require('crypto').randomBytes(24).toString('hex'))"` |
| `INSTAGRAM_OAUTH_REDIRECT_URI` | `https://web-five-tan-62.vercel.app/api/instagram/oauth/callback` |
| `PUBLIC_WEB_ORIGIN` | `https://web-five-tan-62.vercel.app` |
| `INSTAGRAM_TOKEN_ENCRYPTION_KEY` | 32-byte key (64 hex chars): `node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"` |
| `FIREBASE_PROJECT_ID` | From Firebase Console → Project Settings |
| `FIREBASE_DATABASE_ID` | `ai-studio-android-askdrop-6cb67722-2dfd-4552-bcfb-05018c50a06e` |
| `FIREBASE_CLIENT_EMAIL` | Firebase Console → Project Settings → Service accounts → Generate new private key |
| `FIREBASE_PRIVATE_KEY` | Value of `private_key` from that service account JSON (keep `\n` escapes) |

> **Security Tip:** Keep `META_APP_SECRET`, `INSTAGRAM_TOKEN_ENCRYPTION_KEY`, and `FIREBASE_PRIVATE_KEY` exclusively in Vercel's encrypted environment variables. Rotate them immediately if ever exposed.

---

## 4. Firestore Security Rules & Indexes

Blaboo's `firestore.rules` already enforces:
- Clients **cannot** spoof `source: "instagram_dm"`, `instagramMessageId`, `instagramConversationId`, `instagramIdentityId`, `correlationCode`, `originVerified`, or `deliveryStatus` when submitting messages.
- `instagramConnections`, `instagramIdentities`, and `instagramConversations` are **owner-read / owner-delete only** (written solely by the verified server webhook/OAuth backend).
- `instagramSecrets`, `instagramAccountIndex`, `instagramWebhookEvents`, `instagramOAuthStates`, and `instagramCorrelations` are **completely locked down** from client access (`allow read, write: if false`).

If deploying rules manually from your machine:
```bash
firebase deploy --only firestore:rules
```

---

## 5. Deployment Steps

1. Install updated dependencies in `web/`:
   ```bash
   cd web && npm install
   ```
2. Run automated tests before pushing:
   ```bash
   npm test
   npm run build
   ```
3. Push your code to GitHub (confirm `.env` is ignored and contains no secrets).
4. Vercel automatically deploys `web/` including `/api/instagram/*` serverless routes (enabled by `vercel.json` excluding `/api/` from the SPA rewrite).
5. Add all server-only environment variables in Vercel → trigger a **Redeploy**.
6. Configure the Meta App Webhook Callback URL & Verify Token, then click **Verify and Save**.

---

## 6. Production Testing Checklist

- [ ] `GET https://web-five-tan-62.vercel.app/api/instagram/webhook?hub.mode=subscribe&hub.verify_token=<WRONG>&hub.challenge=123` returns `403`.
- [ ] Same request with the real `META_WEBHOOK_VERIFY_TOKEN` returns `200` and body `123`.
- [ ] `POST /api/instagram/webhook` with invalid `X-Hub-Signature-256` returns `403`.
- [ ] From Blaboo Android **Settings → Connect Instagram**, sign in with a Meta **Instagram Tester** Professional account.
- [ ] Confirm redirect lands on `/instagram-connected?status=connected&username=...` and Android **Settings** updates to `CONNECTED`.
- [ ] Confirm public profile page `https://web-five-tan-62.vercel.app/u/<yourhandle>` shows both **Anonymous** and **Send with IG** tabs.
- [ ] Tap **Send with IG**, copy the `BLAB-XXXXXX` code, open Instagram DM (`https://ig.me/m/<ig_username>`), send a message containing the code from a second test account.
- [ ] Confirm the message appears inside Blaboo Android **Inbox → Instagram** with:
  - Instagram badge
  - Verified `@username` from Meta (or `"Instagram username unavailable"` if Meta omits it)
  - `"From Blaboo link"` attribution badge
  - Working **DM** button
- [ ] Send a direct Instagram DM **without** a Blaboo code → verify it arrives **without** the `"From Blaboo link"` badge.
- [ ] Re-send the same webhook payload → verify idempotency prevents duplicate inbox entries.
- [ ] Send a message reply from the connected Instagram account itself → verify `is_echo: true` is ignored.
- [ ] Submit a normal **Anonymous** message from the website → confirm `source: "anonymous"`, no Instagram username appears, and existing reply flow works identically.
- [ ] Test **Disconnect** (both keeping and deleting imported DMs) → verify `instagramSecrets` is deleted and future webhooks do not store messages.
- [ ] Rotate/expire a test token → verify connection status changes to `EXPIRED` and **Reconnect** restores delivery.
- [ ] Complete **Meta App Review** before opening Instagram connection to non-tester public users.

---

## 7. Implementation Status (Honest Summary)

- **Implemented & unit-tested locally:** OAuth flow, encrypted token storage, HMAC-SHA256 webhook verification, idempotency, echo filtering, correlation code attribution, Meta sender profile lookup, Firestore anti-spoofing rules (emulator tested & deployed), Web Anonymous vs Send with IG UI, Android Inbox filters & identity separation, and Android Settings Connect/Disconnect card.
- **Pending live credentials / external setup (not simulated):** Deploying the updated `web/` routes to Vercel, setting real `META_*` / `INSTAGRAM_TOKEN_ENCRYPTION_KEY` / `FIREBASE_*` server env vars, configuring Meta Developer App + webhook subscription, App Review approval, and running live end-to-end verification with a real Instagram Professional account.
