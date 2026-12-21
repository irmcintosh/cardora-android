# Cardora requirements

Baseline v5.0 — 2026-12-21

## Approved scope
- Personal-use native Android application; English-only; local-first. No dedicated website, server, subscription or account required for core features.
- Preserve My Cards, Share and Settings navigation, overlapping card stack, existing appearance choices and profile images.
- Primary is persistent default for Share and widget; Featured is persistent default foreground in My Cards; browsing changes neither.
- Preserve offline vCard QR, custom sharing, VCF and QR export, backup/restore, widget and launcher shortcut.
- Preserve optional native Google Wallet integration, app identity, signing credentials and existing pass identity.
- Remove Hosted Business Card throughout the application after dependency audit. Do not introduce replacement hosting. Maintain compatibility with old backups and safe direct vCard QR fallback; distinguish any existing hosted links from ordinary profile websites.
- No in-app developer website link, Report an Issue link, biometric lock or multilingual support.

## Implemented pending physical-device verification (WAL-01, HOST-01)
- **WAL-01 (Profile-specific Wallet pass icons):** Implemented via the official `GenericObject.logo` property using an optional user-provided public HTTPS image URL per profile (no hosting infrastructure or backend introduced), with preview/change/remove controls on the Wallet screen, automatic default letter icon fallback when unset or invalid, per-profile Room and backup/restore persistence (preserving older backup compatibility), and stable `passObjectId` reuse. Physical-device verification of Google Wallet rendering and existing-pass update behavior remains pending owner confirmation.
- **HOST-01 (Hosted Business Card removal):** Permanently removed Hosted Business Card UI, Online sharing heading, navigation route, publishing/unpublishing service, backend Retrofit/OkHttp client dependencies, and obsolete BuildConfig/Help/Privacy/Terms/README references. Google Wallet remains a standalone option on Share using direct compact vCard 3.0 QR payloads; WAL-01 custom HTTPS icons, ordinary profile websites, and compatibility with existing stored profiles and legacy backups (including SHA-256 validation) are preserved. Physical-device verification remains pending owner confirmation.

## Proposed, not yet approved for implementation
Cover text contrast, duplicate Featured badge removal, Share button contrast, dynamic Wallet action label, backup metadata and bounded restore, documentation and privacy corrections, developer tap timeout, regression testing.

## Deferred
NFC tag sharing, business card image export, encrypted backups, regional formatting and accessibility refinements. No target release assigned.
