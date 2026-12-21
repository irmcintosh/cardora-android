# Cardora test plan

Baseline v5.0 — 2026-12-21. All checks below are pending for the next changed build unless explicitly noted. Documentation changes alone do not constitute test execution.

| ID | Check | Expected result |
|---|---|---|
| T-01 | Build and local JVM/Robolectric tests | Successful build; no regressions |
| T-02 | Primary/Featured independence, browse, restart, delete | Correct persistent defaults and valid fallbacks |
| T-03 | Collapsed/expanded stack, light/dark covers | Gestures and selection preserved; readable text with contrast shadow protection (UI-01); exactly one Featured badge in expanded view (UI-02); local JVM tests passed; **physical-device verification pending** |
| T-04 | Share QR, Save QR, Custom Share, VCF, Wallet labels | High-contrast actionable buttons (UI-03); dynamic "Add" vs "Manage Google Wallet" labels based on local pass status (UI-04); local JVM tests passed; **physical-device verification pending** |
| T-05 | Native Wallet on published build | Existing signing identity authorized; add/manage works; QR scans; no required backend |
| T-06 | Wallet logo per profile & Reissue Pass | Local JVM/Robolectric payload, URL validation, UI, fallback, and Reissue Pass fresh object ID generation & conditional persistence checks passed; **physical-device Google Wallet verification pending** (list/expanded pass icon rendering, cross-profile isolation, and Reissue Pass flow bypassing Google backend icon caching) |
| T-07 | Hosted-card removal | Local JVM/Robolectric checks passed (Share standalone Wallet without Online sharing/Hosted Business Card, Help & FAQ category removed, direct vCard QR even with legacy hosted fields, ordinary websites preserved, legacy hosted backup SHA-256 validation & restore); **physical-device verification pending** |
| T-08 | Backup round trip | Local JVM/Robolectric backup round trip (including per-profile Wallet logo and legacy backups without `logoUrl`) passed; physical-device restore verification pending |
| T-09 | Widget and shortcut | Correct Primary card, QR and resize behavior |
| T-10 | Developer options | Hidden by default; seven taps, persistence and disable work |
| T-11 | Help/privacy/terms | Match implemented behavior, not planned behavior |
| T-12 | Production Wallet access | Verify review result and TEST ONLY label on physical device |

## Evidence and release gate
Record build/version, device, test result, evidence and owner acceptance. Run applicable tests after each change; do not mark complete on compilation alone. Owner previously confirmed Featured browsing and published native Wallet issuance, but those observations are not a new regression run. On 2026-12-21, WAL-01 (including targeted Reissue Pass for Google backend object caching), HOST-01, and UI-01..04 local JVM/Robolectric tests (`GoogleWalletIntegrationTest`, `CardoraCoreUnitTest`, `CardoraRobolectricTest`, `FunctionalIntegrationTest`, and targeted `UiRefinementVerificationTest` suites) and debug compilation passed; physical-device verification for WAL-01, HOST-01, and UI-01..04 remains pending owner confirmation. No signing, package or version changes without authorization.
