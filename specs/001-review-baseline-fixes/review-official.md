# Code review: wt-core fix/review-baseline-core, wt-client fix/review-baseline-client, wt-gate fix/review-baseline-gate, wt-admin fix/review-baseline-admin

<!-- Written by wiser-code-review. Rendered by check-review.py: change it only through /wiser-code-review:waive or by running the review again. -->

Status: PASS
Date: 2026-12-23

## Summary

- Target: wt-core on fix/review-baseline-core, 94 paths and 5843 changed lines since 3948e24; wt-client on fix/review-baseline-client, 96 paths and 4283 changed lines since 42fc4eb; wt-gate on fix/review-baseline-gate, 56 paths and 3043 changed lines since 8fc5779; wt-admin on fix/review-baseline-admin, 105 paths and 3744 changed lines since 8982f7f
- Open: 0 Blocker, 0 Major, 5 Minor
- Gate: PASS: no Blocker or Major is open
- Waived: CR-01 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-02 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-03 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-04 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-05 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-06 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-07 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-08 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-09 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-10 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-11 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-12 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-13 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-14 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-15 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-16 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-17 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-18 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-19 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-20 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-21 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-22 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-23 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-24 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-25 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-26 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-27 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-28 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-29 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-30 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-31 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-32 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23), CR-33 (Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23)

## Findings

| ID | Severity | Category | Location | Rule | Title | Fix | Disposition | By | Date |
|---|---|---|---|---|---|---|---|---|---|
| CR-01 | Blocker | Security | wt-core:src/main/java/com/passlify/core/organization/OrganizationService.java:195 | - | An organizer can undo an admin's un-verify without any admin approval. | only auto-approve on a genuine first entry (no approved details have ever existed), or have un-verify set a 'pending' marker, for example bankDetailsChangedAt = now. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-02 | Major | Correctness | wt-core:src/main/java/com/passlify/core/registration/RegistrationRequestService.java:261 | - | The OFF-CR-01 rule ('never a second usable grant for one buyer and event') only looks for another APPROVED request. | in holdsApprovedGrant (or a new query), also count other CONVERTED requests whose converted order is PENDING_PAYMENT, and consider whether retakeGrantOf re-taking an EXPIRED grant should apply the same check. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-03 | Major | Correctness | wt-core:src/main/java/com/passlify/core/registration/RegistrationGrantService.java:125 | - | A late payment for an order bought on a grant can be refused even though that very grant is now APPROVED and unused. | re-take by `r.id = order.getApprovalRequestId()` with status in (APPROVED, EXPIRED), or CONVERTED-by-this-order. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-04 | Major | Maintainability | wt-core:src/main/java/com/passlify/core/order/CheckoutService.java:225 | wt-core:CLAUDE.md:75 | Validation was added inline in service methods, against the repo convention. | move these into CheckoutValidator / OrganizationValidator / a registration and waitlist validator. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-05 | Major | Correctness | wt-core:src/main/java/com/passlify/core/order/CheckoutService.java:215 | - | A mixed-event checkout body gets the wrong error, and the comment overstates what the check avoids. | run the OFF-CR-06 membership check right after loading firstTt, before rejectVisiblySoldOut / the bank-transfer check / the event lock. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-06 | Major | Performance | wt-core:src/main/java/com/passlify/core/payment/PaymentService.java:191 | - | The order's row lock is now held across slow external work, so other operations on that order wait for the whole call. | do the gateway call outside the lock (lock, check state, release, call the gateway, re-lock and reconcile), or make sure every gateway/renderer call has a short timeout. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-07 | Major | Correctness | wt-core:src/main/java/com/passlify/core/waitlist/WaitlistEntryRepository.java:72 | - | These bulk updates wipe the caller's whole persistence context, not just the waitlist entries. | drop clearAutomatically and refresh/evict only the affected WaitlistEntry (em.refresh / em.detach), or document that callers must not reuse their entities. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-08 | Major | Security | wt-core:src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:430 | - | A guesser can confirm that a code exists (but is used up) without spending any of the promo failure budget. | decide whether LIMIT_REACHED should spend the budget like the 422s, and include it if so. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-09 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:319 | - | After a resumed hold is reopened with Edit, the 'did anything change' check compares against the wrong baseline. | build the held key from the order itself (or use a state flag so the capture runs on the next render), and add a test that passes `initialOrder`. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-10 | Major | Correctness | wt-client:src/features/order/order-confirmation.tsx:212 | - | On the order page, one failed re-read while a payment is settling now leaves the buyer on the 'Something went wrong' screen for good. | keep showing the last good `order` when `isError && data`, and while the last known status is pending, poll more slowly instead of stopping. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-11 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:1442 | - | After an amend fails with 409 INVALID_STATE, the form says 'We couldn't update your details. | track the re-read in its own `settling` state, and hide the previous-hold note (or show a neutral 'checking' note) until it resolves, including when the re-read fails. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-12 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:552 | - | After 'Reserve again' (or any new hold made on the page), the next Edit still shows the 'please enter these details again' note, although the form already holds everything just submitted. | call `setResumedFromUrl(false)` in `createOrderMutation.onSuccess` (and/or in `reReserve`). | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-13 | Major | Correctness | wt-client:src/features/event/api.ts:126 | - | Once core answers 404 for a slug, every visitor served by that server process gets a 404 for it for 60 seconds, and nothing clears that memory on publish or republish. | clear the entry wherever the event's cache tag is revalidated, or shorten the 60-second memory, or skip it for slugs already in `knownSlugs`; or confirm the trade-off with the owner. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-14 | Major | Security | wt-client:src/lib/sentry-scrub.ts:37 | - | `ENCODED_VALUE_RE` still takes quadratic time, although its comment says it was made linear (RV2-F37). | exclude `?` (and `=`) from the leading value class, as was done for `;`, and add the `?a=` case to the linearity test. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-15 | Major | Maintainability | wt-client:src/features/checkout/limits.ts:6 | wt-client:CLAUDE.md:49 | This breaks a CLAUDE.md rule (`<worktree>/CLAUDE.md`, Rules): "Backend is the single source of truth — no pricing/inventory/order/payment logic here." `export const MAX_PER_LINE = 100` copies core's `CheckoutValidator.PLATFORM_MAX_PER_LINE`, and `capOf` and `buildCheckoutLines` enforce it. | get the owner's waiver on record, or have core expose the cap on the ticket type (as a DEP item) and read it from there. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-16 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:208 | - | "Delete it and start clean" can freeze the app (ANR). | launch it on `io` the way retryStorage()/closeEvent() do, and reset the navigator only after the state became None. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-17 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt:158 | - | A corrupt event database is probably still deleted automatically, which breaks the new 'never an automatic wipe' rule (RV2-F01). | install a corruption handler that only logs and rethrows, so openOrStartClean can raise StorageUnrecoverable. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-18 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/platform/camera/CameraPreview.kt:157 | - | The camera may stay dead until the app restarts, and the new tap-to-retry (LAST-F23) may not recover it. | don't cancel the provider future on cancellation (just remove the listener), or wrap it so the cancel isn't passed on. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-19 | Major | Performance | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:112 | - | Both stores still read storage on the main thread when they are first built. | start loaded=false and do the first ensureLoaded() on the IO dispatcher too. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-20 | Major | Performance | wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateDatabase.kt:123 | wt-gate:CLAUDE.md:67 | A scan can block on a manifest download, which breaks the CLAUDE.md rule "Never block a scan on the network, a manifest download, or a sync." applyAndRetype now adds, inside the same write transaction as a delta, an UPDATE across every entry of each changed ticket type (a full download already rewrote the whole table). | keep download writes short (chunk the transactions, retype outside the delta transaction), or move the admission write off the main thread with a bounded wait. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-21 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt:73 | - | A truncated key file is only treated as permanently lost when it is 12 bytes or smaller. | use `bytes.size < IV_BYTES + TAG_BITS / 8` in both. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-22 | Major | Maintainability | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:75 | wt-gate:CLAUDE.md:72 | StorageUnavailableScreen is a new full-screen destination, against CLAUDE.md (repo root): "Five screens and one modal. | get the owner's approval recorded before merge, or fold the state into an existing screen or the modal. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-23 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/platform/feedback/ScanFeedback.kt:68 | wt-gate:CLAUDE.md:59 | 'Can't verify' and 'scan didn't complete' still sound exactly like a refusal. | give problems a different tone or length (CR-73 was about exactly this), or confirm that DESIGN_SYSTEM.md really requires the same sound. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-24 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/access/AccessLostScreen.kt:78 | - | On the access-lost screen, the discard confirmation can appear with its red button already showing. | use separate flags, or reset `confirming` when queueLoaded changes. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-25 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt:317 | - | A close during a manifest download can leave the closed event's data in memory. | check generation inside reset before writing memory (or take loadLock), and clear memory again when the check fails. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-26 | Major | Correctness | wt-admin:src/features/events/checkin/useCheckIn.ts:107 | - | At the door, the operator can see 'SCAN NOT ACCEPTED' for ticket B while the triple 'can't verify' tone plays for ticket A, and A's Rescan button never appears. | call showRejection(null) in this branch, as onError's transport path already does. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-27 | Major | Security | wt-admin:src/features/admin/routes/AdminOrganizationsPage.tsx:97 | - | Toggling 'verified' in the organizations table approves a changed bank account that the admin has never seen. | send reviewed details only from the screen that shows them (the bankApproval banner). | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-28 | Major | Correctness | wt-admin:src/components/ui/date-time-field.tsx:192 | - | A time the organizer typed but that doesn't parse (e.g. | in pickDate, if timeText is non-empty and doesn't parse, keep it and emit invalidValue instead of falling back. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-29 | Major | Correctness | wt-admin:src/features/events/setup/SetupSections.tsx:234 | - | The event-type select can show a category the event doesn't have. | always render the saved type as an option (disabled when it is not selectable), or keep the empty option enabled when the saved id is not in typeOptions. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-30 | Major | Correctness | wt-admin:src/features/admin/usePlatformCuration.ts:36 | - | For some organizations, verification can never succeed, and the admin is told every time that the bank details 'changed — reload and review again'. | record a DEP so core treats a missing holder as matching a missing reviewed holder (or returns a distinct code), and give that case its own copy. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-31 | Major | Correctness | wt-admin:src/features/events/api/useOrders.ts:147 | - | The order drawer or page can miss a credit note that is still being issued. | base the expectation on data from core (refund count, or refundedMinor compared with the credit notes' totals), not on what this view happened to observe. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-32 | Major | Maintainability | wt-admin:src/features/admin/usePlatformCuration.ts:21 | wt-admin:CLAUDE.md:49 | This breaks the CLAUDE.md rule "No hand-written API types" (passlify-admin-ui/CLAUDE.md, Rules). | derive it as `{ id: string } & components['schemas']['SetVerifiedRequest']`. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-33 | Major | Maintainability | wt-admin:src/features/events/orders/OrderDetailParts.tsx:424 | wt-admin:CLAUDE.md:45 | This breaks the CLAUDE.md rule "Backend is the single source of truth — no business logic (pricing/inventory/state) here". | take the refundable amount from core (DEP-037) and show it, instead of extending the local formula. | waived | Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23) | 2026-12-23 |
| CR-34 | Minor | Maintainability | wt-core:src/main/java/com/passlify/core/ticket/TicketTypeRepository.java:130 | - | A Javadoc is attached to the wrong method. | move the RV4-F1 Javadoc onto lockAll. | open | - | - |
| CR-35 | Minor | Performance | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt:82 | - | The roster recount does disk reads on the CPU thread pool. | default `background` to Dispatchers.IO, or split the read (IO) from Roster.build (Default). | open | - | - |
| CR-36 | Minor | Maintainability | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/close/CloseEventDialog.kt:155 | - | Two KDoc blocks sit back to back above unreadCount(). | move it above unreadWarning() or delete it. | open | - | - |
| CR-37 | Minor | Maintainability | wt-admin:src/lib/problemCopy.ts:22 | - | The 'bank account awaiting approval' explanation depends on matching core's English human-readable text. | record a DEP for a distinct code or param from core. | open | - | - |
| CR-38 | Minor | Correctness | wt-admin:src/features/events/setup/programme/ProgrammeCard.tsx:308 | - | The 'image from another site is blocked' hint can appear for images the CSP actually allows. | treat data: and blob: schemes as allowed before comparing origins. | open | - | - |

## Details

### CR-01 An organizer can undo an admin's un-verify without any admin approval.

- Location: wt-core:src/main/java/com/passlify/core/organization/OrganizationService.java:195
- Finder candidate: F1
- Graded: Blocker — a security exposure
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** Admin un-verifies org X because the account looks fraudulent, and approved_bank_account_* becomes null. The organizer saves the profile (changes only the display name, same bank details). bankChanged is false and pendingApproval is false, so approveCurrentBankDetails() runs. Bank-transfer buyers are again shown the withdrawn account and checkout's requireApprovedAccount passes.

**Evidence.** ```
notifyBankChange(o);
        } else if (!o.bankDetailsPendingApproval()) {
            // CR-05: first entry or unchanged details are trusted (as for payouts); while a change is pending, buyers
```

**Suggested fix.** only auto-approve on a genuine first entry (no approved details have ever existed), or have un-verify set a 'pending' marker, for example bankDetailsChangedAt = now.

### CR-02 The OFF-CR-01 rule ('never a second usable grant for one buyer and event') only looks for another APPROVED request.

- Location: wt-core:src/main/java/com/passlify/core/registration/RegistrationRequestService.java:261
- Finder candidate: F2
- Graded: Major — a real defect on a less common path (concurrent)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** Buyer's grant G1 is CONVERTED by unpaid order O1. Buyer submits request R2 (allowed, since CONVERTED is not in ACTIVE) and the organizer approves it (holdsApprovedGrant is false). The buyer now holds two usable grants: they can pay O1 and also check out with R2.

**Evidence.** ```
// OFF-CR-01: never a second usable grant for one buyer and event.
        if (requests.holdsApprovedGrant(r.getEventId(), r.getBuyerSubject(), r.getId())) {
            throw ApiException.conflict("This buyer already holds an approval for this event");
```

**Suggested fix.** in holdsApprovedGrant (or a new query), also count other CONVERTED requests whose converted order is PENDING_PAYMENT, and consider whether retakeGrantOf re-taking an EXPIRED grant should apply the same check.

### CR-03 A late payment for an order bought on a grant can be refused even though that very grant is now APPROVED and unused.

- Location: wt-core:src/main/java/com/passlify/core/registration/RegistrationGrantService.java:125
- Finder candidate: F3
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** O1 lapses, so G is restored. O2 takes G, so convertedOrderId = O2. O2 lapses, so G is APPROVED again (convertedOrderId still O2). The buyer's payment for O1 arrives late. reReserve calls retakeGrantOf(O1), which updates 0 rows, and existsByConvertedOrderIdAndStatus(O1, CONVERTED) is false, so the payment is flagged LATE_PAYMENT (Stripe: parked for refund; Raiffeisen: reversed) even though G is free for O1.

**Evidence.** ```
@Transactional
    public boolean retakeForLatePayment(UUID orderId) {
        return requests.retakeGrantOf(orderId) > 0
```

**Suggested fix.** re-take by `r.id = order.getApprovalRequestId()` with status in (APPROVED, EXPIRED), or CONVERTED-by-this-order.

### CR-04 Validation was added inline in service methods, against the repo convention.

- Location: wt-core:src/main/java/com/passlify/core/order/CheckoutService.java:225
- Finder candidate: F4
- Rule: wt-core:CLAUDE.md:75
- Rule text: **Validation** lives in dedicated `XxxValidator` @Services, not inline in service methods.
- Graded: Major — a preference with no behavioural effect
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** Breaks /CLAUDE.md (repo root): "**Validation** lives in dedicated `XxxValidator` @Services, not inline in service methods."

**Evidence.** ```
// tier is refused without ever locking it (whichever line sorts first).
        List<UUID> orderedIds = ordered.stream().map(CreateOrderRequest.Line::ticketTypeId).distinct().toList();
        java.util.Set<UUID> ofEvent = new java.util.HashSet<>(
```

**Suggested fix.** move these into CheckoutValidator / OrganizationValidator / a registration and waitlist validator.

### CR-05 A mixed-event checkout body gets the wrong error, and the comment overstates what the check avoids.

- Location: wt-core:src/main/java/com/passlify/core/order/CheckoutService.java:215
- Finder candidate: F5
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** A MANUAL event without an approved account gets a body with one priced line of this event plus a tier from another event. The response is 409 BANK_DETAILS_REQUIRED rather than NOT_SELLABLE, and a capacity event's row lock is acquired before the refusal.

**Evidence.** ```
if (bankTransfer != null) {   // RV4-F6: before any lock (VER-CR-07: the rule lives in the validator)
            bankTransfer.requireApprovedAccountIfSurelyPaid(firstTt.getEvent(), ordered, req.promoCode());
        }
```

**Suggested fix.** run the OFF-CR-06 membership check right after loading firstTt, before rejectVisiblySoldOut / the bank-transfer check / the event lock.

### CR-06 The order's row lock is now held across slow external work, so other operations on that order wait for the whole call.

- Location: wt-core:src/main/java/com/passlify/core/payment/PaymentService.java:191
- Finder candidate: F6
- Graded: Major — a real defect on a less common path (concurrent)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** The Stripe API is slow (e.g. 20 s). For that whole time, a refund, a buyer cancel, an amend, or the after-commit receipt issuance for the same order blocks on the row lock while holding its own connection.

**Evidence.** ```
// LAST-F4: serialize with a second "Pay" (and with webhooks, refunds, expiry), so the reuse below sees it.
        orderLocks.lockOrder(orderId);
        Order order = orders.findById(orderId)
```

**Suggested fix.** do the gateway call outside the lock (lock, check state, release, call the gateway, re-lock and reconcile), or make sure every gateway/renderer call has a short timeout.

### CR-07 These bulk updates wipe the caller's whole persistence context, not just the waitlist entries.

- Location: wt-core:src/main/java/com/passlify/core/waitlist/WaitlistEntryRepository.java:72
- Finder candidate: F7
- Graded: Major — a real defect on a less common path
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** EventService.cancel modifies Event e, then publishes Cancelled, and closeAll's closeOffer clears the context. Any later listener or caller code that changes e or another pre-loaded entity (or walks a lazy collection) either loses the change or gets a LazyInitializationException.

**Evidence.** ```
@org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = true)
    @org.springframework.data.jpa.repository.Query("update WaitlistEntry e set e.status = :to, e.offeredQuantity = 0, "
            + "e.decidedAt = :now where e.id = :id and e.status = :offered")
```

**Suggested fix.** drop clearAutomatically and refresh/evict only the affected WaitlistEntry (em.refresh / em.detach), or document that callers must not reuse their entities.

### CR-08 A guesser can confirm that a code exists (but is used up) without spending any of the promo failure budget.

- Location: wt-core:src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:430
- Finder candidate: F8
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** An attacker iterating codes via POST /api/v1/orders gets 409 PROMO_CODE_LIMIT_REACHED for real-but-exhausted codes, at no failure cost, while wrong codes cost budget. That leaks which codes are valid.

**Evidence.** ```
/** A promo-code answer that tells a guesser something (invalid, expired, not applicable, closed) — the 422s. */
    static boolean isPromoFailure(Object errorCode) {
        return errorCode instanceof com.passlify.core.common.error.ErrorCode code
```

**Suggested fix.** decide whether LIMIT_REACHED should spend the budget like the 422s, and include it if so.

### CR-09 After a resumed hold is reopened with Edit, the 'did anything change' check compares against the wrong baseline.

- Location: wt-client:src/features/checkout/checkout-form.tsx:319
- Finder candidate: F10
- Graded: Major — a real defect on a less common path
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** A signed-in buyer holds an order with phone 0601234567 and opens it again through the open-orders 'Pay' <Link>. That is a client-side navigation, so the session is already loaded. They click Edit, clear the phone and press Save. The form now matches the stale key {email: account, name: account, phone: undefined}, so `resumePreviousHold()` runs and no PATCH is sent: the hold keeps the phone. The same happens when they change the e-mail or name back to their account values. Guests instead send a PATCH that changes nothing on every unchanged save, and that request can fail with 429 or 409.

**Evidence.** ```
captureHeldKey.current = false
    heldBodyKey.current = bodyKey(orderBody())
  })
```

**Suggested fix.** build the held key from the order itself (or use a state flag so the capture runs on the next render), and add a test that passes `initialOrder`.

### CR-10 On the order page, one failed re-read while a payment is settling now leaves the buyer on the 'Something went wrong' screen for good.

- Location: wt-client:src/features/order/order-confirmation.tsx:212
- Finder candidate: F11
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** A buyer comes back from the payment provider and the order is PENDING_PAYMENT. Core answers one poll with 503 or 429 twice (retry: 1), so the query goes into error. The page shows 'Something went wrong' and no further polls are scheduled. The PAID confirmation never appears until the buyer clicks Try again or switches back to the tab. Before this change the page recovered on the next poll, 4-8 seconds later.

**Evidence.** ```
// against the budgets like successful ones.
      if (query.state.status === 'error') return false
      const reads = query.state.dataUpdateCount + query.state.errorUpdateCount
```

**Suggested fix.** keep showing the last good `order` when `isError && data`, and while the last known status is pending, poll more slowly instead of stopping.

### CR-11 After an amend fails with 409 INVALID_STATE, the form says 'We couldn't update your details.

- Location: wt-client:src/features/checkout/checkout-form.tsx:1442
- Finder candidate: F12
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** The hold expires or is cancelled on the server while the buyer edits, and core answers the amend with 409 INVALID_STATE. If the follow-up GET fails (network error or 429), the buyer is told the reservation is still held. 'Back to your reservation' then takes them to a review step whose Pay button can only fail.

**Evidence.** ```
) : null}
                    {previousHold && amendError && !amendExpired && !(amendUndecided && amendMutation.isPending) ? (
                      // VER-CR-19: also next to a 429 notice — the way back to the unchanged hold is always there.
```

**Suggested fix.** track the re-read in its own `settling` state, and hide the previous-hold note (or show a neutral 'checking' note) until it resolves, including when the re-read fails.

### CR-12 After 'Reserve again' (or any new hold made on the page), the next Edit still shows the 'please enter these details again' note, although the form already holds everything just submitted.

- Location: wt-client:src/features/checkout/checkout-form.tsx:552
- Finder candidate: F13
- Graded: Major — a real defect on a less common path
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** A COMPANY buyer resumes a hold from the URL, re-enters the company data, and the hold expires. They click 'Reserve again', which creates a new hold from the full form, then click Edit. The page asks them to re-enter company details, extra answers and attendee names that are already filled in.

**Evidence.** ```
const reReserve = () => {
    setHoldGone(false)
```

**Suggested fix.** call `setResumedFromUrl(false)` in `createOrderMutation.onSuccess` (and/or in `reReserve`).

### CR-13 Once core answers 404 for a slug, every visitor served by that server process gets a 404 for it for 60 seconds, and nothing clears that memory on publish or republish.

- Location: wt-client:src/features/event/api.ts:126
- Finder candidate: F14
- Graded: Major — a real defect on a less common path
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** An organizer opens /en/events/new-show before clicking Publish, so core answers 404 and the slug is remembered. They publish and share the link. Every visitor served by that process sees the 404 page (with a noindex title) for up to a minute, without core being asked again.

**Evidence.** ```
knownSlugs.delete(lower)
    notFound.set(lower, Date.now() + NOT_FOUND_TTL_MS)
    throw toApiError(404, undefined)
```

**Suggested fix.** clear the entry wherever the event's cache tag is revalidated, or shorten the 60-second memory, or skip it for slugs already in `knownSlugs`; or confirm the trade-off with the owner.

### CR-14 `ENCODED_VALUE_RE` still takes quadratic time, although its comment says it was made linear (RV2-F37).

- Location: wt-client:src/lib/sentry-scrub.ts:37
- Finder candidate: F15
- Graded: Major — a real defect on a less common path (crafted input)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** A link whose fragment is 200 KB to 1 MB of repeated `?a=` ending in `%zz` loads normally, because the fragment is never sent to the server. The first Sentry breadcrumb or event that scrubs location.href then spends seconds to minutes in this regex, freezing the tab.

**Evidence.** ```
// (linear on `;a=;a=…`, RV2-F37); a value starts at the start of the string too (RV2-F29).
const ENCODED_VALUE_RE = /((?:^|[?&#;])[A-Za-z0-9_.-]+=)([^&#;%\s"'<>]*%[0-9A-Fa-f]{2}[^&#;\s"'<>]*)/g
```

**Suggested fix.** exclude `?` (and `=`) from the leading value class, as was done for `;`, and add the `?a=` case to the linearity test.

### CR-15 This breaks a CLAUDE.md rule (`<worktree>/CLAUDE.md`, Rules): "Backend is the single source of truth — no pricing/inventory/order/payment logic here." `export const MAX_PER_LINE = 100` copies core's `CheckoutValidator.PLATFORM_MAX_PER_LINE`, and `capOf` and `buildCheckoutLines` enforce it.

- Location: wt-client:src/features/checkout/limits.ts:6
- Finder candidate: F16
- Rule: wt-client:CLAUDE.md:49
- Rule text: **Backend is the single source of truth** — no pricing/inventory/order/payment logic here.
- Graded: Major — a preference with no behavioural effect
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** The order-quantity limit lives in the storefront, against the rule. If core changes the cap, the storefront silently clamps carts to the old 100, or lets through quantities that core then refuses with 422.

**Evidence.** ```
*/
export const MAX_PER_LINE = 100
```

**Suggested fix.** get the owner's waiver on record, or have core expose the cap on the ticket type (as a DEP item) and read it from there.

### CR-16 "Delete it and start clean" can freeze the app (ANR).

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:208
- Finder candidate: F17
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** Storage is unavailable because the Keystore daemon is slow. The app comes to the foreground, so onForeground launches retryStorage(byOperator=false) on IO, which holds restoreLock while key.passphrase() blocks for several seconds. The operator taps "Delete it and start clean". The main thread waits on restoreLock, then on loadLock and the Keystore delete, and Android shows an ANR at the door.

**Evidence.** ```
fun startClean() {
        navigator.reset()
```

**Suggested fix.** launch it on `io` the way retryStorage()/closeEvent() do, and reset the navigator only after the state became None.

### CR-17 A corrupt event database is probably still deleted automatically, which breaks the new 'never an automatic wipe' rule (RV2-F01).

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt:158
- Finder candidate: F18
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** A page of gate_event.db is corrupted (power loss, bad flash). On the next start SQLCipher raises SQLITE_CORRUPT, the default handler deletes the file and opens a fresh empty database, and SessionStore sees no session and shows the code screen. The unsynced offline admissions are gone with no StorageUnavailable screen and no start-clean confirmation.

**Evidence.** ```
return Room.databaseBuilder(context, GateDatabase::class.java, NAME)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            // The scan path is synchronous by contract — see GateDatabase.
```

**Suggested fix.** install a corruption handler that only logs and rethrows, so openOrStartClean can raise StorageUnrecoverable. Check against sqlcipher-android 4.21's SupportHelper.

### CR-18 The camera may stay dead until the app restarts, and the new tap-to-retry (LAST-F23) may not recover it.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/platform/camera/CameraPreview.kt:157
- Finder candidate: F19
- Graded: Major — a real defect on a less common path
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** On a cold start the scanner composes and the operator leaves (roster, or the code dialog closes) before CameraX finished initializing. The shared init future is cancelled. Every later getInstance() returns a cancelled future, so the new 'cancelled provider future' branch shows the no-camera hint, and each retryCamera() fails the same way.

**Evidence.** ```
)
        cont.invokeOnCancellation { cancel(false) }
    }
```

**Suggested fix.** don't cancel the provider future on cancellation (just remove the listener), or wrap it so the cancel isn't passed on. Check with CameraX's ChainingListenableFuture.

### CR-19 Both stores still read storage on the main thread when they are first built.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:112
- Finder candidate: F20
- Graded: Major — a real defect on a less common path
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** Cold start with a large queue or a slow SQLCipher open: the first screen blocks on reading every queued row (or clearing an orphan manifest) on the main thread, leading to jank or an ANR at launch.

**Evidence.** ```
init {
        ensureLoaded()
        // Storage that was unavailable at start became available (a retry): load the queue now, so it
```

**Suggested fix.** start loaded=false and do the first ensureLoaded() on the IO dispatcher too.

### CR-20 A scan can block on a manifest download, which breaks the CLAUDE.md rule "Never block a scan on the network, a manifest download, or a sync." applyAndRetype now adds, inside the same write transaction as a delta, an UPDATE across every entry of each changed ticket type (a full download already rewrote the whole table).

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateDatabase.kt:123
- Finder candidate: F21
- Rule: wt-gate:CLAUDE.md:67
- Rule text: **Never block a scan** on the network, a manifest download, or a sync.
- Graded: Major — a real defect on a less common path (concurrent)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** A poll delta renames a 5,000-ticket type, so the IO thread holds the write transaction while updating 5,000 rows. An offline admit on the main thread waits for the writer lock until it is released, delaying the green verdict.

**Evidence.** ```
@Transaction
    fun applyAndRetype(meta: ManifestMetaRow, full: Boolean, removed: List<String>, entries: List<ManifestEntryRow>, types: List<TicketTypeRow>) {
        apply(meta, full, removed, entries)
```

**Suggested fix.** keep download writes short (chunk the transactions, retype outside the delta transaction), or move the admission write off the main thread with a bounded wait.

### CR-21 A truncated key file is only treated as permanently lost when it is 12 bytes or smaller.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt:73
- Finder candidate: F22
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** A wrapped key file cut to 20 bytes fails with IllegalBlockSizeException. isLost() is false, so it rethrows and the screen shows non-permanent StorageUnavailable ('Try again — nothing has been deleted'). Start clean is offered only after three futile operator retries, not at once as RV2-F08 intends.

**Evidence.** ```
val bytes = file.readBytes()
        if (bytes.size <= IV_BYTES) throw AEADBadTagException("wrapped key truncated")
        val key = (keyStore().getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey ?: throw WrappingKeyMissing()
```

**Suggested fix.** use `bytes.size < IV_BYTES + TAG_BITS / 8` in both.

### CR-22 StorageUnavailableScreen is a new full-screen destination, against CLAUDE.md (repo root): "Five screens and one modal.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:75
- Finder candidate: F23
- Rule: wt-gate:CLAUDE.md:72
- Rule text: **Five screens and one modal.**
- Graded: Major — a preference with no behavioural effect
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** Breaks the CLAUDE.md rule "Five screens and one modal." A sixth screen ships while the exception is still unapproved.

**Evidence.** ```
// GATE_APP_SPEC §9 (owner approval pending, Q-034) — RV3-F8.
        is GateSession.StorageUnavailable -> StorageUnavailableScreen(
            state = current,
```

**Suggested fix.** get the owner's approval recorded before merge, or fold the state into an existing screen or the modal.

### CR-23 'Can't verify' and 'scan didn't complete' still sound exactly like a refusal.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/platform/feedback/ScanFeedback.kt:68
- Finder candidate: F24
- Rule: wt-gate:CLAUDE.md:59
- Rule text: Never render one as the other.
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** An operator listening rather than looking hears the refusal buzzer on a can't-verify scan and turns away a valid ticket holder.

**Evidence.** ```
fun signalProblem() {
        tone(ToneGenerator.TONE_SUP_ERROR, DENIED_TONE_MS)
        vibrate(PATTERN_PROBLEM)
```

**Suggested fix.** give problems a different tone or length (CR-73 was about exactly this), or confirm that DESIGN_SYSTEM.md really requires the same sound.

### CR-24 On the access-lost screen, the discard confirmation can appear with its red button already showing.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/access/AccessLostScreen.kt:78
- Finder candidate: F25
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** Queue unreadable, the operator taps 'Close anyway' (confirming=true), then 'Delete everything and close'. closeEvent's reload now succeeds, so it returns (LAST-F18) and the screen recomposes with queueLoaded=true and N unsynced rows. Because confirming is still true, the 'delete these N scans' warning and red 'close' button show at once, without the operator choosing that path.

**Evidence.** ```
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    val (icon, title, body) = when (reason) {
```

**Suggested fix.** use separate flags, or reset `confirming` when queueLoaded changes.

### CR-25 A close during a manifest download can leave the closed event's data in memory.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt:317
- Finder candidate: F26
- Graded: Major — a real defect on a less common path (concurrent)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** The operator closes the event while the first download is in reset(). Memory keeps eventId=E and E's overlay. A new code for the same event E then opens on this phone. download() sees eventId==E, so no reset runs, and the stale overlay marks those tickets 'used on this phone' for the new session.

**Evidence.** ```
*/
    private fun reset(newEventId: String) {
        val dao = storage.existing()?.manifest()
```

**Suggested fix.** check generation inside reset before writing memory (or take loadLock), and clear memory again when the check fails.

### CR-26 At the door, the operator can see 'SCAN NOT ACCEPTED' for ticket B while the triple 'can't verify' tone plays for ticket A, and A's Rescan button never appears.

- Location: wt-admin:src/features/events/checkin/useCheckIn.ts:107
- Finder candidate: F29
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** Scan A, which fails on the network, so A goes into failedRef. Scan B, which gets a 4xx, so rejection={token:B} and the failure panel is cleared. A comes back into the camera frame: failureTokenRef is null, so showFailure(A) and signalUnverified() run, but the panel still shows B's 'SCAN NOT ACCEPTED'. failureTokenRef is now A, so A is silently ignored from then on and the operator never gets a Rescan for A.

**Evidence.** ```
// back if it was closed.
        if (failureTokenRef.current !== token) {
          setLast(null)
```

**Suggested fix.** call showRejection(null) in this branch, as onError's transport path already does.

### CR-27 Toggling 'verified' in the organizations table approves a changed bank account that the admin has never seen.

- Location: wt-admin:src/features/admin/routes/AdminOrganizationsPage.tsx:97
- Finder candidate: F30
- Graded: Major — a real defect on a less common path
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** An organizer changes the payout account, and the row shows the 'pending' badge. The admin toggles verified off and on in the list. The PUT carries the new number and holder from the cache, core's guard passes, and approveCurrentBankDetails() releases held payouts to an account no admin has looked at.

**Evidence.** ```
// OFF-CR-02-admin (BC-006): the bank details listed for this organization go with the verification.
                        verify.mutate({ id: o.id, verified, reviewedBankAccountNumber: o.bankAccountNumber, reviewedBankAccountHolder: o.bankAccountHolder })
                      }
```

**Suggested fix.** send reviewed details only from the screen that shows them (the bankApproval banner). Otherwise show the account next to the switch, or send them to the detail review when `bankDetailsPendingApproval` is set.

### CR-28 A time the organizer typed but that doesn't parse (e.g.

- Location: wt-admin:src/components/ui/date-time-field.tsx:192
- Finder candidate: F31
- Graded: Major — a real defect on a less common path (error)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** Type '25:00' in the time box, then pick 20.02.2027 in the calendar. The emitted value is 2027-02-20T10:00 (defaultTime), and the form saves 10:00 without an error.

**Evidence.** ```
// OFF-CR-26: the time in the box, else the one remembered when the date was emptied, else the default.
    const time = withTime ? (parseTimeText(timeText) ?? (rememberedTime.current || defaultTime)) : ''
    rememberedTime.current = ''
```

**Suggested fix.** in pickDate, if timeText is non-empty and doesn't parse, keep it and emit invalidValue instead of falling back.

### CR-29 The event-type select can show a category the event doesn't have.

- Location: wt-admin:src/features/events/setup/SetupSections.tsx:234
- Finder candidate: F32
- Graded: Major — a real defect on a less common path
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** An event whose saved type has selectable:false opens General setup. The select shows the first catalogue type (e.g. 'Live concert') while the form value is still the saved id, so the organizer sees a wrong category and may 'fix' it to something else.

**Evidence.** ```
<Select disabled={!canEdit} {...register('eventTypeId')}>
              <option value="" disabled={Boolean(event.eventType?.id)}>
                {t('general.uncategorized')}
```

**Suggested fix.** always render the saved type as an option (disabled when it is not selectable), or keep the empty option enabled when the saved id is not in typeOptions.

### CR-30 For some organizations, verification can never succeed, and the admin is told every time that the bank details 'changed — reload and review again'.

- Location: wt-admin:src/features/admin/usePlatformCuration.ts:36
- Finder candidate: F33
- Graded: Major — a real defect on a less common path (empty)
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** An organization has bankAccountNumber set and bankAccountHolder null. The admin approves: 409, invalidate, reload, the same data comes back, approve again: 409 again, each time with 'The organization changed its bank account while you were reviewing it'.

**Evidence.** ```
return useMutation({
    // OFF-CR-02-admin: a 409 means the details changed since they were loaded — its own copy, then a reload below.
    meta: { problemContext: 'verifyOrganization' },
```

**Suggested fix.** record a DEP so core treats a missing holder as matching a missing reviewed holder (or returns a distinct code), and give that case its own copy.

### CR-31 The order drawer or page can miss a credit note that is still being issued.

- Location: wt-admin:src/features/events/api/useOrders.ts:147
- Finder candidate: F35
- Graded: Major — a real defect on a less common path
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** A second partial refund is made from another tab or device, and this drawer is opened 1 s later. The order is PARTIALLY_REFUNDED with 1 credit note (the second is not issued yet). No polling happens, and the second credit note appears only after a manual reload.

**Evidence.** ```
queryKey: ['orders', 'detail', orderId ?? ''],
    enabled: Boolean(orderId),
    refetchInterval: (q) => {
```

**Suggested fix.** base the expectation on data from core (refund count, or refundedMinor compared with the credit notes' totals), not on what this view happened to observe.

### CR-32 This breaks the CLAUDE.md rule "No hand-written API types" (passlify-admin-ui/CLAUDE.md, Rules).

- Location: wt-admin:src/features/admin/usePlatformCuration.ts:21
- Finder candidate: F37
- Rule: wt-admin:CLAUDE.md:49
- Rule text: No hand-written API types.
- Graded: Major — a preference with no behavioural effect
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** CLAUDE.md rule broken: 'No hand-written API types.' If core renames or retypes a reviewed* field, the hand-written interface keeps compiling against the old shape.

**Evidence.** ```
export interface VerifyOrganizationVars {
  id: string
```

**Suggested fix.** derive it as `{ id: string } & components['schemas']['SetVerifiedRequest']`.

### CR-33 This breaks the CLAUDE.md rule "Backend is the single source of truth — no business logic (pricing/inventory/state) here".

- Location: wt-admin:src/features/events/orders/OrderDetailParts.tsx:424
- Finder candidate: F38
- Rule: wt-admin:CLAUDE.md:45
- Rule text: **Backend is the single source of truth** — no business logic (pricing/inventory/state) here.
- Graded: Major — a preference with no behavioural effect
- Waived: Cune (izvršio Claude po izričitom nalogu vlasnika, 2026-12-23), 2026-12-23: Direktiva vlasnika: svaki nalaz se ispravlja na istoj grani posle ovog pregleda, osim onih koji su u sukobu sa odlukom vlasnika (ti se odbijaju uz obrazloženje). Svaka ispravka i svako odbijanje beleži se u specs/002-review-followup i prolazi inkrementalni Wiser pregled (review-followup.md), koji mora biti PASS pre PR-a.

**What goes wrong.** CLAUDE.md rule broken: refund and fee-cap rules are recomputed in the UI. If core changes the fee rule, the hint and the amount validation disagree with what the server enforces.

**Evidence.** ```
// RV2-F29: a parked payment is always refunded in full by core — no fee is kept and there is no cap to state.
  const keptFeeMinor = parked.required || order.eventStatus === 'CANCELLED' ? 0 : (order.fees?.buyerFeeMinor ?? 0)
  const refundableMinor = (order.totalMinor ?? 0) - keptFeeMinor
```

**Suggested fix.** take the refundable amount from core (DEP-037) and show it, instead of extending the local formula.

### CR-34 A Javadoc is attached to the wrong method.

- Location: wt-core:src/main/java/com/passlify/core/ticket/TicketTypeRepository.java:130
- Finder candidate: F9
- Graded: Minor — readability with no behavioural effect

**What goes wrong.** The generated docs and IDE hover show no documentation for lockAll; the stray comment is dead.

**Evidence.** ```
/** RV4-F1: {@link #lockRows} for any collection (no-op when empty). */
    /** OFF-CR-06: of the given ids, those that are ticket types of the event (unlocked read). */
```

**Suggested fix.** move the RV4-F1 Javadoc onto lockAll.

### CR-35 The roster recount does disk reads on the CPU thread pool.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt:82
- Finder candidate: F27
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** Rapid scans on a large manifest start several overlapping full-table reads on Default threads. Cancelling does not stop them, so they starve other Default work such as Compose and Flow operators.

**Evidence.** ```
@VisibleForTesting
    internal var background: CoroutineDispatcher = Dispatchers.Default
```

**Suggested fix.** default `background` to Dispatchers.IO, or split the read (IO) from Roster.build (Default).

### CR-36 Two KDoc blocks sit back to back above unreadCount().

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/close/CloseEventDialog.kt:155
- Finder candidate: F28
- Graded: Minor — readability with no behavioural effect

**What goes wrong.** Documentation only: the IDE and Dokka attach the wrong comment, and unreadWarning() has none.

**Evidence.** ```
/** "This deletes everything … including at least N scans …" — the count is the last one remembered. */
/** The count the close-anyway warning names: at least what is remembered on disk and what memory holds. */
```

**Suggested fix.** move it above unreadWarning() or delete it.

### CR-37 The 'bank account awaiting approval' explanation depends on matching core's English human-readable text.

- Location: wt-admin:src/lib/problemCopy.ts:22
- Finder candidate: F34
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** Core changes the detail to 'Bank details pending review'. A publish attempt shows 'Add the organization's bank account' with a link to the bank form, although the account exists and only needs approval.

**Evidence.** ```
function copyKey(error: Pick<ApiError, 'code' | 'detail'>, context?: string): string | null {
  if (!error.code) return null
  if (context && i18n.exists(`problemsIn.${context}.${error.code}.title`)) return `problemsIn.${context}.${error.code}`
```

**Suggested fix.** record a DEP for a distinct code or param from core. Until then, keep the regex in one shared helper with a test pinned to core's message.

### CR-38 The 'image from another site is blocked' hint can appear for images the CSP actually allows.

- Location: wt-admin:src/features/events/setup/programme/ProgrammeCard.tsx:308
- Finder candidate: F36
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** A lineup image URL of 'data:image/png;base64,...' gives origin 'null', which differs from both the site and API origins, so the external-image hint is shown although the image renders.

**Evidence.** ```
const origin = new URL(url, window.location.href).origin
    // RV2-F36: a relative or empty API base (same-origin proxy) resolves against this page.
    return origin !== window.location.origin && origin !== new URL(env.apiBaseUrl || '/', window.location.href).origin
```

**Suggested fix.** treat data: and blob: schemes as allowed before comparing origins.

## Reviewed

| Repository | Remote | Path | Branch | Base | Head | Fingerprint |
|---|---|---|---|---|---|---|
| wt-core | https://github.com/cune7/passlify-core-service.git | . | fix/review-baseline-core | 3948e24b4ff25c78457a55aaa8464a05a6daac23 | 7796f74099c77929c711ed7e278b3cac78479a4f | sha256:e5dca5e46e807f551c685d4414da2d497b4bd21e7ae7735769a8f17bd5075bff |
| wt-client | https://github.com/cune7/passlify-client-ui.git | ../wt-client | fix/review-baseline-client | 42fc4eb2bcaa390450d73f611a6b0293bae67a46 | 4510800c940428d7dbbf1fdf119b0482a63fc22d | sha256:e3dfe23390c951ee85b9986a374d5807634ffdaf258498129253302cbdbdb760 |
| wt-gate | https://github.com/cune7/passlify-gate-app.git | ../wt-gate | fix/review-baseline-gate | 8fc5779711ab21492bd44b3c40e52bbb636656e0 | 5994f156c4bc4625d918819f4f656af250179b89 | sha256:686f8b03be45bd49f45ada7f0f32d4ef0ca8cc18b61be0b14b99272014f4259f |
| wt-admin | https://github.com/cune7/passlify-admin-ui.git | ../wt-admin | fix/review-baseline-admin | 8982f7f035dcffa26b260c48aca5e1d18704ec57 | 10927cc63074018aa9e04dce3fe062a6b7369f73 | sha256:25ec119d5a2c25b25afb17be8080f305331c44fb1dca983ff57a25f9a6b4b07e |

- Excluded: none
- Reviewer: opus requested, claude-opus-5-5 ran; effort xhigh
- Finder candidates: 38
- Dropped candidates: none

### Reviewed paths

| Repository | Path | Blob |
|---|---|---|
| wt-core | CLAUDE.md | 579c36aea65a9aa10363b2377b8827efce597ef8 |
| wt-core | deploy/.env.production.example | 5aa15dd9b5dc336072deb7572cff34548655478a |
| wt-core | deploy/docker-compose.yml | 731d9ae588d244aa00ffb2d203b2105d65d88a79 |
| wt-core | specs/001-review-baseline-core/analyze.md | 2b1807e0c492a504111c9d95d9e0307028524096 |
| wt-core | specs/001-review-baseline-core/checklists/requirements.md | b88f8c962ed63ac9751170df7951537ea2f88331 |
| wt-core | specs/001-review-baseline-core/plan.md | b59f51f0075e5e291c50d789fe581ae76c920526 |
| wt-core | specs/001-review-baseline-core/spec.md | 778b36ccb5d1333504a2fb0f23f96118a483b33b |
| wt-core | specs/001-review-baseline-core/tasks.md | 731249df1b4e509105a304d5d0b4be5e0b32ed5c |
| wt-core | src/main/java/com/passlify/core/access/BuyerAccessConfig.java | 5b3bbdb75e237f1db83278c70f0227897c00233b |
| wt-core | src/main/java/com/passlify/core/boxoffice/BoxOfficeService.java | a0aa6933c74e16adb224b4f4010f14f4dac4ef42 |
| wt-core | src/main/java/com/passlify/core/common/error/GlobalExceptionHandler.java | 45b7e24017e98e515adde40a9366a5bf80d479ae |
| wt-core | src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java | 95a91414a4a085e8d900545cb7de175f64983bdf |
| wt-core | src/main/java/com/passlify/core/config/SecurityConfig.java | f40a95ed44583367e25fa524ecc2ed38d90002e9 |
| wt-core | src/main/java/com/passlify/core/event/EventPublicationReadinessValidator.java | cf5d01d81138d76db44c31ee635c36782b30d080 |
| wt-core | src/main/java/com/passlify/core/event/EventValidator.java | 67c818347868b0b0b83e6e60d9abc12ad70daa99 |
| wt-core | src/main/java/com/passlify/core/event/PublicEventController.java | 6b8c6b1dc616daec283bcda53a9c8045c9dfbeb0 |
| wt-core | src/main/java/com/passlify/core/event/dto/PublicTicketTypeDto.java | be4b544b23ea048ce74ab27110a3de7a767c1f46 |
| wt-core | src/main/java/com/passlify/core/invoicing/FiscalDocumentListener.java | c6416c0fe9c6d9030d52d6244ee488ca05f9b04d |
| wt-core | src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java | c8db1bdbd2a0dde440302cc14655c93d784100af |
| wt-core | src/main/java/com/passlify/core/invoicing/FiscalDocumentRequested.java | 154810c0b0d099467d31d91c18d89eb83eed63ca |
| wt-core | src/main/java/com/passlify/core/order/BankTransferValidator.java | 26fb9a7dc946b33064c90b0a599d283bc2ee33bb |
| wt-core | src/main/java/com/passlify/core/order/CheckoutService.java | 4ed651c53ad108714375a9081296efb118830d1d |
| wt-core | src/main/java/com/passlify/core/order/CheckoutValidator.java | 4f86cf616c630e49ae4c1453622196bfc00c781e |
| wt-core | src/main/java/com/passlify/core/order/Order.java | d7a6d6b5382de10672c338811fb2fb06f80173c4 |
| wt-core | src/main/java/com/passlify/core/order/OrderAmendValidator.java | ff092e4699b3ff47d8d979e3d0b465376aeb536e |
| wt-core | src/main/java/com/passlify/core/order/OrderBuyerAmendService.java | 660d35830ec605296f5dff887734cd595308aa34 |
| wt-core | src/main/java/com/passlify/core/order/OrderController.java | c1ec2fc27877bdf90b9bf2f2e2d4b0efb4f24d16 |
| wt-core | src/main/java/com/passlify/core/order/ReservationExpiryService.java | 2deb6ed62d50bf4b1567ec146145a021e1e2dd02 |
| wt-core | src/main/java/com/passlify/core/order/dto/OrderActivityResponse.java | c334eb2fe5acff1657e14322e0d836a7a0fc6e97 |
| wt-core | src/main/java/com/passlify/core/order/dto/UpdateOrderBuyerRequest.java | 113178571814a8cc94ed17cede76c363316e781a |
| wt-core | src/main/java/com/passlify/core/organization/Organization.java | f57c312312c165d86f14d6441367f4051c452ec9 |
| wt-core | src/main/java/com/passlify/core/organization/OrganizationController.java | 9367212df89eeb3dea6b3d288b763cedbf790047 |
| wt-core | src/main/java/com/passlify/core/organization/OrganizationRepository.java | 8bfb7e270e5afb99864892adf7692228b990691e |
| wt-core | src/main/java/com/passlify/core/organization/OrganizationService.java | ebc46411ba7a4b96c99849e8816206059881d502 |
| wt-core | src/main/java/com/passlify/core/organization/OrganizationValidator.java | c239d8e1c4ae6ed9012243a4bce59432c9f500e0 |
| wt-core | src/main/java/com/passlify/core/organization/dto/SetVerifiedRequest.java | 3f8c00ac6bdb22cfdbcf455de082dce8f69c95fd |
| wt-core | src/main/java/com/passlify/core/payment/PaymentRepository.java | 105262f09b0a551b213f0354df85e4a1f93da249 |
| wt-core | src/main/java/com/passlify/core/payment/PaymentService.java | 3f3a39b2faac3b7f823fc0e38bb33dbfc10559ca |
| wt-core | src/main/java/com/passlify/core/payment/PaymentValidator.java | 1886e1595bf0aebf0d9298bfe54c81e792ed4a4e |
| wt-core | src/main/java/com/passlify/core/payment/gateway/PaymentGateway.java | 0eb392b222eb5e175776a3d18756c55b87acab11 |
| wt-core | src/main/java/com/passlify/core/payment/gateway/RaiffeisenNotifyController.java | 62a6a8645f0a9af380edc5c0313751a20725ce84 |
| wt-core | src/main/java/com/passlify/core/payment/gateway/RaiffeisenPaymentGateway.java | 0cfae7c09cd32b3f15dd09c54ec9e6cc79054e93 |
| wt-core | src/main/java/com/passlify/core/payment/gateway/RaiffeisenRedirectController.java | b72ef1c38a413606387ded83343c79de7c112ffb |
| wt-core | src/main/java/com/passlify/core/privacy/AccountDataService.java | 9d84554500fd062a478d2c83a1cb21910c0a074d |
| wt-core | src/main/java/com/passlify/core/registration/RegistrationGrantService.java | 81e310775fab54a61ea7dfcfe3f92fad92f5b605 |
| wt-core | src/main/java/com/passlify/core/registration/RegistrationRequestRepository.java | 7c1bc32abcad98f33a7a6ad7e896ef78409a8553 |
| wt-core | src/main/java/com/passlify/core/registration/RegistrationRequestService.java | 0fc2752304b179eca73206640d9ee27c67dff443 |
| wt-core | src/main/java/com/passlify/core/ticket/TicketType.java | 7f90cc24398cac24b5019ec76e6794e4ddcc04f2 |
| wt-core | src/main/java/com/passlify/core/ticket/TicketTypeRepository.java | 4b35ef4920fd0d0063e09f4e6a4bd4fa5867f6c1 |
| wt-core | src/main/java/com/passlify/core/ticket/TicketTypeService.java | a497984d6bee34a8844233772b04826c57befecb |
| wt-core | src/main/java/com/passlify/core/ticket/TicketTypeValidator.java | 19e7dff362cf54c0db45135c8034257aae120344 |
| wt-core | src/main/java/com/passlify/core/waitlist/WaitlistEntryRepository.java | b8b3023c92462b7d7843a8555290cdcba2884037 |
| wt-core | src/main/java/com/passlify/core/waitlist/WaitlistService.java | ffd5bf63c0fd2b30310d63de2ad9450071af1ed3 |
| wt-core | src/main/resources/application.yml | 8f7c9ec2455db51d069b04a4ef216f52d6e965c8 |
| wt-core | src/main/resources/db/migration/V91__organization_approved_bank_details.sql | 721c909e294375d5abaa1e06a262d4c577e0e3e7 |
| wt-core | src/main/resources/db/migration/V92__approval_tickets_sold_quantity_backfill.sql | 1e0ba2d3108b0995600f7621ee55a941104b53c7 |
| wt-core | src/main/resources/db/migration/V93__restore_lapsed_approval_grants.sql | ceb8fbcc951aa5198ebd091a2167af9aaae7f8ba |
| wt-core | src/main/resources/db/migration/V94__registration_request_converted_order_index.sql | 8f2518d4071ebea4f0596df683fc37f44e399233 |
| wt-core | src/main/resources/db/migration/V95__fiscal_document_request.sql | 055be116324c67a519329b4ee2790371cdaa05d9 |
| wt-core | src/main/resources/db/migration/V96__ticket_type_per_order_platform_max.sql | 1c41e0a556a954fb8373ac0e2fba0fb320d00495 |
| wt-core | src/main/resources/db/migration/V97__fiscal_document_request_sequence.sql | 836737cd68e0a4d00ef4e3df570c9e71a035f905 |
| wt-core | src/main/resources/db/migration/V98__orders_approval_request.sql | c86a8debc5a6457f24367b04a4bd5ed723fde490 |
| wt-core | src/test/java/com/passlify/core/boxoffice/BoxOfficeIntegrationTest.java | 46a635b764af149f42fbdc54a87235f4d7f1042f |
| wt-core | src/test/java/com/passlify/core/common/ratelimit/RateLimitIntegrationTest.java | 55eeda5028cf59b332a7f5b0d48ad201011cf296 |
| wt-core | src/test/java/com/passlify/core/config/SchedulingPoolIntegrationTest.java | d54e43f9f01d4eef8b8e7b6b8c52a375d5cb4208 |
| wt-core | src/test/java/com/passlify/core/dashboard/AdminAnalyticsIntegrationTest.java | 12702a203a18824d05a47d9f04e0ebe7a3561663 |
| wt-core | src/test/java/com/passlify/core/fees/BuyerFeesIntegrationTest.java | 52613d9f353869424cc2f8672975946eb1b7ba6e |
| wt-core | src/test/java/com/passlify/core/guest/GuestEntryIntegrationTest.java | 4df5e653c6669d5276aae46a3e485be7102f5be3 |
| wt-core | src/test/java/com/passlify/core/invoicing/DocumentIssuanceIntegrationTest.java | 96f3dda086275719086b83ed80fe923b84329a22 |
| wt-core | src/test/java/com/passlify/core/invoicing/FiscalDocumentQueueIntegrationTest.java | 30f94a3b3d602b40a55d58b88e9989f69523bd47 |
| wt-core | src/test/java/com/passlify/core/notification/InAppNotificationIntegrationTest.java | ed5e3dca1e20d34b4246631efdb4a5ad12301ea0 |
| wt-core | src/test/java/com/passlify/core/order/AmendHoldIntegrationTest.java | abc3c3631892acfec2331579094054680ae54e07 |
| wt-core | src/test/java/com/passlify/core/order/BankTransferValidatorIntegrationTest.java | 05cb9e11b31641d008b002b575a0f232d6c21d5d |
| wt-core | src/test/java/com/passlify/core/order/CheckoutHoldCapsIntegrationTest.java | 3db6f7a4d6e021e93b64cf5beed8be83d81bd54f |
| wt-core | src/test/java/com/passlify/core/order/CheckoutLimitsIntegrationTest.java | f7358ec851b4b0a5da4bbc4eebda455720020095 |
| wt-core | src/test/java/com/passlify/core/order/CheckoutLockScopeIntegrationTest.java | 2400e4eaeedff6985cf46e07d61fd7595e86e90c |
| wt-core | src/test/java/com/passlify/core/order/CheckoutWaitingRoomBypassTest.java | ff5621f781b6c69f5f7afe6ba66883886772934b |
| wt-core | src/test/java/com/passlify/core/order/OrderBuyerViewIntegrationTest.java | d5af5c617cda60a61aa60fea8ac0d89f705cf640 |
| wt-core | src/test/java/com/passlify/core/organization/BankDetailsChangeIntegrationTest.java | 6307cbdf5de5f4291acacd7f3bd995fc9fc64a51 |
| wt-core | src/test/java/com/passlify/core/payment/BestEffortInvoicingIntegrationTest.java | f772049ee02055ca528b3a18b0b4dd9a5d415220 |
| wt-core | src/test/java/com/passlify/core/payment/ManualPaymentIntegrationTest.java | c8b90e67962d0894796a6fce7085dbf7b9b518e3 |
| wt-core | src/test/java/com/passlify/core/payment/PaymentConcurrencyIntegrationTest.java | d5f0408afa170bb859b36fa1cc27dc5699a26a42 |
| wt-core | src/test/java/com/passlify/core/payment/PaymentIntegrityIntegrationTest.java | c2691279bf8d601524d8ce51e8899c92f5aee827 |
| wt-core | src/test/java/com/passlify/core/payment/PaymentReturnUrlIntegrationTest.java | b705829f12ed3c858343cc99c3cd1102befc6ae0 |
| wt-core | src/test/java/com/passlify/core/payment/PaymentValidatorTest.java | 6224f651634bbb6d0b54d6c98e61847941c28138 |
| wt-core | src/test/java/com/passlify/core/payment/gateway/RaiffeisenNotifyIntegrationTest.java | 79362c82f8c6ded35cffed21092058caa5c4fd4a |
| wt-core | src/test/java/com/passlify/core/promo/PromoCodeRulesIntegrationTest.java | ca760ed26c32ab1e046bc499354997d4ebbe6a5e |
| wt-core | src/test/java/com/passlify/core/registration/ApprovalDataFixMigrationsIntegrationTest.java | b1cb09af87d9e7439d17fce5f6295929bc037d97 |
| wt-core | src/test/java/com/passlify/core/registration/RegistrationApprovalIntegrationTest.java | 2404505e4d55c9807b148ab2480503775743ae12 |
| wt-core | src/test/java/com/passlify/core/support/AbstractIntegrationTest.java | b806721a3680512902ff488b7566bf8d06ad94a6 |
| wt-core | src/test/java/com/passlify/core/support/EventFixtures.java | 43f5e3699895e139cd3b1306c448ddd8336ee8be |
| wt-core | src/test/java/com/passlify/core/support/FiscalDocuments.java | f0ed549e2ebd447ce8280f432466242091a3f955 |
| wt-core | src/test/java/com/passlify/core/ticket/TicketTypeLifecycleIntegrationTest.java | eb5a9aedf5252d282a0453538834773832d66bb6 |
| wt-core | src/test/java/com/passlify/core/waitlist/WaitlistIntegrationTest.java | a15df7d8376cbd16069c12b7d99fbec45aa0fbfc |
| wt-client | specs/001-review-baseline-client/analyze.md | 0ea3ad911b677b4a0fa7f8c0ad7894a3b2356dcc |
| wt-client | specs/001-review-baseline-client/checklists/requirements.md | ad75ebfe2c74658e55de4aa36eacf96966f76c83 |
| wt-client | specs/001-review-baseline-client/plan.md | 7af939606a3033ff5bdcfa4fed61c14c555db5a5 |
| wt-client | specs/001-review-baseline-client/spec.md | ba1106eaf25ac48ac190c76b7eb2eae0ecc44f62 |
| wt-client | specs/001-review-baseline-client/tasks.md | 880cd5ef58175db5fba53cc60ec08a47fdd25937 |
| wt-client | src/api/bff.test.ts | 85f401a8f20054409b06ca35c59f1d8319637ee0 |
| wt-client | src/api/bff.ts | 0fd0cf62718a5cb488aa4a3f5430d16e8e7dacac |
| wt-client | src/api/client.ssr.test.ts | 2d12b876486fdc600d6de11a8d99cad127bf580f |
| wt-client | src/api/client.ts | debfb6c9d6fd4fddda8d29993d473e37cc76f280 |
| wt-client | src/api/internal-headers.ts | 4f056eb35e68d23288897bf5baec13aac9878b23 |
| wt-client | src/api/schema.d.ts | 68c491a9e74321da990719242061403ef4e63268 |
| wt-client | src/api/ssr-context.ts | 9b35700f9662854d683f32a626b8a683ba8a387e |
| wt-client | src/app/[locale]/(home)/page.tsx | f1c7e2d6fa06a3596160e5601de8c006f7fb60c5 |
| wt-client | src/app/[locale]/checkout/page.test.tsx | 44e3213b7c6ab5f219eb8eb838b9274d9f071b6f |
| wt-client | src/app/[locale]/checkout/page.tsx | b957850874fbfa5ecec38a0a8108fd5c84817e5a |
| wt-client | src/app/[locale]/events/[slug]/page.test.tsx | 310363d2ecea8301f26d7fd2fc1cfebd5cacf201 |
| wt-client | src/app/[locale]/events/[slug]/page.tsx | de3d9d66099638c3cbe236651a48ed69c4ab77c7 |
| wt-client | src/app/[locale]/gate/[code]/page.tsx | 2592a9ae07acf41e33d4c8b3d4aa9e038870922b |
| wt-client | src/app/api/bff/[...path]/route.test.ts | bd751d8694211d1b905c971927c5af00fd32339b |
| wt-client | src/app/api/bff/[...path]/route.ts | 731828553de1625d650664614ad91695da2a9494 |
| wt-client | src/app/sitemap.test.ts | 52c0ae2a13e70296f9b5b1abbd18d83c1bc150c7 |
| wt-client | src/app/sitemap.ts | 177e85550749b5c7f395fcdfb8cf210d4a7495a6 |
| wt-client | src/components/layout/locale-switcher.test.tsx | fb00dee97aefdf31b4b8cac6e68eb00404cceb13 |
| wt-client | src/components/layout/locale-switcher.tsx | 1a722d642565aa8b7aab14a6842ad168eb618b7e |
| wt-client | src/components/ui/busy-retry.tsx | c6faaec601408e7cac68884313dde225fcddaed6 |
| wt-client | src/components/ui/retry-soon.test.tsx | ced8efb1b1f93eb90cd2390516e3ff6e1e836210 |
| wt-client | src/components/ui/retry-soon.tsx | b6f03eb173ca8aceab41ade3285e8fee9eeab20d |
| wt-client | src/features/account/api.test.ts | 8de106cb43ef94073a2e67e6cc8fd086d9e6a909 |
| wt-client | src/features/account/api.ts | f2c1e2bfec1356b4ecf7be7df11ba62e26098df5 |
| wt-client | src/features/checkout/amend.test.ts | bde551dc3b5e1c08f7602434968c715d51f398c3 |
| wt-client | src/features/checkout/amend.ts | d131e38a7abc86afb0dfbc10243eada746d738f6 |
| wt-client | src/features/checkout/checkout-form.final.test.tsx | 528c5277b50720a2e745549f48e5c8877bcc4f28 |
| wt-client | src/features/checkout/checkout-form.review.test.tsx | 79fb35db80adb77ada10ca32ab8827186505f9d8 |
| wt-client | src/features/checkout/checkout-form.test.tsx | f0e0fb71fa2adcf2d43bf8135661965c98dfa059 |
| wt-client | src/features/checkout/checkout-form.tsx | 8127b598c1b624354702ab355b111cc4fa018d7f |
| wt-client | src/features/checkout/custom-field.limits.test.tsx | cb3e0d55b3d43cd7737f320862e4b9fada6e3ea8 |
| wt-client | src/features/checkout/custom-field.tsx | 9aa18ac2850d7e419d959a3c3a67eca2ae576554 |
| wt-client | src/features/checkout/limits.ts | 68d668fac3bea474125cf365f8eb8d6a2f83aa51 |
| wt-client | src/features/checkout/lines.test.ts | 2ba8e98386e67500ff2c8c1ede2527fcef4c52eb |
| wt-client | src/features/checkout/lines.ts | 53b14cb5e66025d30ca7c9543d37db58436c1487 |
| wt-client | src/features/checkout/resume-server.test.ts | b7ec0ea935d914ece7808df7f5026b7ea5f59e52 |
| wt-client | src/features/checkout/resume-server.ts | 46b2533d9125eea0a59db784f96c881a95132f4c |
| wt-client | src/features/checkout/resume.test.ts | 8a57d0d065db4206bb191a845ea9c9a01ee3550e |
| wt-client | src/features/checkout/resume.ts | 76885b4be47f81bea8b5ee4744f2298d4b252b7d |
| wt-client | src/features/checkout/retry-notice.tsx | b9ec5c6cc0da87d3f44a8a48d5d249f5384c11af |
| wt-client | src/features/checkout/ticket-selector.test.tsx | a983938877b3f710f9a95b210b5c37a2082dd7fe |
| wt-client | src/features/checkout/ticket-selector.tsx | 96fb17bf4bed8bb2c382af2e1d7d6ca12eabcf5f |
| wt-client | src/features/checkout/ticket-selector.waitlist.test.tsx | 0aecea027b918a18c2c3a6ccf44158af218614b9 |
| wt-client | src/features/discovery/query.test.ts | 5c9c97bf563b587135581aa7b9be3808fb8dd05c |
| wt-client | src/features/discovery/query.ts | 327812f29c46f2eb89c152ab14376f6e175af209 |
| wt-client | src/features/discovery/search-bar.test.tsx | 37232d49737d966a06bf76b5ce552adce470cd35 |
| wt-client | src/features/discovery/search-bar.tsx | be03002b6eebed2893569b2b1f4ffab9d1cff4d9 |
| wt-client | src/features/event/api.test.ts | 39d1514116abca272f8e500c51376c65ea49d2cf |
| wt-client | src/features/event/api.ts | c8345ad5c722b2bb068112302597d7df77c197c8 |
| wt-client | src/features/event/event-busy.tsx | 664abe1cc3cc4edb1a3cea57b70d4eb828e062af |
| wt-client | src/features/event/price.ts | 452e06d6f59aa9dff44e57b99ca25cb2257a6429 |
| wt-client | src/features/event/request-read.test.ts | 4ce8dbdb5de7a6c2efb6c62fc17bea42438c383b |
| wt-client | src/features/event/use-live-tickets.test.tsx | a63ba8591825d1eccfa88ba41532805204f3f863 |
| wt-client | src/features/event/use-live-tickets.ts | 995b2d51fed6345b16fce4fc4437d86c91185315 |
| wt-client | src/features/gate/code.test.ts | 90300f98d3c69195a42dd4fef89578ba2a0720a5 |
| wt-client | src/features/gate/code.ts | 9ff283699c2b81bac42ca270d9b5e36ad72e6965 |
| wt-client | src/features/guest/guest-signup-dialog.test.tsx | 42ce7b8265f7ef9e3101220645e26f8e24084e2d |
| wt-client | src/features/guest/guest-signup-dialog.tsx | 34c703237ef937b397b174367b2c1235f28abf1d |
| wt-client | src/features/marketing/hero.tsx | fa5c7f31c7d8c97833f12c03c7723909d1ab688d |
| wt-client | src/features/order/bank-transfer-instructions.test.tsx | f7d92a407dc8c872b2c39d589077b35e46178f76 |
| wt-client | src/features/order/bank-transfer-instructions.tsx | bfc44561da9b170d7b2b225fb39e80e358791b77 |
| wt-client | src/features/order/open-orders.test.tsx | 0d6b99329a68e955314c85a97e3c5fb62f93c7b6 |
| wt-client | src/features/order/open-orders.ts | 2ae064661ce4af453e87e21ffe7a1f6de088c883 |
| wt-client | src/features/order/order-confirmation.test.tsx | c9d97fdab6c3bdaf3668fff449329afad19b1a19 |
| wt-client | src/features/order/order-confirmation.tsx | 36b41978d8b608b9e2765ac2cadca8ae0ad88d74 |
| wt-client | src/features/registration/request-to-attend.test.tsx | 9c5b07826eb724139b414e45fcdd0a273c915be4 |
| wt-client | src/features/registration/request-to-attend.tsx | 8ae0b626dce8f39b54670bc0c16d93b348881731 |
| wt-client | src/features/tickets/transfer-dialog.test.tsx | 0a60bb45af9d002d3c5a5759c879b65194a781ac |
| wt-client | src/features/tickets/transfer-dialog.tsx | 2b6c75b54c2519e9d2b0724d687814e3d8b45f12 |
| wt-client | src/features/waiting-room/edge.test.ts | bcca0eff5bd57f99f4bcc23f2639db7cced83324 |
| wt-client | src/features/waiting-room/edge.ts | 1eb3ddc740bc1e7504d9cd107470518420f99d59 |
| wt-client | src/features/waiting-room/held.test.ts | 87d214607b967549c02f1dc3a794130febde8b74 |
| wt-client | src/features/waiting-room/held.ts | 4834186e652239fda78ab9d62981b2c265dcfa7f |
| wt-client | src/features/waiting-room/page-html.test.ts | 67461ba0d7b4139ef31d92849cb5ddd45f82263f |
| wt-client | src/features/waiting-room/page-html.ts | 162479039b3a456fff318b0b86d84d5f536a95fa |
| wt-client | src/features/waiting-room/pass-expiry.test.ts | 9e19022815052dbc0266e56bdd682e463edca83e |
| wt-client | src/features/waiting-room/pass-expiry.ts | 98731d3bb381ae954de17d4a64213755303c6193 |
| wt-client | src/i18n/messages/en.json | b707d23251f6dbf5983fa0b66c97d454e517e9f3 |
| wt-client | src/i18n/messages/sr.json | 64e664f1574202a4b3c8239d88dd2a6bd5b664bf |
| wt-client | src/lib/calendar.test.ts | 8afeb211d640688b91b8ca5a620803fc9d52bf6a |
| wt-client | src/lib/calendar.ts | 26fa29d1d8f5f1772e21a025e857dee022805569 |
| wt-client | src/lib/dates.test.ts | 969891dda912618fbec00d669495aa3abcb0f7bd |
| wt-client | src/lib/dates.ts | 90307f3416625e9a5e55c918d2acd274e5133506 |
| wt-client | src/lib/href.test.ts | f9a9a800112401da026c3384eb695a1f4822d263 |
| wt-client | src/lib/href.ts | 575d14f23458d11a196f83f7e0755c52c5370c2a |
| wt-client | src/lib/lru.test.ts | 44b4d7470e93f9f144f9a5c6c2d8142902569524 |
| wt-client | src/lib/lru.ts | 4e550c5ec5f8ee2e59a805c811a85e2a6df39686 |
| wt-client | src/lib/render-id.ts | 68a99c479b1dd915a62f730a752079659c7ed107 |
| wt-client | src/lib/sentry-scrub.test.ts | 1665689ff4bb083ac1b57e5f7508fb9e46e0a61f |
| wt-client | src/lib/sentry-scrub.ts | 9929099a5324b8797682c2c080dd968b6cfd5c8a |
| wt-client | src/proxy.test.ts | 6cbb5d752ee4512f2423f630e6d443c998e0eb8b |
| wt-gate | .github/workflows/ci.yml | 33d9ac981e3a5b186ce6e413e714dcb060000cbe |
| wt-gate | README.md | 206ff121877db6d77535b7eb609d6ac610df62c3 |
| wt-gate | api/build.gradle.kts | aeaf7f081e3842a940c305f8dcd6cb963af6c1ce |
| wt-gate | api/src/main/kotlin/com/passlify/gate/api/ApiPinning.kt | 34ca79449f4ca625c3817d91798125ddf7f3ab6a |
| wt-gate | api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt | c2e1288f304ee26d795e81d6635fa4b5e911f248 |
| wt-gate | api/src/main/kotlin/com/passlify/gate/api/GateMappers.kt | a00f5f6e12a73a361bf2b9943b4507526eaf606d |
| wt-gate | api/src/main/kotlin/com/passlify/gate/api/ScanMapper.kt | 298bbe6e9c88e569429493526b703f0e101983c9 |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/ApiPinningTest.kt | 45ab447578a09cbb3411b510fcb5bfaad37e39d7 |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/GateApiClientTest.kt | 369709dace05aa57cbc0ded8c3b790b0e60f5cb2 |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/GateMappersTest.kt | 51ff4643e9d28609e0c4b5ade6942d19ed7e357b |
| wt-gate | api/src/test/kotlin/com/passlify/gate/api/MapperEdgeCasesTest.kt | 1f000f626f6ebd5e0613bfbbf3455317b122eabd |
| wt-gate | app/src/androidTest/kotlin/com/passlify/gate/storage/DaoTest.kt | dc3fd226381c3d9942e811cbf7e649558564a4e9 |
| wt-gate | app/src/androidTest/kotlin/com/passlify/gate/storage/GateStorageTest.kt | c3a14dd081a8a00587bed1ff687b64d25406b593 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/di/AppModule.kt | 4a35fd231653a0d6b16312168afa767ce3797ecc |
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/GateApiFactory.kt | 3f07c1ce64ae9860dbf3cbca1ede572373f228c3 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt | 4661bfe6c1593f53ecbdbc2032784f61f09ea03d |
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt | f0876b2751ddc2c3ed77c6d9a2658580c84d1c34 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/platform/camera/CameraPreview.kt | 0a1fd8060292a27d11773197aa6e3e2b0482adda |
| wt-gate | app/src/main/kotlin/com/passlify/gate/platform/feedback/ScanFeedback.kt | 6c0689f1290b8caa2a70745fe5a93cb4950db91d |
| wt-gate | app/src/main/kotlin/com/passlify/gate/scan/ScanJournal.kt | 249ae7fe8125a68ac209ad7eafc6ada0cb98daca |
| wt-gate | app/src/main/kotlin/com/passlify/gate/session/SessionStore.kt | 2ab39591fdc194c5a6900b22296407c9fc736357 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt | 212263183fdb272e421b5119fdd5672b38b59355 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/GateDatabase.kt | 2dc8c6ff98cf6f6b6f5c27bada57fc126b759989 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt | fac0c10c7da530d9329f1c6df6b1a445999a58c2 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/LegacyFileStore.kt | 0b70f503480601ba4dae93bad505300e336899f1 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/Rows.kt | a7b94bdb18c8720fbef6ff3bce54e2219d9026dd |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt | 6f8f48ea4ee27e930afb8fd55dd2e30244f7d055 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/access/AccessLostScreen.kt | cf9e37524cc46f3f13f5405d50bc060c1d370b53 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/close/CloseEventDialog.kt | 1ce703f4c50db2ea458179723af3ce7d59ff4e77 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerScreen.kt | 264def84885694ebcc536c61348251e8aa9011eb |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt | 966a73e318052634d96ebf7f3e42a93508d78e7d |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/storage/StorageUnavailableScreen.kt | 62cb13314118d4d9f9c763a37343309ac0d12a52 |
| wt-gate | app/src/main/res/values-b+sr+Latn/strings.xml | f5b9f8ab554cea744a20fba5c4cfccb1e38ab65c |
| wt-gate | app/src/main/res/values-sr/strings.xml | f5b9f8ab554cea744a20fba5c4cfccb1e38ab65c |
| wt-gate | app/src/main/res/values/strings.xml | f6c886aec96e7b08fa8248abb27f9dae471f63ec |
| wt-gate | app/src/test/kotlin/com/passlify/gate/live/LiveScanStoreTest.kt | 3181c3bf286535903d98df9e41abfcbe0198daba |
| wt-gate | app/src/test/kotlin/com/passlify/gate/live/LiveTicketManifestTest.kt | f77659cd68c7f39f3b37ad1be4017d31fd4d4af2 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/session/SessionStoreTest.kt | 54371f342c37f68044568262bc4c330e65d62823 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/storage/GateStorageRecoveryTest.kt | d3fc486215ce27d5cd6b50e0b3cef2eae0c79af0 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/testing/FakeStorage.kt | 1495c05e365c0af3162df0a2361b3c35dc0b226d |
| wt-gate | app/src/test/kotlin/com/passlify/gate/ui/GateAppTest.kt | 45257e83cca0dab0f0a8442f6da03e9d12beaca5 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/ui/close/UnreadCountTest.kt | f1231d1db275cec7d05ba4ce2a2ed95569290ee0 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/ui/scanner/ScannerViewModelTest.kt | 8fc9e13de50f139502f0c185cb53485aade34010 |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/ManifestHasher.kt | d39a4519853d524d0bf6f4febc94d8b96aa3a95f |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/QrToken.kt | 5b71a3a5b6038f47b179194d76b0592023a480e4 |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/Roster.kt | 7eab115c060547e9e1bf44dbff1cac7c5c7e1acf |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/ScanGate.kt | 0478c26972bd69fdeeb91750f2f47bc2e99aa357 |
| wt-gate | domain/src/main/kotlin/com/passlify/gate/domain/ScanPipeline.kt | 0c6bc5f32c55b1cfed7f81a367e4bb93d9d7f449 |
| wt-gate | domain/src/test/kotlin/com/passlify/gate/domain/QrTokenDecoderTest.kt | 11ddbc4b641b3e1b502daa5c76d24d850e9c2a70 |
| wt-gate | domain/src/test/kotlin/com/passlify/gate/domain/RosterTest.kt | bb8c6792a57d61d01fa70a2b80684998e7666fee |
| wt-gate | domain/src/test/kotlin/com/passlify/gate/domain/ScanGateTest.kt | 2511e35690cf6c6ce691064303505fac40a5eac8 |
| wt-gate | specs/001-review-baseline-fixes/analyze.md | f5d6e14343e1e6a6ec6d463d28fac655988d6fc2 |
| wt-gate | specs/001-review-baseline-fixes/checklists/requirements.md | cb726d107a24a364fef3f8b55faffa2bff6c783f |
| wt-gate | specs/001-review-baseline-fixes/plan.md | a2bdeebbd49279e4cb0c58ad10c404a161a9d4ab |
| wt-gate | specs/001-review-baseline-fixes/spec.md | 17a50548e011e6c3ae39fca93ccfd8cff08a17db |
| wt-gate | specs/001-review-baseline-fixes/tasks.md | 550aa53603686a9afee5d96e6d1bd68d829006d5 |
| wt-admin | specs/001-review-baseline-admin/analyze.md | b620637146256c038647e3ce9666357a82bfb968 |
| wt-admin | specs/001-review-baseline-admin/checklists/requirements.md | 99785215a3d93214065f0e5b8002c644b7603bcb |
| wt-admin | specs/001-review-baseline-admin/plan.md | 30fc33058a167a432786085161ae041eee53b71c |
| wt-admin | specs/001-review-baseline-admin/spec.md | bf2ebfdb6859b65af929ba87f262bd56374f7d01 |
| wt-admin | specs/001-review-baseline-admin/tasks.md | 22e6eba71a4fa8afdae5365de792ce70080b6b38 |
| wt-admin | src/App.tsx | a2131c7ec794f7b838e80ee59649f80404f3df73 |
| wt-admin | src/api/schema.d.ts | ab2f604b088c2ab1db605f3b4d9186e0c4928155 |
| wt-admin | src/auth/AuthProvider.tsx | 240e3ffd485e6e16b6a15c376f1b217088768918 |
| wt-admin | src/auth/returnTo.ts | f7a450c8b6ea0414977b21c72233e530e9f7ca7d |
| wt-admin | src/components/feedback/AppErrorBoundary.tsx | ae6361dc8f04776e414e026e9ed2679facb26c49 |
| wt-admin | src/components/feedback/RouteError.tsx | 56d7abc89af5516366ff146019610ba1974db08a |
| wt-admin | src/components/feedback/reportErrors.test.tsx | 96b7a51d42572b90c1b5c5b40a61bcabbf50b501 |
| wt-admin | src/components/ui/date-time-controller.tsx | 8821e51feeed325e6ca82b050461b9a0b6a1464f |
| wt-admin | src/components/ui/date-time-field.rvf.test.tsx | b84e62ea53ad1e2041f37f65d70ef3510ab3aee3 |
| wt-admin | src/components/ui/date-time-field.tsx | c52b63de7b50d29ba84f443af5a617dafc6d5867 |
| wt-admin | src/features/admin/AdminOrganizationDetailPage.test.tsx | 49aa3d9d2c2d7737dc3c2c564d05deaad61f34a2 |
| wt-admin | src/features/admin/OrgFeeSettingsCard.review.test.tsx | 47d13bfee6418768cf3050cc9dcb9d23ab1af4de |
| wt-admin | src/features/admin/OrgFeeSettingsCard.tsx | 183c76fa26244f2a1806f522d2454f12cb04fe2b |
| wt-admin | src/features/admin/routes/AdminOrganizationDetailPage.tsx | dd71beeaf2bde17f109bf1f6da6df7227206910b |
| wt-admin | src/features/admin/routes/AdminOrganizationsPage.tsx | 7ed172798513c1c38ec7d1571a06827f62e8e255 |
| wt-admin | src/features/admin/usePlatformCuration.off.test.tsx | 0296d24f23211be2cfdad2698e4628c9b31459fc |
| wt-admin | src/features/admin/usePlatformCuration.ts | 5be5eb9b39c0498111e2742eb193372bacbfc365 |
| wt-admin | src/features/events/api/sameEventPrevious.test.tsx | 56174640e92931c3b1a390e74a2a418d40033417 |
| wt-admin | src/features/events/api/sameEventPrevious.ts | 0133da3f06a87a9ff7ca4999284e9e965061e61e |
| wt-admin | src/features/events/api/useAttendees.ts | d1da8f5dee768c3eb324e174aa0720f6ecf313b9 |
| wt-admin | src/features/events/api/useGateCodes.ts | 66b360387ceae012c76d7ed35b119fd13063a1e2 |
| wt-admin | src/features/events/api/useInvoices.ts | a04dd9815f66e77f87d8f9f8094b747b62154d8a |
| wt-admin | src/features/events/api/useOrders.ts | b8d0082ef727344f0688600c3b4bf87f1bb5cae4 |
| wt-admin | src/features/events/api/usePricePreview.rv2.test.tsx | a98347a0fab4e49d674b61b916fb6fbc9ebb0010 |
| wt-admin | src/features/events/api/useRegistrations.ts | 76956869ef92b0c6a6e5314c9e3de2b445053884 |
| wt-admin | src/features/events/api/useScan.ts | 5854a481be8d58af19fa89c58cf3be8dfb577d40 |
| wt-admin | src/features/events/api/useScanActivity.ts | 0325f846c3dfc361da2650554feb801b348fd4bb |
| wt-admin | src/features/events/api/useTicketTypes.ts | ea668e6cfa00f594447670e410b5fb0d66f82a0f |
| wt-admin | src/features/events/api/useTickets.ts | 968521da8e3bbbf09b34bdfcfb559383a70fc929 |
| wt-admin | src/features/events/api/useTraffic.ts | ee21816226a1d7e66f2cd41d4c05148105c1cf49 |
| wt-admin | src/features/events/api/useWaitingRoom.ts | 2cafbd91dbf714ed06a2d5ffb438e066559534dc |
| wt-admin | src/features/events/checkin/CheckInPage.review.test.tsx | 5d8488e62f942ea7a78faa5942ca6ac39e03fd6b |
| wt-admin | src/features/events/checkin/CheckInPage.tsx | 13acfdf46259a04fc733ec8fac10fcf3c101b03f |
| wt-admin | src/features/events/checkin/QrCameraScanner.test.tsx | 037fc13f96c615d9e46791b4d3fcd68388480ed5 |
| wt-admin | src/features/events/checkin/QrCameraScanner.tsx | beb0f1bbcc3d097316ffddd79c82db99d44cf97f |
| wt-admin | src/features/events/checkin/feedback.ts | a47d1ece1254ce9c6411419dc57b991dfc1749c4 |
| wt-admin | src/features/events/checkin/scanToast.rvf.test.tsx | 01383761153842dbbc1d75ffa4462bdb90aea685 |
| wt-admin | src/features/events/checkin/useCheckIn.review.test.tsx | 337aeca4321af80f197411a4b164c4c4c52a9e24 |
| wt-admin | src/features/events/checkin/useCheckIn.ts | 8e2d8d9791891e37b78f31e91d6ca99413a6bd1e |
| wt-admin | src/features/events/communications/CommunicationsPage.tsx | 78779e89111307fc622087768ef7e59a9cceb459 |
| wt-admin | src/features/events/components/readinessMessages.ts | db5c1280e9c9ddc5ab10bca294c4eb252f6ebe4c |
| wt-admin | src/features/events/contract-dep034.test.tsx | 463c2041ee2b1b243b7ceca302521b7b555bdc5c |
| wt-admin | src/features/events/create/QuickCreateForm.test.tsx | 93e5207620498ec61f4659adee94995bef9b6d56 |
| wt-admin | src/features/events/create/QuickCreateForm.tsx | d5fc5055cb94427d28799144f439ca0534da61e4 |
| wt-admin | src/features/events/create/quickCreate.ts | 563ed8176c4ffdb4aded059be686026fa2f276ae |
| wt-admin | src/features/events/orders/OrderActions.review.test.tsx | 29eb54aeaaf9b5c3d7e788ac0b9f26cc2b95b6a0 |
| wt-admin | src/features/events/orders/OrderActivityParts.tsx | 2016c586ac24d2b0dc012e8915250ce73997a06c |
| wt-admin | src/features/events/orders/OrderDetailPage.tsx | 98fc76eb4cb6c9ed28102c097cbae757344f1c6a |
| wt-admin | src/features/events/orders/OrderDetailParts.tsx | a0d2940cd921fd4e2b1338237d7cbf46d768a05d |
| wt-admin | src/features/events/orders/OrderDrawer.tsx | b5c2ecdcaed10d503bed78d0ca2cbed78f8a0170 |
| wt-admin | src/features/events/orders/orderUi.tsx | bb93f66e2ab1194a8a35196ea4abf138368bcc84 |
| wt-admin | src/features/events/orders/orders.rv2.test.tsx | ba64e3406b14b4ff123d8782160d07526273a99d |
| wt-admin | src/features/events/promo/PromoCodeFormPage.review.test.tsx | 368e71674daa309d2e35071fbba588af6a416564 |
| wt-admin | src/features/events/promo/PromoCodeFormPage.tsx | 042b2f31a3d3f4b2c1f4118295307d1d42545f6d |
| wt-admin | src/features/events/routes/EventsListPage.review.test.tsx | a044980bc04484fec7906ec5dd3a0d2243bd07b4 |
| wt-admin | src/features/events/routes/EventsListPage.tsx | fc2cb7a0eb6340f079b82f59f08238423dc8397c |
| wt-admin | src/features/events/rvf.test.tsx | aebfc9cfc6f1c1b9b2d5183c80468f08e28c68a5 |
| wt-admin | src/features/events/setup/GeneralSetup.review.test.tsx | 5b49c47999855f2b3e9e81f47952411244b16b88 |
| wt-admin | src/features/events/setup/SetupSections.tsx | 6e5f80e7991d76c6c80f8de08d0a198b68eddc8a |
| wt-admin | src/features/events/setup/programme/ProgrammeCard.review.test.tsx | bdc66cfa8778b6901d4df8dcab74e4ef2030c6b3 |
| wt-admin | src/features/events/setup/programme/ProgrammeCard.tsx | e640f32324cb48fe1513c01b19bdeb49d3f70d9c |
| wt-admin | src/features/events/setup/programme/programmeModel.ts | bd73e721dee7eb2fa97434fe4b7f85fd6474adea |
| wt-admin | src/features/events/tickets/TicketFormPage.review.test.tsx | 129673d631b90a748e2e0f9d41fca3cba5f2ef35 |
| wt-admin | src/features/events/tickets/TicketFormPage.test.tsx | 56f4bb631bd8bcef38dd4d48a63bf435d8c2488b |
| wt-admin | src/features/events/tickets/TicketFormPage.tsx | 37a496c49ec3ba2d0b0acff92af8e5fb1ba2eb53 |
| wt-admin | src/features/events/waiting-room/WaitingRoomPage.tsx | 810cdb2b0837de76211c1486d7ee7ded5d063eb2 |
| wt-admin | src/features/events/waiting-room/waitingRoomModel.ts | 5df1d598979614798ee5d183638b8a213ebd36c9 |
| wt-admin | src/features/events/zonedTimes.review.test.tsx | 117e42da0fc950e244d02981b0f4d794aaaca74b |
| wt-admin | src/features/home/lib/period.ts | 5c363fb0e74173c46432a294ba84df64ea57a583 |
| wt-admin | src/features/payouts/api.ts | 24c94048dd621b586fd53baf0799a4e99d3e5df7 |
| wt-admin | src/i18n/messages/en.json | 7336b9e7aa964020ffdc2932b09286b27c388a16 |
| wt-admin | src/i18n/messages/sr.json | f0d8af14308296cee3b33916bec0abdf3431a0d9 |
| wt-admin | src/i18n/messages/v2/checkin.en.json | a02cc6e470ce49660ff05ec27d8197dac9b179fe |
| wt-admin | src/i18n/messages/v2/checkin.sr.json | 2c7ededc0fb01e5826cba1c5e6c7d95ef6242bc2 |
| wt-admin | src/i18n/messages/v2/datetime.en.json | 7154a26edad0a876e8770d95e7ef7e829f1ae7e5 |
| wt-admin | src/i18n/messages/v2/datetime.sr.json | 1133a21f9c7d1f4286203d51c97b7c58e687e192 |
| wt-admin | src/i18n/messages/v2/events.en.json | 5dfbe2a39a2b71762270405da36acbb7f8117003 |
| wt-admin | src/i18n/messages/v2/events.sr.json | a1328f18c65c1e09f586e329967533e0f5408313 |
| wt-admin | src/i18n/messages/v2/orders.en.json | 451a59dda5c561fd4a38aa1fa66e607892ca255e |
| wt-admin | src/i18n/messages/v2/orders.sr.json | 0ea599d1f20de365b758d3a9ed9fe5ca60c36ce6 |
| wt-admin | src/i18n/messages/v2/readiness.en.json | 2bc4367b7db8b98267f16abafc73197c24d371c4 |
| wt-admin | src/i18n/messages/v2/readiness.sr.json | efe01357e4aba2a98dd5c2510737ce1ab67929dd |
| wt-admin | src/i18n/messages/v2/security.en.json | 8cfe40b71cef0b65570f7e4f3e3b74882723f96b |
| wt-admin | src/i18n/messages/v2/security.sr.json | b988fd606d1858abe72fc55fba9f27fbc6e29984 |
| wt-admin | src/i18n/messages/v2/setup.en.json | 6b7f3b8ae1641f193ee05a74337d6894241274e4 |
| wt-admin | src/i18n/messages/v2/setup.sr.json | 3a5ee3fc0ca1bd8f0e6e558399ee0d1867bc269a |
| wt-admin | src/i18n/messages/v2/tickets.en.json | a70aeef16049941c2bd8f41c48eba215f81dc805 |
| wt-admin | src/i18n/messages/v2/tickets.sr.json | 3cc89d422a8ceb5e030c8ce7150e5cb105864f8a |
| wt-admin | src/lib/dateTime.ts | b7c1be9849e253991a2e575768987ade731d9ce2 |
| wt-admin | src/lib/download.ts | 3b1a7e80fb10bc52b92259190f337b5bc11d96e9 |
| wt-admin | src/lib/format.ts | cebf76d1194623318e9cf7736cc5efa1593feb25 |
| wt-admin | src/lib/jwt.ts | e2490f5e5cf9c34f483718b5e5be4daa075ccc5b |
| wt-admin | src/lib/problem.ts | df798346cf66994314729461f7a35322205b6652 |
| wt-admin | src/lib/problemCopy.ts | 680ba69e4b9d5efd13aef4b84647616c6a4fe119 |
| wt-admin | src/lib/query.ts | 56fd214b1b55aca6b5cad56046613e87355f995b |
| wt-admin | src/lib/review-baseline.test.ts | 595433ef023d720a50aa32a19f4d7d18136b56da |
| wt-admin | src/lib/sentry-scrub.ts | f13989611d86ba9883908255222b23e5c6d894ca |
| wt-admin | src/lib/sentry.rv2.test.ts | 5e61e9e791ea04e33c624033dd09d58348ff48e9 |
| wt-admin | src/lib/sentry.ts | 26881d1623ab8bc3f3cb0e38d577c653c80e132b |
| wt-admin | src/review-baseline.app.test.tsx | 4e69088cd68ebf331afa0404d5070e272ed81074 |
