<!--
Passlify change process: passlify-spec/coordination/CHANGE_PROCESS.md
Spec → Spec Kit full cycle → this branch → Wiser review PASS → CI green → PR → the OWNER merges.
Claude never merges. One PR never spans two repos. Delete hint comments, not sections; write "n/a" + why.
-->

## What and why

<!-- One or two sentences. Task id (ACTIVE_WORK.md) if there is one. -->

## Spec

- **Product spec (passlify-spec):** <!-- path + section, e.g. domains/orders/FEES.md §3, and the spec PR link -->
- **Spec Kit feature folder:** `specs/NNN-<slug>/` <!-- spec.md · plan.md · tasks.md; analyze: no CRITICAL -->
- **Linked PRs in other repos:** <!-- merge order: passlify-spec → core → UIs / gate; or "none" -->

## Wiser code review

- **Report:** `specs/NNN-<slug>/review.md`
- **Status:** PASS <!-- no open Blocker/Major; not stale (re-run after any later commit). Waivers only by the owner. -->

## Tests run

- [ ] `./gradlew :domain:test :api:test` — verdict rules + OpenAPI drift check (CI: `build`)
- [ ] `./gradlew :app:test :app:lintDebug :app:assembleDebug`
- [ ] Instrumented tests on an emulator/device (`:app:connectedDebugAndroidTest`), if storage, Room or Keystore changed
- [ ] Real-phone check at a door (online + offline), if the scan path changed
- Not run, and why: <!-- e.g. full-stack E2E not affected -->

## Screens checked

- [ ] Phone, dark theme, at hip height (audio + haptic verdicts distinguishable)
- [ ] Small phone (~360 dp) and large phone

<!-- Screenshots or "n/a — no UI change". -->

## Migration and deploy notes

- **Room / SQLCipher migration:** <!-- schema version, migration test; or "none" -->
- **Contract dependency:** <!-- DEP-### / core PR; or "none" -->
- **Release:** <!-- versionName/versionCode, -PgateApiUrl, signing; or "no release" -->

## Checklist

- [ ] Branch is `feat/…`, `fix/…` or `chore/…`; nothing committed to `main`
- [ ] `ACTIVE_WORK.md` / `HANDOFF_LOG.md` / project `CHANGELOG.md` updated in the passlify-spec PR (if needed)
- [ ] No secrets; new env vars documented as names only (`architecture/ENVIRONMENT_VARIABLES.md`)
