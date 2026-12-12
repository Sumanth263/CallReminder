# CallReminder — Local Automated Voice Message Prototype (Vobiz)

This repository contains the existing **CallReminder** Android Kotlin/Compose app (`com.callreminder.app`) and a local **Node.js + Express** backend (`backend/`) integrated with **Vobiz** (`https://www.vobiz.ai/`) for automated incoming call voice announcements.

## 1. Local Backend Setup

```powershell
cd backend
copy .env.example .env
npm install
npm start
```

### Environment Variables (`backend/.env`)

```env
PORT=3000
VOBIZ_AUTH_ID=your_vobiz_auth_id
VOBIZ_AUTH_TOKEN=your_vobiz_auth_token
VOBIZ_PHONE_NUMBER=+91XXXXXXXXXX
PUBLIC_BASE_URL=https://your-tunnel-url.trycloudflare.com
VERIFY_VOBIZ_SIGNATURE=false
```

- All Vobiz credentials stay strictly inside `backend/.env` and are never embedded in the Android APK or committed to Git.

## 2. Expose Local Backend via Cloudflare Tunnel (or ngrok)

In a separate terminal:

```bash
cloudflared tunnel --url http://localhost:3000
```

Or with ngrok:

```bash
ngrok http 3000
```

Copy the generated `https://...` URL and set `PUBLIC_BASE_URL` in `backend/.env` (then restart `npm start`).

> **Note:** When using a temporary tunnel URL, update **both** `PUBLIC_BASE_URL` in `backend/.env` and the Answer/Hangup URLs in the Vobiz dashboard whenever the tunnel restarts.

## 3. Vobiz Dashboard Webhook Configuration

In your Vobiz console for your virtual number:

- **Answer URL (Incoming Call Webhook):**
  `https://your-tunnel-url/vobiz/incoming` (`POST`, `application/x-www-form-urlencoded`)
- **Hangup / Status Callback URL:**
  `https://your-tunnel-url/vobiz/status` (`POST`, `application/x-www-form-urlencoded`)

When Vobiz sends an incoming call to `/vobiz/incoming`, the backend checks `backend/data/store.json`:
- If activated and within the configured schedule window, it returns VobizXML `<Response><Play>https://.../audio/filename.wav</Play><Hangup/></Response>` (or `<Speak>` fallback if no audio file is uploaded).
- If inactive while forwarding is still enabled, it plays a generic unavailable message via `<Speak>` and hangs up with `<Hangup/>`.
- It never forwards calls back to your personal SIM number.

## 4. Airtel & Jio Manual Call Forwarding

1. Open **Phone** → **Settings** → **Calling accounts / Call Settings**.
2. Select your **Airtel** or **Jio** SIM.
3. Open **Call Forwarding** → **Always Forward**.
4. Enter your **Vobiz virtual number** and tap **Turn On**.
5. After testing, tap **Deactivate** in the app and **manually disable Always Forward** on your SIM so normal calls resume.

## 5. Build & Install Android Debug APK

Connect your physical Android phone via USB with **USB Debugging** enabled:

```powershell
adb devices
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell monkey -p com.callreminder.app -c android.intent.category.LAUNCHER 1
```
