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

## Next enhancement direction
Support profile-specific Google Wallet logos rather than letter fallback. Verify the supported logo field, image source requirements and saved-pass update behavior. No mandatory image hosting or new backend is authorized. If public image URLs are required, discuss the limitation before implementation.

## Proposed, not yet approved for implementation
Cover text contrast, duplicate Featured badge removal, Share button contrast, dynamic Wallet action label, backup metadata and bounded restore, documentation and privacy corrections, developer tap timeout, regression testing.

## Deferred
NFC tag sharing, business card image export, encrypted backups, regional formatting and accessibility refinements. No target release assigned.
