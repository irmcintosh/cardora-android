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
| D-11 | UI refinements (UI-01 through UI-04) | Implemented in one focused session: text contrast shadow and scrim protection (UI-01), duplicate Featured badge removal in expanded card view (UI-02), high-contrast Share/Save QR buttons aligned with VCF actions (UI-03), and dynamic "Add/Manage Google Wallet" labels across Share and action sheets with honest local status copy (UI-04); physical-device verification pending |
| D-12 | Future enhancements and backlog | Proposed/deferred only; not approved for implementation |

| D-13 | Consistent stack ordering (UI-05) | Approved 2026-12-22; Maintain a stable base stack order, with newly created cards inserted at the back. Move only the currently viewed card to the foreground; preserve the relative order of all other cards. Featured determines the default foreground on launch; Primary controls sharing/widget only. Collapsed peeks must be the nearest two background cards in the same back-to-front order as the expanded stack. Expansion/collapse changes spacing only. Preserve pager browsing and selection; editing, restart and restore must not unexpectedly reorder cards. |
| D-14 | Manual QA-01 | Approved approach: owner physical-device acceptance; targeted implementation tests only, no separate AI Studio regression session unless needed |

No source code or deployment changes are implied by this log.

## Owner evidence — 2026-12-22
WAL-01 reissue working and HOST-01 accepted by owner on 2026-12-21. UI-02 single Featured badge visible in expanded screenshot. UI-01 bright Esri cover remains low contrast; UI-03 light theme and UI-04 issued-state verification remain outstanding. Earlier pending statements are superseded only to this extent. UI-05 root cause inspected in MyCardsScreen.kt: collapsed reverses visible background cards while expanded does not. UI-05 approved, not implemented or tested. QA-01 manual acceptance remains pending.
