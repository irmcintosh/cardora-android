# Cardora project tracker

Baseline: v5.0 | 2026-12-21 | Personal use, English-only, local-first.

This is the repository development record. The Drive workbook is a companion dashboard; synchronization is manual. IDs below are repository identifiers, not verified workbook IDs. Proposed and deferred work is not implementation authorization. Approved scope removal is not completion. No release version is assigned; AI Studio manages versions.

## Next work
UI-06, QA-01, DOC-01, BAK-01, DOC-02, BAK-02, DOC-03, in that proposed order. Confirm implementation scope one task at a time. If logo hosting is a blocker, report it rather than introduce infrastructure.

| ID | Task | Priority | Status | Acceptance / next action |
|---|---|---|---|---|
| WAL-01 | Custom profile-specific Wallet logo & Reissue Pass | High | Complete — owner accepted | Uses `GenericObject.logo` with optional per-profile public HTTPS image URL, default letter fallback, preview/change/remove UI, backup/restore compatibility, and "Reissue Pass" flow generating a fresh unique Wallet object ID with deletion notice to bypass Google backend icon caching; owner confirmed working reissue on 2026-12-21 |
| HOST-01 | Remove Hosted Business Card | High | Complete — owner accepted | Removed Hosted Business Card UI, routes, services, BuildConfig fields, and unused Retrofit/OkHttp dependencies; retained standalone Google Wallet with direct vCard QR, WAL-01 icons, ordinary websites, and legacy backup compatibility; owner accepted on 2026-12-21 |
| UI-01 | Improve cover text contrast | High | Complete — owner accepted | Added text contrast shadow, adaptive cover luminance analysis (`CoverContrastAnalyzer`), localized frosted dark text backdrop behind identity text on bright covers only (preserving dark covers without over-darkening), WCAG-verified accent luminance lift for job titles across all 12 accent presets, and high-contrast frosted capsule styling for expanded inline `Primary` and footer badges across `WalletBusinessCard` and `HorizonCardLayout`; local JVM/Robolectric tests passed on 2026-12-22; owner accepted 2026-12-22 |
| UI-02 | Remove duplicate Featured badge | Medium | Complete — owner accepted | Removed duplicate WalletInlineStatusDot for Featured from expanded card header while preserving primary/featured status cues and footer WalletFeaturedBadge on foreground card; 2026-12-22 screenshot shows one Featured footer badge |
| UI-03 | Improve Share QR / Save QR contrast | Medium | Complete — owner accepted | Enhanced Share QR and Save QR with explicit outline (alpha 0.65f), primary icon tinting, onSurface semi-bold text, 48dp height, 12dp rounded shape, and distinct disabled styling, aligning with VcfQuickActionCard across light, dark, and system themes; owner accepted 2026-12-22 |
| UI-04 | Dynamic Wallet action label | Medium | Complete — owner accepted | Dynamic Google Wallet labels across ShareScreen, MyCardsScreen action sheet, and CardDetailScreen action sheet: displays "Add to Google Wallet" when unissued and "Manage Google Wallet" when locally recorded as saved with honest supporting text ("Pass recorded as saved · Manage pass details"); owner accepted 2026-12-22 |
| UI-05 | Consistent card stack ordering | Medium | Complete — owner accepted | Shared deterministic back-to-front stack ordering (`WalletStackOrdering`) used identically by collapsed peeks (nearest 2 background cards, no reversal) and expanded stack; persisted base order via DataStore `stackOrderIds` (no Room schema change); new/duplicated cards insert at back; currently viewed card moves to foreground while preserving relative order of all others; edit, restart, delete, and backup/restore preserve order; Featured remains launch foreground and Primary remains Share/widget default; local JVM/Robolectric tests (1, 2, 3, 4, 6 cards) passed on 2026-12-22; owner accepted 2026-12-22 |
| UI-06 | Simplify Share profile header | Low | Complete — owner accepted (local test passed) | Removed the conditional “Sharing [profile name]” text line and associated vertical spacing from the Share card header across all profiles in `ShareScreen.kt`; retained internal profile names in Switch Card, identity avatar, full name, title, organization, and the gold Primary star; local JVM/Robolectric tests passed on 2026-12-22; physical-device verification pending |
| QA-01 | Physical-device acceptance testing | High | Approved — manual | Owner performs applicable checks; no separate AI Studio regression session unless a defect is found |
| DOC-01 | External privacy policy | High | Proposed | Match actual behavior and applicable distribution requirements |
| BAK-01 | Backup export version metadata | Medium | Proposed | Use actual build version; preserve old checksum parsing |
| DOC-02 | Refresh in-app help | Medium | Proposed | Accurate Featured, backup and Wallet guidance |
| BAK-02 | Bound backup restore input | Medium | Proposed | Reject oversized input safely; preserve valid backups |
| DOC-03 | Privacy disclosures | High | Proposed | Distinguish local, native Wallet and legacy online behavior |
| DOC-04 | GitHub README refresh | Medium | Documentation updated | Baseline corrected; revisit after hosted removal |
| DEV-01 | Developer mode tap timeout | Low | Optional | Seven consecutive taps within reasonable interval |
| FUT-01 | NFC tag sharing | High | Deferred | Assess feasibility before implementation |
| FUT-02 | Business card image export | High | Deferred | Readable high-resolution output |
| FUT-03 | Encrypted backups | Medium | Deferred | Assess recovery and compatibility |
| FUT-04 | Regional formatting | Unassigned | Deferred | Await owner decision; no multilingual expansion |
| FUT-05 | Accessibility refinements | Unassigned | Deferred | Await owner decision; preserve baseline accessibility |
| EXT-01 | Wallet publishing access | High | In review (last reported) | Verify approval and test label on device |
| REM-01 | Report an Issue link | — | Removed from scope | No in-app support portal |
| REM-02 | Developer website link | — | Removed from scope | No in-app developer website navigation |
| REM-03 | Biometric app lock | — | Removed from scope | No additional authentication layer |
| REM-04 | Multilingual support | — | Removed from scope | English-only |

## Baseline evidence
Owner confirmed Featured browsing behavior and published native Wallet issuance. Backup Featured persistence and developer-mode implementation were reviewed in source. WAL-01 (profile-specific Wallet pass icons and targeted Reissue Pass flow for Google backend object caching), HOST-01 (permanent Hosted Business Card removal), and UI-01..04 (contrast, duplicate badge removal, button styling, dynamic Wallet label) local JVM/Robolectric tests and debug compilation passed on 2026-12-21; physical-device verification of Wallet icon rendering, existing-pass update behavior, Share/Help/Legal UI, legacy backup restore, and full physical regression remain pending owner verification. See [test plan](TEST_PLAN.md).

## Owner evidence — 2026-12-22
WAL-01 reissue working and HOST-01 accepted by owner on 2026-12-21. UI-02 single Featured badge visible in expanded screenshot. UI-01 bright-cover contrast correction (adaptive luminance analysis, localized frosted text backdrop on bright covers, WCAG >= 4.5:1 title & frosted Primary badge contrast) and UI-05 consistent stack ordering (`WalletStackOrdering` + DataStore `stackOrderIds`, no Room schema change) were implemented and verified via focused local JVM/Robolectric tests (`Ui05AndUi01VerificationTest`, `ProfilesWalletUiTest`, `UiRefinementVerificationTest` — 24/24 passed) and debug compilation on 2026-12-22. Physical-device acceptance for UI-01 bright Esri cover, UI-03 light theme, UI-04 issued-state label, UI-05 stack ordering, and manual QA-01 remain pending owner verification.

## Latest owner acceptance — 2026-12-22
Owner confirmed UI-01 through UI-05 working on 2026-12-22. Share screenshots show readable QR actions and Add for unissued profiles / Manage for Esri. WAL-01 and HOST-01 previously accepted. This supersedes earlier pending acceptance statements for these refinements only; full QA-01, physical backup/restore and production Wallet access remain pending. UI-06 approved, not implemented or tested.
