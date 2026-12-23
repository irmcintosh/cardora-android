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

## Implemented — owner accepted (WAL-01, HOST-01, UI-01, UI-02, UI-03, UI-04)
- **WAL-01 (Profile-specific Wallet pass icons):** Implemented via the official `GenericObject.logo` property using an optional user-provided public HTTPS image URL per profile (no hosting infrastructure or backend introduced), with preview/change/remove controls on the Wallet screen, automatic default letter icon fallback when unset or invalid, per-profile Room and backup/restore persistence (preserving older backup compatibility), and stable `passObjectId` reuse. Owner accepted the refinement.
- **HOST-01 (Hosted Business Card removal):** Permanently removed Hosted Business Card UI, Online sharing heading, navigation route, publishing/unpublishing service, backend Retrofit/OkHttp client dependencies, and obsolete BuildConfig/Help/Privacy/Terms/README references. Google Wallet remains a standalone option on Share using direct compact vCard 3.0 QR payloads; WAL-01 custom HTTPS icons, ordinary profile websites, and compatibility with existing stored profiles and legacy backups (including SHA-256 validation) are preserved. Owner accepted the refinement.
- **UI-01 (Card text contrast):** Added text contrast shadow (`Offset(0f, 1.2f)`, blur radius 3–3.5f) and adaptive cover luminance analysis (`CoverContrastAnalyzer`) in `WalletBusinessCard` (collapsed and expanded views) and `HorizonCardLayout` (full card view). Bright covers receive a localized frosted dark backdrop directly behind the identity text column, luminance-lifted accent titles meeting WCAG AA (>= 4.5:1) across all 12 accent presets, and frosted dark capsule backing with contrast-verified text/border on expanded inline `Primary` and footer status badges; dark covers omit the localized box and retain a lighter scrim so imagery is not unnecessarily darkened. Owner accepted the refinement.
- **UI-02 (Duplicate Featured badge removal):** Removed redundant `WalletInlineStatusDot` for Featured from expanded card view header row, retaining the single prominent footer `WalletFeaturedBadge` on the foreground card.
- **UI-03 (Share button contrast):** Enhanced `Share QR` and `Save QR` `OutlinedButton` controls with high-contrast borders (`outline.copy(alpha = 0.65f)`), primary-tinted icons, `onSurface` semi-bold text, 48dp touch height, 12dp rounded shape, and distinct disabled states, matching `VcfQuickActionCard` across System, Dark, and Light themes.
- **UI-04 (Dynamic Google Wallet label):** Dynamically displays "Add to Google Wallet" when no pass has been recorded as saved and "Manage Google Wallet" when the local pass status indicates a saved pass across `ShareScreen`, `MyCardsScreen` action sheet, and `CardDetailScreen` action sheet, accompanied by honest supporting text ("Pass recorded as saved · Manage pass details") that avoids claiming live remote verification.

## Implemented UI-05 (owner accepted) — 2026-12-22
- Implemented shared deterministic back-to-front stack ordering (`WalletStackOrdering`) consumed identically by collapsed peeks (nearest two background cards, no reversal) and the expanded stack (expansion/collapse changes spacing only). Base stack order is persisted in DataStore (`stackOrderIds`, no Room schema change, legacy upgrades preserve existing `createdAt ASC` order), newly created and duplicated cards insert at the back, selecting or browsing a card temporarily moves only that card to the foreground while preserving relative order of all others, and editing, restart, deletion, and backup/restore preserve relative ordering. Featured remains the default launch foreground and Primary remains the default for Share and widget.
- QA-01 is manual owner acceptance; no separate AI Studio regression session required.

## Implemented UI-06 (owner accepted / local tests passed) — 2026-12-22
- Removed the conditional “Sharing [profile name]” text line and associated vertical spacing from the Share card header across all profiles in `ShareScreen.kt`. Retained internal profile names in Switch Card, identity avatar, name, title, organization, and the gold Primary star. QR, VCF, Wallet, and switching behavior remain unchanged. Local JVM/Robolectric tests passed.

## Proposed, not yet approved for implementation
Backup metadata and bounded restore, documentation and privacy corrections, developer tap timeout.

## Deferred
NFC tag sharing, business card image export, encrypted backups, regional formatting and accessibility refinements. No target release assigned.

## Owner evidence — 2026-12-22
WAL-01 reissue working and HOST-01 accepted by owner on 2026-12-21. UI-02 single Featured badge visible in expanded screenshot. UI-01 bright-cover contrast fix and UI-05 consistent stack ordering were implemented and verified in local JVM/Robolectric tests (24/24 passed) and debug compilation on 2026-12-22. Physical-device verification for UI-01 bright Esri cover, UI-03 light theme, UI-04 issued-state label, UI-05 stack ordering, and manual QA-01 remain pending owner confirmation.

## Latest owner acceptance — 2026-12-22
Owner confirmed UI-01 through UI-05 working on 2026-12-22. Share screenshots show readable QR actions and Add for unissued profiles / Manage for Esri. WAL-01 and HOST-01 previously accepted. This supersedes earlier pending acceptance statements for these refinements only; full QA-01, physical backup/restore and production Wallet access remain pending. UI-06 approved, not implemented or tested.
