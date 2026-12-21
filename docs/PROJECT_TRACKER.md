# Cardora project tracker

Baseline: v5.0 | 2026-12-21 | Personal use, English-only, local-first.

This is the repository development record. The Drive workbook is a companion dashboard; synchronization is manual. IDs below are repository identifiers, not verified workbook IDs. Proposed and deferred work is not implementation authorization. Approved scope removal is not completion. No release version is assigned; AI Studio manages versions.

## Next work
QA-01, DOC-01, BAK-01, DOC-02, BAK-02, DOC-03, in that proposed order. Confirm implementation scope one task at a time. If logo hosting is a blocker, report it rather than introduce infrastructure.

| ID | Task | Priority | Status | Acceptance / next action |
|---|---|---|---|---|
| WAL-01 | Custom profile-specific Wallet logo & Reissue Pass | High | Implemented (reissue verified; pending device verification) | Uses `GenericObject.logo` with optional per-profile public HTTPS image URL, default letter fallback, preview/change/remove UI, backup/restore compatibility, and "Reissue Pass" flow generating a fresh unique Wallet object ID with deletion notice to bypass Google backend icon caching; physical-device verification pending |
| HOST-01 | Remove Hosted Business Card | High | Implemented (pending device verification) | Removed Hosted Business Card UI, routes, services, BuildConfig fields, and unused Retrofit/OkHttp dependencies; retained standalone Google Wallet with direct vCard QR, WAL-01 icons, ordinary websites, and legacy backup compatibility; physical-device verification pending |
| UI-01 | Improve cover text contrast | High | Implemented (pending device verification) | Added text contrast shadow (Offset(0f, 1.2f), blur 3-3.5f) to name, title, department, organization, and top pill, plus tuned scrim gradient overlays across WalletBusinessCard (collapsed/expanded) and HorizonCardLayout (full view), protecting readability over light and dark covers without darkening imagery; physical-device verification pending |
| UI-02 | Remove duplicate Featured badge | Medium | Implemented (pending device verification) | Removed duplicate WalletInlineStatusDot for Featured from expanded card header while preserving primary/featured status cues and footer WalletFeaturedBadge on foreground card; physical-device verification pending |
| UI-03 | Improve Share QR / Save QR contrast | Medium | Implemented (pending device verification) | Enhanced Share QR and Save QR with explicit outline (alpha 0.65f), primary icon tinting, onSurface semi-bold text, 48dp height, 12dp rounded shape, and distinct disabled styling, aligning with VcfQuickActionCard across light, dark, and system themes; physical-device verification pending |
| UI-04 | Dynamic Wallet action label | Medium | Implemented (pending device verification) | Dynamic Google Wallet labels across ShareScreen, MyCardsScreen action sheet, and CardDetailScreen action sheet: displays "Add to Google Wallet" when unissued and "Manage Google Wallet" when locally recorded as saved with honest supporting text ("Pass recorded as saved · Manage pass details"); physical-device verification pending |
| QA-01 | Release regression testing | High | Proposed | Pass applicable test plan and owner acceptance |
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
