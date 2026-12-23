# Cardora decision log

Recorded 2026-12-21; dates below are recording dates, not inferred original approval dates.

| ID | Decision | State / rationale |
|---|---|---|
| D-01 | Personal-use, local-first application | Approved; no commercial support infrastructure |
| D-02 | Primary and Featured are independent | Approved; browsing is session-only |
| D-03 | No developer website or Report an Issue navigation | Approved; external publishing resources may remain separate |
| D-04 | No biometric app lock | Approved removal from planned scope |
| D-05 | English-only | Approved; multilingual support removed |
| D-06 | Remove Hosted Business Card | Implemented (HOST-01); removed hosted UI, routes, services, and unused Retrofit/OkHttp dependencies while preserving native Wallet direct vCard QR, WAL-01 icons, ordinary websites, and legacy backup compatibility; physical-device verification pending |
| D-07 | Preserve native Wallet issuance and signing | Approved; owner confirmed published-app issuance after authorization correction |
| D-08 | Profile-specific Wallet icons (WAL-01) | Implemented via `GenericObject.logo` with optional per-profile public HTTPS image URL and default letter fallback; no hosting infrastructure introduced; physical-device verification pending |
| D-09 | AI Studio manages versioning | Established owner constraint; no manual version bump |
| D-10 | GitHub development record and Drive dashboard | Documentation workflow approved; manual synchronization, no automatic integration |
| D-11 | UI refinements (UI-01 through UI-04) | Implemented: adaptive bright-cover contrast protection via `CoverContrastAnalyzer` (localized frosted text backdrop on bright covers only, WCAG-verified title accent lift, frosted capsule Primary/Featured badges, lighter scrim on dark covers) (UI-01), duplicate Featured badge removal in expanded card view (UI-02), high-contrast Share/Save QR buttons aligned with VCF actions (UI-03), and dynamic "Add/Manage Google Wallet" labels with honest local status copy (UI-04); UI-02 visually checked; physical-device verification for UI-01 bright cover, UI-03 light theme, and UI-04 issued state pending |
| D-12 | Future enhancements and backlog | Proposed/deferred only; not approved for implementation |
| D-13 | Consistent stack ordering (UI-05) | Implemented 2026-12-22 via shared `WalletStackOrdering` and DataStore `stackOrderIds` (no Room schema change, legacy backup SHA-256 unchanged): newly created/duplicated cards insert at back, viewed card moves to foreground while all others preserve relative base order, collapsed peeks display nearest two background cards in identical back-to-front order to expanded stack (spacing only changes), and edit/restart/delete/restore preserve order; local JVM/Robolectric tests passed; physical-device verification pending |
| D-14 | Manual QA-01 | Approved approach: owner physical-device acceptance; targeted implementation tests only, no separate AI Studio regression session unless needed |

| D-15 | Simplify Share profile header (UI-06) | Implemented 2026-12-22: removed conditional “Sharing [profile name]” text line and associated spacing from Share profile header across all profiles in `ShareScreen.kt` while retaining Switch Card profile names, identity avatar, name, title, organization, and primary star; local JVM/Robolectric tests passed; physical-device verification pending |

No source code or deployment changes are implied by this log.

## Owner evidence — 2026-12-22
WAL-01 reissue working and HOST-01 accepted by owner on 2026-12-21. UI-02 single Featured badge visible in expanded screenshot. UI-01 bright-cover contrast correction and UI-05 stack ordering implemented and verified in local JVM/Robolectric tests (24/24 passed) on 2026-12-22; physical-device acceptance for UI-01 bright Esri cover, UI-03 light theme, UI-04 issued-state label, UI-05 ordering, and manual QA-01 remain pending.

## Latest owner acceptance — 2026-12-22
Owner confirmed UI-01 through UI-05 working on 2026-12-22. Share screenshots show readable QR actions and Add for unissued profiles / Manage for Esri. WAL-01 and HOST-01 previously accepted. This supersedes earlier pending acceptance statements for these refinements only; full QA-01, physical backup/restore and production Wallet access remain pending. UI-06 approved, not implemented or tested.
