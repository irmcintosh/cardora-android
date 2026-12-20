# Cardora — Digital Business Card & Wallet

**Tagline:** Your identity. Wherever you go.

Cardora is a native Android application built with **Kotlin**, **Jetpack Compose**, and **Material Design 3** for creating, personalizing, managing, and sharing multiple professional digital business cards—offline by default, with optional Hosted Business Cards and Google Wallet Generic Pass integration.

## Architecture Overview

| Layer | Package | Responsibility |
|---|---|---|
| **Domain Models** | `com.example.model` | Immutable profiles, 7 styles, 12 curated accents, calling codes, sharing/hosted/wallet configs |
| **Local Persistence** | `com.example.data.local` | Room database (`CardoraDatabase`), DataStore (`PreferencesStore`), single-pass stream & EXIF-safe `ImageStorageManager`, `ProfileRepository` |
| **Core Services** | `com.example.domain` | `VCardGenerator` (vCard 3.0 UTF-8), `QrCodeGenerator` (ZXing with payload guardrails), `BackupManager` (versioned JSON + SHA-256), `ProfileValidator`, `DemoProfileFactory` |
| **Connected Services** | `com.example.data.remote` | `CardoraBackendApi` (Retrofit), `HostedProfileService`, `GoogleWalletService` (`play-services-pay` SDK) |
| **Sharing Utilities** | `com.example.util` | `ShareHelper` (FileProvider `.vcf` & `.png`, MediaStore gallery save, SAF read/write, Intents) |
| **UI & Rendering** | `com.example.ui` | `CardoraViewModel`, `BusinessCardRenderer` (7 distinct designs), `ImageCropDialog`, `WalletPassPreviewCard`, adaptive `NavigationBar`/`NavigationRail`, all screens |
| **Android Home Integration** | `com.example.widget` | Resizable 3×1 `CardoraWidgetProvider` (compact/standard/expanded, dark & light, representative preview) + `Show My QR Code` launcher shortcut (`shortcuts.xml`) |

## Offline vs. Connected Capabilities
- **100% Offline (No account required):** First-time onboarding, multiple profiles, independent Active vs. Primary cards, profile photo & cover image selection from Photos, cloud/device Browse files, or Camera capture with crop & EXIF handling, all 7 card styles, 12 accent presets, Light/Dark/System themes, Full Contact QR, Custom Share two-step workflow, `.vcf` share/download, QR PNG gallery export, versioned Backup & Restore with SHA-256 validation, home screen widget, and launcher shortcut.
- **Requires Internet & Optional Backend:** Hosted Business Card publishing/updating/unpublishing and live Google Wallet Generic Pass issuance/updating. See `backend/README.md` for deployment and Google Pay & Wallet Console instructions.

## Running Tests
Run all local JVM unit and Robolectric tests:
```bash
./gradlew :app:testDebugUnitTest
```

## Known Limitations
- Live Google Wallet pass issuance and Hosted Business Card URL publishing require deploying the companion HTTPS backend (`backend/server.example.js`) with a verified Google Wallet Issuer ID and service account credentials, then configuring `CARDORA_API_BASE_URL` in `app/build.gradle.kts`.
- Physical device testing (Android camera QR scan verification, Google Wallet app pass installation, home screen widget resizing) is not executable in the headless cloud build environment.
