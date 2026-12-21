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

No source code or deployment changes are implied by this log.
