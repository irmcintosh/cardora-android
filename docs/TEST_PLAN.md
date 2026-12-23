# Cardora test plan

Baseline v5.0 — 2026-12-21. All checks below are pending for the next changed build unless explicitly noted. Documentation changes alone do not constitute test execution.

| ID | Check | Expected result |
|---|---|---|
| T-01 | Build and local JVM/Robolectric tests | Successful build; no regressions |
| T-02 | Primary/Featured independence, browse, restart, delete | Correct persistent defaults and valid fallbacks |
| T-03 | Collapsed/expanded stack, light/dark covers | Gestures and selection preserved; adaptive bright-cover localized text scrim, WCAG >= 4.5:1 title & frosted Primary badge contrast across all 12 accent presets without over-darkening dark covers (UI-01); exactly one Featured badge in expanded view (UI-02); local JVM/Robolectric tests passed on 2026-12-22; **physical-device verification pending** (especially bright Esri cover in expanded view) |
| T-04 | Share QR, Save QR, Custom Share, VCF, Wallet labels | High-contrast actionable buttons (UI-03); dynamic "Add" vs "Manage Google Wallet" labels based on local pass status (UI-04); local JVM tests passed; **physical-device verification pending** |
| T-05 | Native Wallet on published build | Existing signing identity authorized; add/manage works; QR scans; no required backend |
| T-06 | Wallet logo per profile & Reissue Pass | Local JVM/Robolectric payload, URL validation, UI, fallback, and Reissue Pass fresh object ID generation & conditional persistence checks passed; **physical-device Google Wallet verification pending** (list/expanded pass icon rendering, cross-profile isolation, and Reissue Pass flow bypassing Google backend icon caching) |
| T-07 | Hosted-card removal | Local JVM/Robolectric checks passed (Share standalone Wallet without Online sharing/Hosted Business Card, Help & FAQ category removed, direct vCard QR even with legacy hosted fields, ordinary websites preserved, legacy hosted backup SHA-256 validation & restore); **physical-device verification pending** |
| T-08 | Backup round trip | Local JVM/Robolectric backup round trip (including per-profile Wallet logo and legacy backups without `logoUrl`) passed; physical-device restore verification pending |
| T-09 | Widget and shortcut | Correct Primary card, QR and resize behavior |
| T-10 | Developer options | Hidden by default; seven taps, persistence and disable work |
| T-11 | Help/privacy/terms | Match implemented behavior, not planned behavior |
| T-12 | Production Wallet access | Verify review result and TEST ONLY label on physical device |

| T-13 | UI-05 stack ordering | Local JVM/Robolectric tests (`Ui05AndUi01VerificationTest`, `ProfilesWalletUiTest`, `UiRefinementVerificationTest`) passed on 2026-12-22 covering 1, 2, 3, 4, and 6 cards, acceptance example (`Consulting, NCNG, Esri, Personal`), identical collapsed peek vs expanded visual order, new/duplicate cards at back, foreground selection, horizontal pager browsing, edit, restart, delete, backup/restore, Primary/Featured independence, and no missing/duplicate cards; **physical-device verification pending** |

| T-14 | UI-06 Share header | Local JVM/Robolectric tests (`UiRefinementVerificationTest`) passed on 2026-12-22 verifying the absence of the conditional "Sharing [profile name]" label for non-Primary profiles while preserving avatar, name, title, organization, Primary star, Switch Card selector, and QR/VCF/Wallet actions; **physical-device verification pending** |

## Evidence and release gate
Record build/version, device, test result, evidence and owner acceptance. Run applicable tests after each change; do not mark complete on compilation alone. Owner previously confirmed Featured browsing and published native Wallet issuance, but those observations are not a new regression run. On 2026-12-21, WAL-01 (including targeted Reissue Pass for Google backend object caching), HOST-01, and UI-01..04 local JVM/Robolectric tests and debug compilation passed. On 2026-12-22, focused UI-05 ordering and UI-01 bright-cover contrast tests (`Ui05AndUi01VerificationTest` 7/7, `ProfilesWalletUiTest` 4/4, `UiRefinementVerificationTest` 13/13 — 24/24 passed) and debug compilation (`compile_applet`) passed; physical-device verification for UI-01 bright Esri cover, UI-03 light theme, UI-04 issued-state label, UI-05 stack ordering, and manual QA-01 remain pending owner confirmation. No signing, package or version changes without authorization.

## Owner evidence — 2026-12-22
WAL-01 reissue working and HOST-01 accepted by owner on 2026-12-21. UI-02 single Featured badge visible in expanded screenshot. UI-01 bright-cover contrast correction and UI-05 consistent stack ordering implemented and verified locally on 2026-12-22; physical-device verification for UI-01 bright Esri cover, UI-03 light theme, UI-04 issued-state label, UI-05 ordering, and manual QA-01 remain pending.

## Latest owner acceptance — 2026-12-22
Owner confirmed UI-01 through UI-05 working on 2026-12-22. Share screenshots show readable QR actions and Add for unissued profiles / Manage for Esri. WAL-01 and HOST-01 previously accepted. This supersedes earlier pending acceptance statements for these refinements only; full QA-01, physical backup/restore and production Wallet access remain pending. UI-06 approved, not implemented or tested.
