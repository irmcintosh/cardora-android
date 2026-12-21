# Cardora test plan

Baseline v5.0 — 2026-12-21. All checks below are pending for the next changed build unless explicitly noted. Documentation changes alone do not constitute test execution.

| ID | Check | Expected result |
|---|---|---|
| T-01 | Build and local JVM/Robolectric tests | Successful build; no regressions |
| T-02 | Primary/Featured independence, browse, restart, delete | Correct persistent defaults and valid fallbacks |
| T-03 | Collapsed/expanded stack, light/dark covers | Gestures and selection preserved; readable text; no duplicate badge if UI changes approved |
| T-04 | Share QR, Save QR, Custom Share, VCF | Valid exports and scan/import on physical device; no unwanted fields |
| T-05 | Native Wallet on published build | Existing signing identity authorized; add/manage works; QR scans; no required backend |
| T-06 | Wallet logo per profile | Correct icon in list and expanded pass; missing/invalid source fallback; no cross-profile changes; verify existing pass update behavior |
| T-07 | Hosted-card removal | No obsolete UI or active dependency; offline sharing works; legacy backup restore safe; no accidental removal of ordinary websites |
| T-08 | Backup round trip | Profiles, photos, styles, Primary and Featured preserved; old backups compatible; corrupt/oversized files handled safely |
| T-09 | Widget and shortcut | Correct Primary card, QR and resize behavior |
| T-10 | Developer options | Hidden by default; seven taps, persistence and disable work |
| T-11 | Help/privacy/terms | Match implemented behavior, not planned behavior |
| T-12 | Production Wallet access | Verify review result and TEST ONLY label on physical device |

## Evidence and release gate
Record build/version, device, test result, evidence and owner acceptance. Run applicable tests after each change; do not mark complete on compilation alone. Owner previously confirmed Featured browsing and published native Wallet issuance, but those observations are not a new regression run. No signing, package or version changes without authorization.
