# Cardora Google Wallet & Optional Companion Backend Setup

Core Cardora Android functionality (multiple business cards, all 7 card styles, 12 accents, photos & cropping, Full Contact QR, Custom Share, `.vcf` export, local Room persistence, Backup & Restore, Home Screen Widget, and Launcher Shortcut) works **100% offline with zero backend required**.

Cardora supports **two official Google Wallet Generic Pass issuance modes** using `com.google.android.gms:play-services-pay`:

| Mode | Required Setup | Backend Needed? | Pass Updates |
|---|---|---|---|
| **Option A — Native Android SDK (`PayClient.savePasses`)** *(Recommended / Simplest)* | Google Pay & Wallet Console Issuer ID + registered Android app package & SHA-1 | **No** | User taps **Update Pass** to re-save using the same stable pass object ID (prevents duplicate passes; not automatic background push) |
| **Option B — Companion Backend (`PayClient.savePassesJwt` + REST `PATCH`)** | Deployed HTTPS backend + Google Cloud service account + Issuer ID | **Yes** | Automatic in-place pass updates via Google Wallet REST API `PATCH` + Hosted Business Cards |

---

## Android App Identity & Signing Fingerprints (Required by Google Wallet)

Use these exact project identifiers when registering Cardora in the Google Pay & Wallet Console:

- **Android `applicationId` (Package Name):** `com.aistudio.cardora.vqzjmk`
- **Debug Keystore (`debug.keystore`, alias `androiddebugkey`) Fingerprints:**
  - **SHA-1:** `10:3F:CF:26:8F:29:18:3A:3A:B7:DD:94:4E:BF:B8:D4:65:0F:48:8B`
  - **SHA-256:** `7C:F7:C1:87:8C:76:90:43:6D:E3:F7:A5:59:B7:0A:E7:C6:CD:BA:8B:AA:75:E2:5D:AD:07:75:66:E8:AA:75:24`
- **Release / Production Fingerprints:** Before publishing to Google Play, register your release upload key and/or **Google Play App Signing** SHA-1 fingerprint from **Google Play Console → Setup → App signing**.

---

## Option A: Native Android SDK Setup (`PayClient.savePasses` — No Backend Required)

1. **Create a Google Pay & Wallet Issuer Account:**
   - Open the [Google Pay & Wallet Console](https://pay.google.com/business/console) and enable **Google Wallet API**.
   - Record your numeric **Issuer ID** (for example `3388000000012345678`).
2. **Authorize the Cardora Android App:**
   - In **Google Pay & Wallet Console → Google Wallet API → Manage → Android SDK** (or **Authorize Android app**), register:
     - **Package name:** `com.aistudio.cardora.vqzjmk`
     - **SHA-1 fingerprint (debug):** `10:3F:CF:26:8F:29:18:3A:3A:B7:DD:94:4E:BF:B8:D4:65:0F:48:8B`
     - Add your release / Play App Signing SHA-1 fingerprint as well before production release.
3. **Create / Verify Generic Pass Class & Add Demo Mode Test Accounts:**
   - Cardora embeds a `GenericClass` definition (`<ISSUER_ID>.cardora_business_card_v1`) in its unsigned `savePasses` payload and also supports a pre-created Generic Pass class with the same ID in the Google Pay & Wallet Console.
   - While your issuer account is in **Demo Mode**, open **Google Pay & Wallet Console → Google Wallet API → Manage → Test Accounts** and add every Google account email that will test saving passes on a physical Android device.
4. **Configure Cardora Build Variables (No Secrets in APK):**
   - In **AI Studio Secrets** (or a local gitignored `.env` file), set:
     - `GOOGLE_WALLET_ISSUER_ID=<your numeric Issuer ID>`
     - Optional: `GOOGLE_WALLET_CLASS_SUFFIX=cardora_business_card_v1`
     - Optional: `GOOGLE_WALLET_ISSUER_EMAIL=<your issuer contact email>`
     - Optional: `GOOGLE_WALLET_LOGO_URL=https://<your-domain>/cardora-logo.png` (public HTTPS PNG/JPG)
   - Rebuild and install Cardora on a physical Android device with Google Play services and Google Wallet installed.
5. **Request Publishing Access (Before Production Rollout):**
   - Complete your Business Profile and submit Generic Pass screenshots in the Google Pay & Wallet Console to move from Demo Mode to Production Publishing Access.

---

## Option B: Optional Companion Backend (`PayClient.savePassesJwt` + In-Place `PATCH` + Hosted Cards)

Deploy `backend/server.example.js` behind HTTPS only if you also want **Hosted Digital Business Cards** (`https://yourdomain/card/<slug>`) or **automatic server-side `PATCH` pass updates**.

### Security Requirements
- **NEVER** store Google Cloud service account JSON keys or private signing secrets inside the Android APK, `.env`, `.env.example`, or source control.
- Serve all backend endpoints strictly over HTTPS.
- Replace the in-memory `hostedCards` and `walletOwners` Maps in `backend/server.example.js` with persistent storage (e.g., Firestore, PostgreSQL, or Cloud SQL) before production deployment.
- Validate `X-Cardora-Ownership-Proof` (or an authenticated OAuth/OIDC token) before permitting `PUT` or `DELETE` requests.

### Backend Environment Variables (Server Only)
- `GOOGLE_WALLET_ISSUER_ID` — Numeric Issuer ID from Google Pay & Wallet Console
- `GOOGLE_WALLET_CLASS_SUFFIX` — Default: `cardora_business_card_v1`
- `GOOGLE_SERVICE_ACCOUNT_EMAIL` — Google Cloud service account email (invited as **Developer** under Google Pay & Wallet Console → **Users**)
- `GOOGLE_SERVICE_ACCOUNT_PRIVATE_KEY` — Service account RSA private key (server environment / Secret Manager only!)
- `GOOGLE_APPLICATION_CREDENTIALS` — Path to service account JSON on server (for REST API `PATCH` calls)
- `GOOGLE_WALLET_LOGO_URL` — Optional public HTTPS URL for the pass logo
- `PUBLIC_BASE_URL` — Public HTTPS base URL for Hosted Business Cards
- `WALLET_WEB_ORIGINS` — Optional comma-separated web origins (leave empty for Android-only SDK issuance)

### Point Cardora to Your Deployed Backend
In **AI Studio Secrets** (or local `.env`), set:
- `CARDORA_API_BASE_URL=https://api.yourdomain.com/`
- `CARDORA_HOSTED_DOMAIN=https://yourdomain.com`

When `CARDORA_API_BASE_URL` is configured with an `https://` URL, Cardora automatically uses server-signed `PayClient.savePassesJwt` and REST `PATCH` updates.

---

## Google Wallet Data Policy Note
Cardora uses the **Google Wallet Generic Pass** (`GenericClass` + `GenericObject`), intended for non-sensitive public professional business card details (name, title, organization, department, public contact details, and a scannable vCard or approved HTTPS card QR code). Do not store government IDs, health records, or restricted sensitive credentials in Generic Passes.
