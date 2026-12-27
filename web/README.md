# Blaboo Web (Vercel Companion Site)

This lightweight Vite + React website gives every Blaboo user a live, shareable web link (`https://<your-site>.vercel.app/u/<username>`) for **Instagram Story Link Stickers**, bios, and WhatsApp. Friends can send anonymous messages directly from any browser with zero account required, writing directly to the **same Cloud Firestore database** as the Android app.

## 1. Deploy to Vercel

1. Push this repository to GitHub (if not already pushed).
2. Go to [vercel.com/new](https://vercel.com/new) and import the repository.
3. Under **Root Directory**, select **`web`**.
4. Leave the Framework Preset as **Vite**, Build Command as `npm run build`, and Output Directory as `dist`.
5. Under **Environment Variables**, add the following keys (find the values in `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` inside this repo):

| Variable | Where to find it |
| --- | --- |
| `VITE_APP_NAME` | `Blaboo` |
| `VITE_FIREBASE_API_KEY` | `client[0].api_key[0].current_key` in `app/google-services.json` |
| `VITE_FIREBASE_AUTH_DOMAIN` | `<project_id>.firebaseapp.com` |
| `VITE_FIREBASE_PROJECT_ID` | `project_info.project_id` in `app/google-services.json` |
| `VITE_FIREBASE_STORAGE_BUCKET` | `project_info.storage_bucket` in `app/google-services.json` |
| `VITE_FIREBASE_MESSAGING_SENDER_ID` | `project_info.project_number` in `app/google-services.json` |
| `VITE_FIREBASE_DATABASE_ID` | `firestore_database_id` in `app/src/main/res/values/firebase_applet_config.xml` |

6. Click **Deploy**. `vercel.json` automatically handles SPA rewrites so `/u/<username>`, `/safety`, and `/privacy` never 404.

> **Important:** Always set `VITE_FIREBASE_DATABASE_ID` — this app uses a named Firestore database rather than `(default)`.

## 2. Connect your Android app's share links

Once Vercel gives you a live domain (for example `blaboo.vercel.app`), set it in the Android project's `app/src/main/java/com/example/BrandConfig.kt`:

```kotlin
const val LINK_DOMAIN = "blaboo.vercel.app"
```

After rebuilding, Copy Link, QR codes, and Instagram Story cards will automatically use `https://blaboo.vercel.app/u/<username>`.

## Local development

```bash
cd web
cp .env.example .env
# Fill in the VITE_FIREBASE_* values from above
npm install
npm run dev
```
