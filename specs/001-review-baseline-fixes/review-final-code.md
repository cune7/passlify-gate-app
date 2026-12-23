# Code review: wt-core fix/review-baseline-core, wt-client fix/review-baseline-client, wt-gate fix/review-baseline-gate, wt-admin fix/review-baseline-admin

<!-- Written by wiser-code-review. Rendered by check-review.py: change it only through /wiser-code-review:waive or by running the review again. -->

Status: FAIL
Date: 2026-12-22

## Summary

- Target: wt-core on fix/review-baseline-core, 73 paths and 4284 changed lines since 3948e24; wt-client on fix/review-baseline-client, 88 paths and 3233 changed lines since 42fc4eb; wt-gate on fix/review-baseline-gate, 54 paths and 2419 changed lines since 8fc5779; wt-admin on fix/review-baseline-admin, 87 paths and 2607 changed lines since 8982f7f
- Open: 2 Blocker, 33 Major, 15 Minor
- Gate: FAIL until CR-01, CR-02, CR-03, CR-04, CR-05, CR-06, CR-07, CR-08, CR-09, CR-10, CR-11, CR-12, CR-13, CR-14, CR-15, CR-16, CR-17, CR-18, CR-19, CR-20, CR-21, CR-22, CR-23, CR-24, CR-25, CR-26, CR-27, CR-28, CR-29, CR-30, CR-31, CR-32, CR-33, CR-34 and CR-35 are fixed and the review is run again, or waived
- Waived: none

## Findings

| ID | Severity | Category | Location | Rule | Title | Fix | Disposition | By | Date |
|---|---|---|---|---|---|---|---|---|---|
| CR-01 | Blocker | Correctness | wt-core:src/main/java/com/passlify/core/waitlist/WaitlistService.java:319 | - | closeAll reads `held` from managed entities, but onEventCancelled loaded the event's WAITLISTED/OFFERED entries before closeAll takes the ticket-type locks (line 278-280). | read the quantity with entries.currentOfferedQuantity(id) as leave() does, or lock before the pre-read / refresh the entities. | open | - | - |
| CR-02 | Blocker | Correctness | wt-admin:src/components/ui/date-time-field.tsx:145 | - | Deleting the date to retype it now also deletes the time, and the default time is saved in its place. | clear only the emitted value when the date is emptied and keep timeText, or emit '' while the date is empty and keep the time text for when a date comes back. | open | - | - |
| CR-03 | Major | Correctness | wt-core:src/main/java/com/passlify/core/registration/RegistrationRequestRepository.java:65 | - | A repeat approval buyer whose hold lapses never gets the grant back. | count another request as usable only when it is APPROVED, or CONVERTED with its order still PENDING_PAYMENT; apply the same predicate in V93. | open | - | - |
| CR-04 | Major | Correctness | wt-core:src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:83 | - | PATCH /orders/{id}/buyer accepts attendee lists for BUYER_ONLY lines and never checks their count; only EACH_TICKET lines go through assertAttendeeCount. | reject (or ignore) attendees for non-EACH_TICKET types, or at minimum require provided.size() <= item quantity. | open | - | - |
| CR-05 | Major | Correctness | wt-core:src/main/java/com/passlify/core/order/CheckoutValidator.java:83 | - | Checkout now refuses more than 100 tickets per line, but organizer maxPerOrder/minPerOrder are only @Positive and PublicTicketTypeDto still advertises the organizer's maxPerOrder. | bound maxPerOrder/minPerOrder to PLATFORM_MAX_PER_LINE in TicketTypeValidator (plus a data migration), and expose min(maxPerOrder, 100) publicly. | open | - | - |
| CR-06 | Major | Correctness | wt-core:src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java:156 | - | processOrder (documented 'Never throws') catches only RuntimeException. | catch Throwable (or Exception plus LinkageError/StackOverflowError) around the per-order work and record the failure; also guard each processOrder call in processDue. | open | - | - |
| CR-07 | Major | Performance | wt-core:src/main/java/com/passlify/core/invoicing/FiscalDocumentListener.java:23 | - | The @Async fast path runs on Spring's default async executor (8 threads, unbounded queue), the same pool that delivers ticket e-mails (TicketIssuedListener) and tax-document mails. | give FiscalDocumentListener its own small bounded executor (@Async("fiscalExecutor")), or rely on the sweep. | open | - | - |
| CR-08 | Major | Security | wt-core:src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:279 | - | Wrong promo codes at checkout spend a separate failure budget (`PROMO-FAIL:checkout:evt:<id>`) from the preview/quote budget (`PROMO-FAIL:<slug>`), so a guesser gets roughly double the per-window g… | key both on the same event identifier (resolve slug to event id, or event id to slug) so one budget covers preview, quote and checkout. | open | - | - |
| CR-09 | Major | Correctness | wt-core:src/main/java/com/passlify/core/order/CheckoutService.java:211 | - | The waiting-room bypass requires a single subject to hold offers for all lines, while the claim loop below lets each line be claimed by a different subject (account or guest pass). | make the supplier check every line against any subject (allMatch over lines of anyMatch over subjects). | open | - | - |
| CR-10 | Major | Correctness | wt-core:src/main/java/com/passlify/core/waitlist/WaitlistService.java:162 | - | leave() returns entries.findById(entryId) after the switch. | refresh or re-query (e.g. | open | - | - |
| CR-11 | Major | Correctness | wt-core:src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:126 | - | The timeline always says 'Buyer details updated by the buyer', even when an event team member edits via BuyerAccessGuard TEAM access. | use BuyerAccessGuard.admittedAsTeam() for the wording and add billing/fields/locale to `changed`. | open | - | - |
| CR-12 | Major | Maintainability | wt-core:src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:140 | wt-core:CLAUDE.md:75 | Breaks the CLAUDE.md rule (CLAUDE.md, Conventions): "**Validation** lives in dedicated `XxxValidator` @Services, not inline in service methods." attendeesByType throws ApiException.validation inlin… | move these checks into CheckoutValidator (or a new OrderBuyerAmendValidator). | open | - | - |
| CR-13 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:252 | - | A buyer editing a held order can lose what they typed and be sent back to the review step. | run the resume once, guarded by a ref, and wait on the session only for a tokenless resume. | open | - | - |
| CR-14 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:463 | - | In Edit mode, changing the marketing-consent checkbox says 'saved', but the change is dropped. | hide or disable the consent checkbox while previousHold is set and leave it out of the comparison key, or add a DEP for core to accept marketingConsent in the PATCH. | open | - | - |
| CR-15 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:1315 | - | Every failed amend shows the same text: 'We couldn't update your details… Your earlier reservation is still held for you'. | map amendMutation.error the way order errors are mapped (PIB field error, busy retry, pending limit). | open | - | - |
| CR-16 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:237 | - | Edit after a reload, or after resuming from open-orders, restores only e-mail, name and phone. | restore billing, custom fields and attendees from the order, or tell the buyer the details must be re-entered. | open | - | - |
| CR-17 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:526 | wt-client:CLAUDE.md:49 | While editing, the summary and `total` look only at `order` (which is null) and fall back to the quote or the client-side estimate. | render the summary and total from `order ?? | open | - | - |
| CR-18 | Major | Correctness | wt-client:src/features/event/api.ts:74 | - | readDirect shares one in-flight core call among concurrent visitor-request reads of the same slug. | coalesce only the visitorOnly (no-internal) reads, or include the client IP in the in-flight key. | open | - | - |
| CR-19 | Major | Correctness | wt-client:src/app/[locale]/events/[slug]/page.tsx:42 | - | The new 429 'busy' page gets the 'Not found' title. | in generateMetadata, return a neutral 'busy' title with noindex on a 429 and keep the NotFound title for a 404. | open | - | - |
| CR-20 | Major | Correctness | wt-client:src/features/checkout/resume-server.ts:40 | - | loadResumableOrder rethrows a 429, so a resume read during a busy on-sale goes to the checkout error boundary. | handle 429 (rate limited) as busy, with a retry notice or retry-after page, rather than throwing. | open | - | - |
| CR-21 | Major | Correctness | wt-client:src/features/waiting-room/held.ts:11 | - | goToWaitingRoomIfHeld treats any redirect of a HEAD request to the current page as 'held by the waiting room'. | check that the Location targets the waiting-room segment (for example with `redirect: 'follow'` and checking `res.url`). | open | - | - |
| CR-22 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/access/AccessLostScreen.kt:108 | - | If the stored scan queue can never be read, the phone can never close the event. | after a few failed reloads, offer the same confirmed 'close anyway / start clean' as StorageUnavailable, showing the unsynced hint, or move the session to StorageUnavailable. | open | - | - |
| CR-23 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/platform/camera/CameraPreview.kt:69 | - | The scanner can show 'no camera' for good after a quick detour. | rethrow CancellationException; on a real failure, let the scanner retry (for example reset cameraAvailable on resume or on a retry tap). | open | - | - |
| CR-24 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:295 | - | The 'start clean' warning can understate the unsynced count, even show 0. | write the hint inside the admission's commit path (or fsync it right after), or word the warning as 'at least N'. | open | - | - |
| CR-25 | Major | Correctness | wt-gate:api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt:151 | - | retryOnConnectionFailure(false) on /scan, /gate/redeem and /gate/close also turns off retries for failures where the request never reached the server: a pooled connection the server closed just bef… | accept and document this trade-off, or retry once yourself only when the failure is known to be before the send. | open | - | - |
| CR-26 | Major | Tests | wt-gate:app/src/test/kotlin/com/passlify/gate/live/LiveScanStoreTest.kt:566 | - | The RV3-F7 test is flaky. | pass the dispatcher into the constructor, or assign it before init runs, for example through a constructor parameter with a default value. | open | - | - |
| CR-27 | Major | Maintainability | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:74 | wt-gate:CLAUDE.md:72 | StorageUnavailableScreen adds a sixth top-level screen while the owner's approval of the exception (CR-83, Q-034) is still pending, per the code comment. | get the approval and update the CLAUDE.md rule, or fold the state into an existing screen. | open | - | - |
| CR-28 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:328 | - | The comment says the merge keeps the newest record, but for an id that is both stored and in memory the stored row always wins. | prefer the in-memory record when its display fields are richer (or fix the comment), and delete the stale KDoc. | open | - | - |
| CR-29 | Major | Correctness | wt-admin:src/features/events/setup/SetupSections.tsx:106 | - | On the event Details page, a mistyped start date (e.g. | compare dateTimeValue(v.startsAt) and dateTimeValue(v.endsAt) in the GeneralSetup check, and use dateTimeValue(values.doorsAt) in the QuickCreate summary. | open | - | - |
| CR-30 | Major | Correctness | wt-admin:src/features/events/api/useOrders.ts:135 | - | On the order detail page the receipt / credit-note polling still stops after about 15 s instead of about 30 s. | make sure only one reader polls (e.g. | open | - | - |
| CR-31 | Major | Correctness | wt-admin:src/features/events/api/useOrders.ts:122 | - | After a second partial refund, the new credit note is never polled for. | compare the number of credit notes with the number of refunds seen (or remember the count when refundedMinor goes up), not just check that one exists. | open | - | - |
| CR-32 | Major | Correctness | wt-admin:src/features/events/checkin/useCheckIn.ts:111 | - | A failed scan still retries on its own while the QR stays in front of the camera; the duplicate block only lasts DEDUP_MS (3.5 s). | block camera submits for tokens in failedRef until the operator presses Rescan or types the token (check failedRef before the DEDUP_MS window when opts.manual is not set), and set a mutation meta t… | open | - | - |
| CR-33 | Major | Correctness | wt-admin:src/features/events/setup/programme/ProgrammeCard.tsx:161 | - | Fields that use DateTimeField directly (programme doors time, lineup row times at line 367, waiting-room sale start at WaitingRoomPage.tsx:229) now show 'Enter a valid date' after a typo, but Save … | pass invalidValue={INVALID_DATE_TIME} and have the callers' validate()/canSave reject it, the way DateTimeController forms do. | open | - | - |
| CR-34 | Major | Correctness | wt-admin:src/features/events/api/useOrders.ts:147 | - | The 2-minute polling window after payment compares the server's paidAt with the browser clock (Date.now()), so a skewed client clock breaks it. | start the window when this view first sees the order waiting (as the refund path does), or base it on the response's server time. | open | - | - |
| CR-35 | Major | Maintainability | wt-admin:src/features/events/orders/OrderDetailParts.tsx:424 | wt-admin:CLAUDE.md:45 | This change extends client-side pricing logic: keptFeeMinor copies core's PaymentService.refundCap and now adds a parked-payment rule. | show the refund cap and fee currency returned by core (DEP-037 / DEP-040) instead of computing them, or at least keep the copy out of new branches. | open | - | - |
| CR-36 | Minor | Correctness | wt-core:src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:232 | - | The 1 MiB checkout body cap is claimed to 'refuse no real order', but nothing bounds the number of lines (items has no @Size), the number of custom fields, or unknown field keys. | add @Size on items/fields maps and derive the cap from those bounds, or raise the cap. | open | - | - |
| CR-37 | Minor | Security | wt-core:src/main/java/com/passlify/core/order/OrderController.java:77 | - | The new PATCH /orders/{id}/buyer takes the same attendee/field payload as checkout but gets no body cap: the RV4-F3 1 MiB limit is only applied to POST /api/v1/orders in RateLimitFilter.checkout. | apply the CachedBodyRequest size cap to the amend path too (or set a global JSON body limit). | open | - | - |
| CR-38 | Minor | Correctness | wt-core:src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java:146 | - | processDue selects due orders using the DB clock (`now()`), but processOrder re-checks due-ness with the JVM clock and recordFailure writes next_attempt_at from the JVM clock. | compare in SQL (`next_attempt_at <= now()`) inside oldestPending, or use one clock consistently. | open | - | - |
| CR-39 | Minor | Maintainability | wt-core:src/main/java/com/passlify/core/order/CheckoutValidator.java:58 | - | The new constants were inserted between assertSellable's Javadoc and the method, so 'The ticket type must be on sale…' now documents nothing (a dangling doc comment before another Javadoc) and asse… | move the constants above that Javadoc. | open | - | - |
| CR-40 | Minor | Correctness | wt-client:src/features/checkout/resume-server.ts:47 | - | The server treats only PENDING_PAYMENT as a live hold. | use the shared PENDING_STATUSES (DRAFT and PENDING_PAYMENT) in the `live` check. | open | - | - |
| CR-41 | Minor | Correctness | wt-client:src/features/checkout/checkout-form.tsx:387 | - | RV3-F35 lets a signed-in buyer's hold without a link token reach the review step through the session. | verify whether core returns accessToken on the owner's GET /orders/{id}. | open | - | - |
| CR-42 | Minor | Correctness | wt-client:src/features/checkout/checkout-form.tsx:421 | - | The one-order-per-submit guard in submitBuyer checks only `createOrderMutation.isPending`, not `amendMutation.isPending`. | `if (createOrderMutation.isPending \|\| amendMutation.isPending) return`. | open | - | - |
| CR-43 | Minor | Correctness | wt-client:src/features/checkout/checkout-form.tsx:493 | - | backToForm rewrites `i=` but leaves `canceled=1` in the URL. | delete `canceled` (and set `held=1`) in the replaceState in backToForm. | open | - | - |
| CR-44 | Minor | Maintainability | wt-client:src/features/order/order-confirmation.tsx:89 | - | The doc comment for documentPollDelay ('Re-read delay while a document…') now sits above the `DocsSeen` type and the docs-seen helpers. | move that block down to documentPollDelay. | open | - | - |
| CR-45 | Minor | Performance | wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt:106 | - | The hint write is still not fully off the scan path, which is what RV3-F7 intended. | guard the hint with its own lock (or an atomic or volatile check of closed/open) so the file I/O never holds the DB monitor. | open | - | - |
| CR-46 | Minor | Correctness | wt-gate:app/src/main/res/values/strings.xml:327 | - | The 'permanent' storage message always says the phone lost the key. | use wording that covers both cases, for example 'can no longer be read on this phone'. | open | - | - |
| CR-47 | Minor | Correctness | wt-admin:src/features/home/lib/period.ts:98 | - | Negative money values in exported CSVs become text with an apostrophe in front. | skip the prefix for strings that are plain numbers (e.g. | open | - | - |
| CR-48 | Minor | Tests | wt-admin:src/lib/review-baseline.test.ts:71 | - | The tests save process.env.TZ, change it, and write the saved value back. | `if (tz === undefined) delete process.env.TZ; else process.env.TZ = tz`. | open | - | - |
| CR-49 | Minor | Tests | wt-admin:src/lib/review-baseline.test.ts:58 | - | The CR-40 test replaces URL.createObjectURL and URL.revokeObjectURL by direct assignment. | use vi.spyOn(URL, 'createObjectURL') or vi.stubGlobal / Object.defineProperty with a matching restore. | open | - | - |
| CR-50 | Minor | Maintainability | wt-admin:src/lib/sentry.ts:9 | - | initSentry's doc comment ('Error monitoring — dormant unless… Resolves to whether Sentry was started') is now attached to `type SentrySdk`, because the new declarations were inserted between the co… | move the type and module state above the comment, or move the comment down to initSentry. | open | - | - |

## Details

### CR-01 closeAll reads `held` from managed entities, but onEventCancelled loaded the event's WAITLISTED/OFFERED entries before closeAll takes the ticket-type locks (line 278-280).

- Location: wt-core:src/main/java/com/passlify/core/waitlist/WaitlistService.java:319
- Finder candidate: F6
- Graded: Blocker — data corruption (held units never released, sold_quantity left inflated)

**What goes wrong.** closeAll reads `held` from managed entities, but onEventCancelled loaded the event's WAITLISTED/OFFERED entries before closeAll takes the ticket-type locks (line 278-280). Hibernate hands the same stale instances back to the post-lock query. If an entry was offered concurrently between the pre-read and the lock, it is returned in `offered` with its pre-read offeredQuantity of 0. closeOffer succeeds, `held > 0` is false, and the held units are never released.

Scenario: Event cancel pre-reads entry E as WAITLISTED. A concurrent refund offers 2 freed seats to E and commits. closeAll then sees E as OFFERED with held=0, cancels the offer and does not release the 2 seats, so sold_quantity stays inflated permanently.

**Evidence.** src/main/java/com/passlify/core/waitlist/WaitlistService.java:319
```
for (WaitlistEntry e : offered) {
            int held = e.getOfferedQuantity();
            // RV3-F5: a checkout may have claimed the offer since it was read — then its units stay with the order.
```

**Suggested fix.** read the quantity with entries.currentOfferedQuantity(id) as leave() does, or lock before the pre-read / refresh the entities.

### CR-02 Deleting the date to retype it now also deletes the time, and the default time is saved in its place.

- Location: wt-admin:src/components/ui/date-time-field.tsx:145
- Finder candidate: F43
- Graded: Blocker — broken user-visible behaviour on a normal path (retyping a date resets the time)

**What goes wrong.** Deleting the date to retype it now also deletes the time, and the default time is saved in its place. The new onDateText branch calls setTimeText('') when the date text becomes empty; the next date typed then joins with defaultTime, and blur fills defaultTime into the time box.

Scenario: Event start 15.08.2027 21:30. The organizer backspaces the date and types 16.08.2027. The time box is cleared, so emitFrom gives '2027-08-16T20:00' (defaultTime). Saving moves the start from 21:30 to 20:00 without the organizer touching the time.

**Evidence.** src/components/ui/date-time-field.tsx:145
```
// Emptying the date empties the whole value (the leftover time would otherwise make it "invalid").
    if (!text.trim() && withTime) {
      setTimeText('')
```

**Suggested fix.** clear only the emitted value when the date is emptied and keep timeText, or emit '' while the date is empty and keep the time text for when a date comes back.

### CR-03 A repeat approval buyer whose hold lapses never gets the grant back.

- Location: wt-core:src/main/java/com/passlify/core/registration/RegistrationRequestRepository.java:65
- Finder candidate: F1
- Graded: Major — a real defect on a less common path (repeat buyer whose hold lapses)

**What goes wrong.** A repeat approval buyer whose hold lapses never gets the grant back. The guard in restoreGrantOf blocks the restore when the buyer has any other request for the event in status APPROVED or CONVERTED, including a CONVERTED grant whose order is PAID (already consumed) or lapsed long ago. V93 repeats this (line 31: any CONVERTED with a non-lapsed order, so PAID counts as usable).

Scenario: Buyer bought via grant R1 (CONVERTED, order PAID; CONVERTED is not ACTIVE, so they may request again). R2 is approved, used for order O2, O2 expires. The restore matches 0 rows because R1 is CONVERTED, so R2 stays CONVERTED. The buyer is locked out again (the CR-14 bug) and the organizer must re-approve.

**Evidence.** src/main/java/com/passlify/core/registration/RegistrationRequestRepository.java:65
```
AND (r.approvalExpiresAt IS NULL OR r.approvalExpiresAt > :now)
               AND NOT EXISTS (SELECT 1 FROM RegistrationRequest other
                                WHERE other.eventId = r.eventId AND other.buyerSubject = r.buyerSubject
```

**Suggested fix.** count another request as usable only when it is APPROVED, or CONVERTED with its order still PENDING_PAYMENT; apply the same predicate in V93.

### CR-04 PATCH /orders/{id}/buyer accepts attendee lists for BUYER_ONLY lines and never checks their count; only EACH_TICKET lines go through assertAttendeeCount.

- Location: wt-core:src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:83
- Finder candidate: F2
- Graded: Major — a real defect on a less common path (crafted amend request)

**What goes wrong.** PATCH /orders/{id}/buyer accepts attendee lists for BUYER_ONLY lines and never checks their count; only EACH_TICKET lines go through assertAttendeeCount. replaceAttendees then saves every provided attendee, which checkout never does for BUYER_ONLY. Issuance uses attendee[i] to address ticket[i], so 'all tickets go to the buyer' types get re-addressed and phantom attendee rows pile up.

Scenario: A 1-ticket BUYER_ONLY line is amended with 100 attendees. 100 attendee rows are stored; on payment the ticket is issued to attendees[0]'s e-mail/name instead of the buyer, and 99 orphan attendee rows remain for that order.

**Evidence.** src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:83
```
}
            if (tt.getAttendeeDataMode() == AttendeeDataMode.EACH_TICKET) {
                validator.assertAttendeeCount(tt, provided, item.getQuantity());
```

**Suggested fix.** reject (or ignore) attendees for non-EACH_TICKET types, or at minimum require provided.size() <= item quantity.

### CR-05 Checkout now refuses more than 100 tickets per line, but organizer maxPerOrder/minPerOrder are only @Positive and PublicTicketTypeDto still advertises the organizer's maxPerOrder.

- Location: wt-core:src/main/java/com/passlify/core/order/CheckoutValidator.java:83
- Finder candidate: F3
- Graded: Major — a real defect on a less common path (tiers configured above 100)

**What goes wrong.** Checkout now refuses more than 100 tickets per line, but organizer maxPerOrder/minPerOrder are only @Positive and PublicTicketTypeDto still advertises the organizer's maxPerOrder. Existing or new types configured above 100 are partly or fully unsellable with no warning to the organizer.

Scenario: Group tier with minPerOrder=120, maxPerOrder=200: every checkout gets 422 QTY_EXCEEDS_MAX, so the tier can never be bought. A tier with maxPerOrder=150 shows 150 on the storefront but refuses 101-150.

**Evidence.** src/main/java/com/passlify/core/order/CheckoutValidator.java:83
```
}
        if (quantity > PLATFORM_MAX_PER_LINE) {
            throw ApiException.of(ErrorCode.QTY_EXCEEDS_MAX,
```

**Suggested fix.** bound maxPerOrder/minPerOrder to PLATFORM_MAX_PER_LINE in TicketTypeValidator (plus a data migration), and expose min(maxPerOrder, 100) publicly.

### CR-06 processOrder (documented 'Never throws') catches only RuntimeException.

- Location: wt-core:src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java:156
- Finder candidate: F4
- Graded: Major — a real defect on a less common path (error: java.lang.Error escapes)

**What goes wrong.** processOrder (documented 'Never throws') catches only RuntimeException. A java.lang.Error from issuance escapes, recordFailure is never called (no backoff, no attempts, no ops alert), and processDue's forEach is aborted. Example: UnsatisfiedLinkError or NoClassDefFoundError from font/AWT init during PDF render on a slim image. The poisoned order stays oldest-due, so every sweep stops on it and nothing behind it is retried.

Scenario: PDF rendering throws NoClassDefFoundError for order A. The sweep re-selects A first every minute and throws before processing the other 199 due orders. Failed receipts and credit notes behind it are never reissued and no alert is sent.

**Evidence.** src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java:156
```
}
            } catch (RuntimeException e) {
                if (current[0] != null) {
```

**Suggested fix.** catch Throwable (or Exception plus LinkageError/StackOverflowError) around the per-order work and record the failure; also guard each processOrder call in processDue.

### CR-07 The @Async fast path runs on Spring's default async executor (8 threads, unbounded queue), the same pool that delivers ticket e-mails (TicketIssuedListener) and tax-document mails.

- Location: wt-core:src/main/java/com/passlify/core/invoicing/FiscalDocumentListener.java:23
- Finder candidate: F5
- Graded: Major — a real defect on a less common path (concurrent on-sale burst)

**What goes wrong.** The @Async fast path runs on Spring's default async executor (8 threads, unbounded queue), the same pool that delivers ticket e-mails (TicketIssuedListener) and tax-document mails. Each task holds a pooled connection plus the order lock, then waits on the per-seller document_number_counter row lock while rendering the PDF. In an on-sale burst for one organizer all 8 threads serialize on that lock, so ticket e-mails queue behind invoicing, contrary to 'tickets never wait on invoicing'. Up to 8 of the 15 prod pool connections are also held idle.

Scenario: 1000 payments for one event within a minute create 1000 fiscal tasks plus 1000 ticket-mail tasks on 8 threads. The fiscal tasks block each other on the seller counter (about 1 per render time), so ticket e-mails are delayed by minutes and request threads compete for the remaining 7 DB connections.

**Evidence.** src/main/java/com/passlify/core/invoicing/FiscalDocumentListener.java:23
```
@Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
```

**Suggested fix.** give FiscalDocumentListener its own small bounded executor (@Async("fiscalExecutor")), or rely on the sweep.

### CR-08 Wrong promo codes at checkout spend a separate failure budget (`PROMO-FAIL:checkout:evt:<id>`) from the preview/quote budget (`PROMO-FAIL:<slug>`), so a guesser gets roughly double the per-window g…

- Location: wt-core:src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:279
- Finder candidate: F7
- Graded: Major — a real defect on a less common path (promo-guessing budget split)

**What goes wrong.** Wrong promo codes at checkout spend a separate failure budget (`PROMO-FAIL:checkout:evt:<id>`) from the preview/quote budget (`PROMO-FAIL:<slug>`), so a guesser gets roughly double the per-window guesses on an event.

Scenario: Identity cap 5 failures per 10 min: an attacker makes 5 wrong guesses via /promo-code, then 5 more via POST /orders, i.e. 10 guesses per window instead of 5.

**Evidence.** src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:279
```
}
        String idFailKey = identity == null ? null : "PROMO-FAIL:checkout:" + event + ":id:" + identity;
        String addrFailKey = "PROMO-FAIL:checkout:" + event + ":" + (identity == null ? "anon:" : "") + address.key();
```

**Suggested fix.** key both on the same event identifier (resolve slug to event id, or event id to slug) so one budget covers preview, quote and checkout.

### CR-09 The waiting-room bypass requires a single subject to hold offers for all lines, while the claim loop below lets each line be claimed by a different subject (account or guest pass).

- Location: wt-core:src/main/java/com/passlify/core/order/CheckoutService.java:211
- Finder candidate: F10
- Graded: Major — a real defect on a less common path (offers held by different subjects)

**What goes wrong.** The waiting-room bypass requires a single subject to hold offers for all lines, while the claim loop below lets each line be claimed by a different subject (account or guest pass).

Scenario: Signed-in buyer holds the account's offer for type A and a guest-pass offer for type B. A 2-line order during the waiting room fails the pass check, although both lines are claims of held units.

**Evidence.** src/main/java/com/passlify/core/order/CheckoutService.java:211
```
waitingRoom.requirePass(firstTt.getEvent(), () -> claimSubjects.stream().anyMatch(subject -> ordered.stream()
                    .allMatch(l -> waitlist.hasLiveOffer(l.ticketTypeId(), subject, l.quantity()))));
        }
```

**Suggested fix.** make the supplier check every line against any subject (allMatch over lines of anyMatch over subjects).

### CR-10 leave() returns entries.findById(entryId) after the switch.

- Location: wt-core:src/main/java/com/passlify/core/waitlist/WaitlistService.java:162
- Finder candidate: F11
- Graded: Major — a real defect on a less common path (concurrent claim returns stale status)

**What goes wrong.** leave() returns entries.findById(entryId) after the switch. In the default branch (the entry was claimed or closed concurrently) nothing cleared the persistence context, so the stale managed entity is returned.

Scenario: Entry read as OFFERED, then claimed by a checkout before the lock. leave() changes nothing but responds with status OFFERED instead of CLAIMED.

**Evidence.** src/main/java/com/passlify/core/waitlist/WaitlistService.java:162
```
}
        return entries.findById(entryId).orElseThrow();
    }
```

**Suggested fix.** refresh or re-query (e.g. clear or em.refresh) before returning.

### CR-11 The timeline always says 'Buyer details updated by the buyer', even when an event team member edits via BuyerAccessGuard TEAM access.

- Location: wt-core:src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:126
- Finder candidate: F12
- Graded: Major — a real defect on a less common path (team edit misattributed in audit)

**What goes wrong.** The timeline always says 'Buyer details updated by the buyer', even when an event team member edits via BuyerAccessGuard TEAM access. `fields` omits billing, purchase-field and locale changes, so the audit entry under-reports.

Scenario: Organizer staff change only a buyer's company billing; the timeline shows 'updated by the buyer' with fields=[].

**Evidence.** src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:126
```
params.put("fields", changed.stream().distinct().toList());
        orderActivity.record(order, OrderActivityType.NOTE_ADDED, "Buyer details updated by the buyer", params);
        return order;
```

**Suggested fix.** use BuyerAccessGuard.admittedAsTeam() for the wording and add billing/fields/locale to `changed`.

### CR-12 Breaks the CLAUDE.md rule (CLAUDE.md, Conventions): "**Validation** lives in dedicated `XxxValidator` @Services, not inline in service methods." attendeesByType throws ApiException.validation inlin…

- Location: wt-core:src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:140
- Finder candidate: F15
- Rule: wt-core:CLAUDE.md:75
- Rule text: **Validation** lives in dedicated `XxxValidator` @Services, not inline in service methods.
- Graded: Major — a preference with no behavioural effect

**What goes wrong.** Breaks the CLAUDE.md rule (CLAUDE.md, Conventions): "**Validation** lives in dedicated `XxxValidator` @Services, not inline in service methods." attendeesByType throws ApiException.validation inline at line 140 ('is not on this order') and line 143 ('is listed twice').

Scenario: CLAUDE.md conventions rule violated: request validation implemented inline in a service method instead of a dedicated Validator.

**Evidence.** src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:140
```
if (!onOrder.contains(line.ticketTypeId())) {
                throw ApiException.validation("Ticket type " + line.ticketTypeId() + " is not on this order");
            }
```

**Suggested fix.** move these checks into CheckoutValidator (or a new OrderBuyerAmendValidator).

### CR-13 A buyer editing a held order can lose what they typed and be sent back to the review step.

- Location: wt-client:src/features/checkout/checkout-form.tsx:252
- Finder candidate: F16
- Graded: Major — a real defect on a less common path (session change during edit)

**What goes wrong.** A buyer editing a held order can lose what they typed and be sent back to the review step. The resume effect now re-runs whenever `sessionStatus` or `sessionSignedIn` changes. Each run fetches the order again and calls setOrder, setEmail, setName, setPhone and setReturnedUnpaid.

Scenario: A guest resumes with ?t=, clicks Edit and starts changing the e-mail. Meanwhile they sign in on another tab, or the session refetch on focus comes back with `session.error`. The effect re-runs, and setOrder(o) leaves the edit form for the review step while `previousHold` stays set. The typed e-mail is replaced by the order's, and with canceled=1 the 'Payment not completed' alert comes back. Every token resume also reads the order twice: the first read when status is 'loading', a second when it settles.

**Evidence.** src/features/checkout/checkout-form.tsx:252
```
}
  }, [resumeOrderId, resumeToken, resumeReturnedUnpaid, sessionStatus, sessionSignedIn])
```

**Suggested fix.** run the resume once, guarded by a ref, and wait on the session only for a tokenless resume.

### CR-14 In Edit mode, changing the marketing-consent checkbox says 'saved', but the change is dropped.

- Location: wt-client:src/features/checkout/checkout-form.tsx:463
- Finder candidate: F17
- Graded: Major — a real defect on a less common path (consent changed in Edit is dropped)

**What goes wrong.** In Edit mode, changing the marketing-consent checkbox says 'saved', but the change is dropped. orderBody() includes marketingConsent, so a changed consent fails the 'unchanged' key check and the form calls amendMutation. UpdateOrderBuyerRequest only has buyer, attendees and locale, so core never receives the consent.

Scenario: A buyer reserves with consent ticked, clicks Edit, unticks consent and clicks Save changes. The PATCH succeeds and the review step comes back, but the order still has marketingConsent=true, so they keep receiving marketing e-mails after opting out.

**Evidence.** src/features/checkout/checkout-form.tsx:463
```
// (RV3-F18 / F33). The items cannot change here, so there is never a second hold or a release.
      if (heldBodyKey.current === JSON.stringify(orderBody())) return resumePreviousHold()
      return amendMutation.mutate()
```

**Suggested fix.** hide or disable the consent checkbox while previousHold is set and leave it out of the comparison key, or add a DEP for core to accept marketingConsent in the PATCH.

### CR-15 Every failed amend shows the same text: 'We couldn't update your details… Your earlier reservation is still held for you'.

- Location: wt-client:src/features/checkout/checkout-form.tsx:1315
- Finder candidate: F18
- Graded: Major — a real defect on a less common path (error: failed amend)

**What goes wrong.** Every failed amend shows the same text: 'We couldn't update your details… Your earlier reservation is still held for you'. That includes 409 ORDER_EXPIRED / INVALID_STATE, 429 RATE_LIMITED / TOO_MANY_PENDING_ORDERS and 400 INVALID_PIB or validation errors. `serverPibError` and `renderOrderError` only look at createOrderMutation, so the real reason is never shown.

Scenario: The hold lapses while the buyer edits (the timer is hidden once left reaches 0, and `expired` needs `order`). They save, core answers 409 ORDER_EXPIRED, and the page says the reservation is still held. Separately, a PIB that passes the client MOD-11 check but that core rejects shows only the generic message, so the buyer cannot tell what to fix.

**Evidence.** src/features/checkout/checkout-form.tsx:1315
```
{orderError ? renderOrderError(orderError) : null}
                    {previousHold && amendMutation.isError ? (
                      <div className="alert warning" role="alert" data-testid="previous-hold">
```

**Suggested fix.** map amendMutation.error the way order errors are mapped (PIB field error, busy retry, pending limit). On ORDER_EXPIRED / INVALID_STATE, open the expired dialog or re-reserve instead of claiming the hold still exists.

### CR-16 Edit after a reload, or after resuming from open-orders, restores only e-mail, name and phone.

- Location: wt-client:src/features/checkout/checkout-form.tsx:237
- Finder candidate: F21
- Graded: Major — a real defect on a less common path (Edit after reload)

**What goes wrong.** Edit after a reload, or after resuming from open-orders, restores only e-mail, name and phone. Company billing goes back to INDIVIDUAL, and buyer custom fields and attendee names are empty. The buyer has to re-enter everything, and the PATCH then replaces the held order's buyer, dropping a requested VAT invoice if they don't notice.

Scenario: A buyer reserves with COMPANY billing and a PIB, reloads, clicks Edit to fix the phone and re-enters the required attendee names. The PATCH sends buyer.billing undefined, so the order gets a fiscal receipt instead of the VAT invoice. The old Edit flow (release and re-create) had the same blank form, so this is not new.

**Evidence.** src/features/checkout/checkout-form.tsx:237
```
setReturnedUnpaid(resumeReturnedUnpaid)
        if (o.status && LIVE_STATUSES.has(o.status) && (!o.expiresAt || Date.parse(o.expiresAt) > Date.now())) {
          setOrder(o.accessToken ? o : { ...o, accessToken: resumeToken })
```

**Suggested fix.** restore billing, custom fields and attendees from the order, or tell the buyer the details must be re-entered.

### CR-17 While editing, the summary and `total` look only at `order` (which is null) and fall back to the quote or the client-side estimate.

- Location: wt-client:src/features/checkout/checkout-form.tsx:526
- Finder candidate: F22
- Rule: wt-client:CLAUDE.md:49
- Rule text: **Backend is the single source of truth** — no pricing/inventory/order/payment logic here.
- Graded: Major — a real defect on a less common path (Edit of a resumed hold)

**What goes wrong.** While editing, the summary and `total` look only at `order` (which is null) and fall back to the quote or the client-side estimate. For a resumed hold the page now skips the quote (`if (!resumeOrder)`, page.tsx:154), so the summary shows a client-computed 'Estimated total' without fees or discount. The held order's server totals in `previousHold` are ignored. This breaks the root CLAUDE.md rule: 'Backend is the single source of truth — no pricing/inventory/order/payment logic here.'

Scenario: A buyer has a buyer-paid fee and a promo applied, reloads and clicks Edit. The sidebar shows the plain sum of unit prices times quantities, without the fee line or discount. That is not what the hold will charge.

**Evidence.** src/features/checkout/checkout-form.tsx:526
```
const isMock = isMockProvider(order?.provider)
  const total = order?.totalMinor ?? quote?.totalMinor ?? estimatedMinor
  const step = order ? 3 : 2
```

**Suggested fix.** render the summary and total from `order ?? previousHold`.

### CR-18 readDirect shares one in-flight core call among concurrent visitor-request reads of the same slug.

- Location: wt-client:src/features/event/api.ts:74
- Finder candidate: F23
- Graded: Major — a real defect on a less common path (concurrent reads of an unknown slug)

**What goes wrong.** readDirect shares one in-flight core call among concurrent visitor-request reads of the same slug. That call carries the first visitor's IP and device headers, so its outcome, including a 429 caused by that visitor's own rate limit, is returned to every concurrent visitor. Their reads are also not counted against their own limits.

Scenario: A rate-limited client keeps requesting a new event that this process does not yet know. A legitimate visitor arriving at the same moment joins that promise, gets the shared 429 and sees the 'busy' page instead of the event.

**Evidence.** src/features/event/api.ts:74
```
const inFlight = new Map<string, Promise<CachedEvent>>()
function readDirect(slug: string, visitorOnly: boolean): Promise<CachedEvent> {
  const key = `${visitorOnly ? 'v' : 'i'}|${slug}`
```

**Suggested fix.** coalesce only the visitorOnly (no-internal) reads, or include the client IP in the in-flight key.

### CR-19 The new 429 'busy' page gets the 'Not found' title.

- Location: wt-client:src/app/[locale]/events/[slug]/page.tsx:42
- Finder candidate: F24
- Graded: Major — a real defect on a less common path (error: 429 busy page)

**What goes wrong.** The new 429 'busy' page gets the 'Not found' title. generateMetadata catches every error, 429 included, and returns the NotFound title with noindex, while the page renders EventBusy with HTTP 200.

Scenario: Core answers 429 for an event page. The tab title says 'Page not found' above the 'It's busy right now' state, which tells the visitor the event does not exist.

**Evidence.** src/app/[locale]/events/[slug]/page.tsx:42
```
}
  } catch {
    // Unknown/non-public slug — the page renders notFound(); keep it out of the index.
```

**Suggested fix.** in generateMetadata, return a neutral 'busy' title with noindex on a 429 and keep the NotFound title for a 404.

### CR-20 loadResumableOrder rethrows a 429, so a resume read during a busy on-sale goes to the checkout error boundary.

- Location: wt-client:src/features/checkout/resume-server.ts:40
- Finder candidate: F25
- Graded: Major — a real defect on a less common path (error: 429 on resume)

**What goes wrong.** loadResumableOrder rethrows a 429, so a resume read during a busy on-sale goes to the checkout error boundary. The event page shows a 'busy, retrying' state for the same situation.

Scenario: During a big on-sale, a buyer returns from the payment provider (canceled=1). Core rate-limits the GET /orders/{id}, and the buyer sees the generic error page instead of their held order.

**Evidence.** src/features/checkout/resume-server.ts:40
```
const status = asApiError(e)?.status
    if (status === 400 || status === 401 || status === 403 || status === 404) return null
    throw e
```

**Suggested fix.** handle 429 (rate limited) as busy, with a retry notice or retry-after page, rather than throwing.

### CR-21 goToWaitingRoomIfHeld treats any redirect of a HEAD request to the current page as 'held by the waiting room'.

- Location: wt-client:src/features/waiting-room/held.ts:11
- Finder candidate: F26
- Graded: Major — a real defect on a less common path (error: failed Server Action)

**What goes wrong.** goToWaitingRoomIfHeld treats any redirect of a HEAD request to the current page as 'held by the waiting room'. A redirect for another reason sends the visitor to a waiting room that is not running. It also costs a full SSR render of the event page on every failed Server Action.

Scenario: While a visitor is on the page, the organizer renames the slug. The waitlist join fails, the HEAD gets the CR-47 307, and the visitor is sent to /waiting-room for the old slug instead of seeing the inline error.

**Evidence.** src/features/waiting-room/held.ts:11
```
try {
    const res = await fetch(window.location.href, { method: 'HEAD', redirect: 'manual', cache: 'no-store' })
    if (res.type !== 'opaqueredirect' && !(res.status >= 300 && res.status < 400)) return false
```

**Suggested fix.** check that the Location targets the waiting-room segment (for example with `redirect: 'follow'` and checking `res.url`).

### CR-22 If the stored scan queue can never be read, the phone can never close the event.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/access/AccessLostScreen.kt:108
- Finder candidate: F30
- Graded: Major — a real defect on a less common path (error: unreadable scan queue)

**What goes wrong.** If the stored scan queue can never be read, the phone can never close the event. On access lost the only button is 'Try again'. The close dialog (CloseEventDialog.kt:84) also has no discard path, and closeEvent() (GateApp.kt:197) returns early while reload() is false.

Scenario: The DB opens, but every read of scan_queue throws (a corrupt page gives SQLiteDatabaseCorruptException, or a row Room can't map). Then the code is revoked → AccessLost. Each LaunchedEffect reload and each 'Try again' returns false, so no close button ever appears and scanning is blocked. The next event's code can't be redeemed on this phone until the 7-day backstop purge or the user clears app data. With an Open session the close dialog is the same dead end.

**Evidence.** app/src/main/kotlin/com/passlify/gate/ui/access/AccessLostScreen.kt:108
```
Spacer(Modifier.height(12.dp))
        if (!queueLoaded) {
            PrimaryButton(stringResource(R.string.storage_retry), onReload)
```

**Suggested fix.** after a few failed reloads, offer the same confirmed 'close anyway / start clean' as StorageUnavailable, showing the unsynced hint, or move the session to StorageUnavailable.

### CR-23 The scanner can show 'no camera' for good after a quick detour.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/platform/camera/CameraPreview.kt:69
- Finder candidate: F31
- Graded: Major — a real defect on a less common path (concurrent: effect cancelled before provider)

**What goes wrong.** The scanner can show 'no camera' for good after a quick detour. `catch (e: Exception)` around the provider await also catches the CancellationException thrown when the composable leaves, and reports onCameraAvailability(false). ScannerScreen only composes CameraPreview while cameraAvailable is true, and nothing sets it back, so the camera is never bound again. The bind failure at line 97 has the same permanent effect.

Scenario: Open the scanner and tap Roster (or rotate, or flip the camera twice) before getInstance's listener runs. That listener is always posted to the main looper. The effect is cancelled, so cameraAvailable becomes false in the Activity-scoped ScannerViewModel. Back on the scanner there is no CameraPreview, so nothing can be scanned until the app restarts.

**Evidence.** app/src/main/kotlin/com/passlify/gate/platform/camera/CameraPreview.kt:69
```
ProcessCameraProvider.getInstance(context).await(ContextCompat.getMainExecutor(context))
        } catch (e: Exception) {
            Log.e(TAG, "No camera provider", e)
```

**Suggested fix.** rethrow CancellationException; on a real failure, let the scanner retry (for example reset cameraAvailable on resume or on a retry tap).

### CR-24 The 'start clean' warning can understate the unsynced count, even show 0.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:295
- Finder candidate: F32
- Graded: Major — a real defect on a less common path (process killed before hint write)

**What goes wrong.** The 'start clean' warning can understate the unsynced count, even show 0. The hint file is written in a coroutine launched after the admission commits, so it can lag by the latest admissions. The StorageUnavailable screen trusts it as 'how many scans this deletes'.

Scenario: An offline admit commits and the OS kills the process before the IO hint write runs. The hint still says 0. On the next start the DB can't be opened, and the warning reads 'including 0 scans that never reached the server', so the operator starts clean and deletes a real admission record.

**Evidence.** app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:295
```
// an IO thread, never on the scan path; the write takes the latest count (RV3-F7).
        if (loaded) scope.launch(hintDispatcher) {
            runCatching { storage.recordUnsynced(_state.value.pending) }
```

**Suggested fix.** write the hint inside the admission's commit path (or fsync it right after), or word the warning as 'at least N'.

### CR-25 retryOnConnectionFailure(false) on /scan, /gate/redeem and /gate/close also turns off retries for failures where the request never reached the server: a pooled connection the server closed just bef…

- Location: wt-gate:api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt:151
- Finder candidate: F34
- Graded: Major — a real defect on a less common path (stale pooled connection)

**What goes wrong.** retryOnConnectionFailure(false) on /scan, /gate/redeem and /gate/close also turns off retries for failures where the request never reached the server: a pooled connection the server closed just before the write, or an HTTP/2 GOAWAY or REFUSED_STREAM. Those now become NetworkError.

Scenario: Late in the night, after a lull, the operator closes the event and Caddy closes the idle keep-alive connection at that moment. POST /gate/close fails with no retry, the local data is wiped and the device token is never revoked. For /scan the same race gives a needless offline or can't-verify verdict.

**Evidence.** api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt:151
```
}
            val client = http.newBuilder().callTimeout(timeout).apply { if (!retry) retryOnConnectionFailure(false) }.build()
            val call = client.newCall(builder.build())
```

**Suggested fix.** accept and document this trade-off, or retry once yourself only when the failure is known to be before the send.

### CR-26 The RV3-F7 test is flaky.

- Location: wt-gate:app/src/test/kotlin/com/passlify/gate/live/LiveScanStoreTest.kt:566
- Finder candidate: F35
- Graded: Major — a real defect on a less common path (concurrent: flaky test race)

**What goes wrong.** The RV3-F7 test is flaky. store() sets hintDispatcher only after the constructor returns, but init's ensureLoaded → recount() has already launched the first hint write on the real Dispatchers.IO. `fs.hint shouldBe 0` then races that thread.

Scenario: Under CI load the IO write hasn't run when the assertion executes, so fs.hint is null. Or it runs after recordAdmission set pending to 1 and writes 1. Either way `fs.hint shouldBe 0` fails at random. It also mutates a non-volatile var from a foreign thread.

**Evidence.** app/src/test/kotlin/com/passlify/gate/live/LiveScanStoreTest.kt:566
```
@Test
    fun `RV3-F7 the unsynced-count hint is written off the scan path, after the admission`() = runTest {
        val store = store()
```

**Suggested fix.** pass the dispatcher into the constructor, or assign it before init runs, for example through a constructor parameter with a default value.

### CR-27 StorageUnavailableScreen adds a sixth top-level screen while the owner's approval of the exception (CR-83, Q-034) is still pending, per the code comment.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:74
- Finder candidate: F36
- Rule: wt-gate:CLAUDE.md:72
- Rule text: **Five screens and one modal.**
- Graded: Major — a preference with no behavioural effect

**What goes wrong.** StorageUnavailableScreen adds a sixth top-level screen while the owner's approval of the exception (CR-83, Q-034) is still pending, per the code comment.

Scenario: Breaks /CLAUDE.md (repo root): "**Five screens and one modal.** If a feature doesn't help someone get through a door, it doesn't belong here." The `is GateSession.StorageUnavailable -> StorageUnavailableScreen(...)` branch is a new full screen.

**Evidence.** app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:74
```
// GATE_APP_SPEC §9 (owner approval pending, Q-034) — RV3-F8.
        is GateSession.StorageUnavailable -> StorageUnavailableScreen(
            state = current,
```

**Suggested fix.** get the approval and update the CLAUDE.md rule, or fold the state into an existing screen.

### CR-28 The comment says the merge keeps the newest record, but for an id that is both stored and in memory the stored row always wins.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:328
- Finder candidate: F38
- Graded: Major — a real defect on a less common path (error: failed first load and display write)

**What goes wrong.** The comment says the merge keeps the newest record, but for an id that is both stored and in memory the stored row always wins. So a delayed load replaces newer in-memory records. The companion object in LegacyFileStore.kt:99 also has two stacked KDoc blocks, the first one orphaned.

Scenario: The first queue read fails (loaded=false). An offline admit is queued, then log()'s DB write of the display fields fails while memory keeps them. When the load later succeeds, the bare stored row replaces the memory record, so the name and tier vanish from the activity and access-lost lists.

**Evidence.** app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:328
```
}
            // Anything recorded in memory meanwhile is already in the rows (written first); keep the newest.
            val ids = stored.map { it.id }.toSet()
```

**Suggested fix.** prefer the in-memory record when its display fields are richer (or fix the comment), and delete the stale KDoc.

### CR-29 On the event Details page, a mistyped start date (e.g.

- Location: wt-admin:src/features/events/setup/SetupSections.tsx:106
- Finder candidate: F39
- Graded: Major — a real defect on a less common path (error: mistyped date)

**What goes wrong.** On the event Details page, a mistyped start date (e.g. 31.06.2027) also puts 'End must be after the start' on an end date that is correct. The form check in generalSchema still compares the raw values (`v.startsAt && v.endsAt <= v.startsAt`), so '2027-…' <= 'invalid' is true. RV2-F34 fixed the other forms but missed this one. QuickCreateForm.tsx:345-346 makes the same mistake: the 'Entry' summary reads values.doorsAt raw and shows a doors line with no time.

Scenario: General setup: type 31.06.2027 as the start, leave the end at 20.07.2027 22:00, press Save. zod v4 still runs the form-level check after the field refine fails (checked), so the errors are startsAt 'Enter a valid date' and endsAt 'End must be after the start'. The end field is shown as invalid although it is fine.

**Evidence.** src/features/events/setup/SetupSections.tsx:106
```
if (!v.endsAt) issue('endsAt', 'dateTime.errRequired')
      else if (v.startsAt && v.endsAt <= v.startsAt) issue('endsAt', 'dateTime.errEndAfterStart')
      if (v.capacity.trim()) {
```

**Suggested fix.** compare dateTimeValue(v.startsAt) and dateTimeValue(v.endsAt) in the GeneralSetup check, and use dateTimeValue(values.doorsAt) in the QuickCreate summary.

### CR-30 On the order detail page the receipt / credit-note polling still stops after about 15 s instead of about 30 s.

- Location: wt-admin:src/features/events/api/useOrders.ts:135
- Finder candidate: F40
- Graded: Major — a real defect on a less common path (document issued after about 15 s)

**What goes wrong.** On the order detail page the receipt / credit-note polling still stops after about 15 s instead of about 30 s. Two parts of the page read the order (the page itself and the breadcrumbs via useBreadcrumbs in Topbar), and each runs its own 3 s polling timer. Both count against the same 10-read budget, so polling runs about twice as fast and ends about twice as soon.

Scenario: Order paid with documentType FISCAL_RECEIPT; core issues the receipt about 20 s later. The page and the breadcrumbs together re-read the order roughly every 1.5 s, so 10 reads are used in about 15 s and polling stops. The receipt only appears after a manual reload, which is the CR-13 symptom this change was meant to fix.

**Evidence.** src/features/events/api/useOrders.ts:135
```
enabled: Boolean(orderId),
    refetchInterval: (q) => {
      const order = q.state.data
```

**Suggested fix.** make sure only one reader polls (e.g. pass a `poll` option to useOrder and enable it only in OrderDetailPage / OrderDrawer), or keep the read budget per order in the query cache rather than in each hook.

### CR-31 After a second partial refund, the new credit note is never polled for.

- Location: wt-admin:src/features/events/api/useOrders.ts:122
- Finder candidate: F41
- Graded: Major — a real defect on a less common path (second partial refund)

**What goes wrong.** After a second partial refund, the new credit note is never polled for. awaitingDocument returns false as soon as any CREDIT_NOTE exists, so the credit note from the first refund ends the wait for the second one.

Scenario: PAID order, refund 500 RSD, CN1 is issued. Refund another 500 RSD: refundedMinor goes up and the status is still PARTIALLY_REFUNDED or becomes REFUNDED, but documents already has CN1. awaitingDocument is false, refetchInterval returns false, and CN2 stays hidden until a manual reload.

**Evidence.** src/features/events/api/useOrders.ts:122
```
if (order.status === 'REFUNDED' || order.status === 'PARTIALLY_REFUNDED')
    return !(order.documents ?? []).some((d) => d.type === 'CREDIT_NOTE')
  return false
```

**Suggested fix.** compare the number of credit notes with the number of refunds seen (or remember the count when refundedMinor goes up), not just check that one exists.

### CR-32 A failed scan still retries on its own while the QR stays in front of the camera; the duplicate block only lasts DEDUP_MS (3.5 s).

- Location: wt-admin:src/features/events/checkin/useCheckIn.ts:111
- Finder candidate: F42
- Graded: Major — a real defect on a less common path (error: scan with no verdict)

**What goes wrong.** A failed scan still retries on its own while the QR stays in front of the camera; the duplicate block only lasts DEDUP_MS (3.5 s). onError sets seen to the time of the failure, and the camera re-submits the same token every 3.5 s plus request time. Each retry plays the can't-verify tones and adds a global 'Something went wrong' toast, because the scan mutation has no meta to silence it.

Scenario: The network drops while the operator holds a ticket up and reads the 'can't verify' hint. Every ~3.5 s POST /scan fails again with new tones and a new toast. If the first request had actually been committed by the server and only its response was lost, the next automatic retry shows ALREADY USED for a valid first entry.

**Evidence.** src/features/events/checkin/useCheckIn.ts:111
```
failedRef.current.add(token)
            seenRef.current.set(token, Date.now())
            setLast(null)
```

**Suggested fix.** block camera submits for tokens in failedRef until the operator presses Rescan or types the token (check failedRef before the DEDUP_MS window when opts.manual is not set), and set a mutation meta that silences the global toast for scans.

### CR-33 Fields that use DateTimeField directly (programme doors time, lineup row times at line 367, waiting-room sale start at WaitingRoomPage.tsx:229) now show 'Enter a valid date' after a typo, but Save …

- Location: wt-admin:src/features/events/setup/programme/ProgrammeCard.tsx:161
- Finder candidate: F44
- Graded: Major — a real defect on a less common path (error: typo saved as empty)

**What goes wrong.** Fields that use DateTimeField directly (programme doors time, lineup row times at line 367, waiting-room sale start at WaitingRoomPage.tsx:229) now show 'Enter a valid date' after a typo, but Save still goes through with the value treated as empty. They keep the default invalidValue '', so the CR-29 'blocks the save' fix does not cover them.

Scenario: Programme card: doors time is set; the organizer types 31.06.2027 into it. The field shows the red invalid message, the value becomes '', and Save sends the programme without doors (or clears it). A 'Saved' toast appears next to the error message.

**Evidence.** src/features/events/setup/programme/ProgrammeCard.tsx:161
```
<Field id="programme-doors" label={t('programme.doorsAt')} optional={t('programme.optional')} hint={t('programme.v3.doorsHint')} error={err(shown.doorsAt)}>
              <DateTimeField value={values.doorsAt} onChange={(v) => set('doorsAt', v)} defaultTime="19:00" disabled={!canEdit} />
            </Field>
```

**Suggested fix.** pass invalidValue={INVALID_DATE_TIME} and have the callers' validate()/canSave reject it, the way DateTimeController forms do.

### CR-34 The 2-minute polling window after payment compares the server's paidAt with the browser clock (Date.now()), so a skewed client clock breaks it.

- Location: wt-admin:src/features/events/api/useOrders.ts:147
- Finder candidate: F46
- Graded: Major — a real defect on a less common path (client clock skew)

**What goes wrong.** The 2-minute polling window after payment compares the server's paidAt with the browser clock (Date.now()), so a skewed client clock breaks it. A browser clock more than 2 minutes fast never polls; a slow one polls for orders paid long ago.

Scenario: Box-office laptop clock 3 minutes ahead. Just after payment, Date.now() - Date.parse(paidAt) is already more than 120000, so refetchInterval returns false and the receipt never appears without a reload.

**Evidence.** src/features/events/api/useOrders.ts:147
```
order.status === 'PAID'
            ? Date.parse(order.paidAt ?? '')
            : before && before.id === order.id && before.minor < (order.refundedMinor ?? 0)
```

**Suggested fix.** start the window when this view first sees the order waiting (as the refund path does), or base it on the response's server time.

### CR-35 This change extends client-side pricing logic: keptFeeMinor copies core's PaymentService.refundCap and now adds a parked-payment rule.

- Location: wt-admin:src/features/events/orders/OrderDetailParts.tsx:424
- Finder candidate: F50
- Rule: wt-admin:CLAUDE.md:45
- Rule text: **Backend is the single source of truth** — no business logic (pricing/inventory/state) here.
- Graded: Major — a preference with no behavioural effect

**What goes wrong.** This change extends client-side pricing logic: keptFeeMinor copies core's PaymentService.refundCap and now adds a parked-payment rule. The fee currency is also hard-coded as 'RSD' at src/features/admin/OrgFeeSettingsCard.tsx:35.

Scenario: Breaks wt-admin:CLAUDE.md rule: "**Backend is the single source of truth** — no business logic (pricing/inventory/state) here."

**Evidence.** src/features/events/orders/OrderDetailParts.tsx:424
```
// RV2-F29: a parked payment is always refunded in full by core — no fee is kept and there is no cap to state.
  const keptFeeMinor = parked.required || order.eventStatus === 'CANCELLED' ? 0 : (order.fees?.buyerFeeMinor ?? 0)
  const refundableMinor = (order.totalMinor ?? 0) - keptFeeMinor
```

**Suggested fix.** show the refund cap and fee currency returned by core (DEP-037 / DEP-040) instead of computing them, or at least keep the copy out of new branches.

### CR-36 The 1 MiB checkout body cap is claimed to 'refuse no real order', but nothing bounds the number of lines (items has no @Size), the number of custom fields, or unknown field keys.

- Location: wt-core:src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:232
- Finder candidate: F8
- Graded: Minor — a preference with no realistic behavioural effect

**What goes wrong.** The 1 MiB checkout body cap is claimed to 'refuse no real order', but nothing bounds the number of lines (items has no @Size), the number of custom fields, or unknown field keys. A legal order with many per-attendee fields at the 2000-char limit exceeds 1 MiB and gets 413.

Scenario: Event with 6 PER_ATTENDEE text fields; 100 attendees each answering 2000 chars is about 1.2 MB, so a valid order is refused with 413 PAYLOAD_TOO_LARGE.

**Evidence.** src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:232
```
*/
    private static final int MAX_CHECKOUT_BODY = 1024 * 1024;
```

**Suggested fix.** add @Size on items/fields maps and derive the cap from those bounds, or raise the cap.

### CR-37 The new PATCH /orders/{id}/buyer takes the same attendee/field payload as checkout but gets no body cap: the RV4-F3 1 MiB limit is only applied to POST /api/v1/orders in RateLimitFilter.checkout.

- Location: wt-core:src/main/java/com/passlify/core/order/OrderController.java:77
- Finder candidate: F9
- Graded: Minor — a preference with no material behavioural effect (edge proxy caps bodies at 4 MB)

**What goes wrong.** The new PATCH /orders/{id}/buyer takes the same attendee/field payload as checkout but gets no body cap: the RV4-F3 1 MiB limit is only applied to POST /api/v1/orders in RateLimitFilter.checkout.

Scenario: Anyone holding an order link token sends a multi-MB JSON body to PATCH /orders/{id}/buyer; it is fully buffered and parsed by Jackson with no 413.

**Evidence.** src/main/java/com/passlify/core/order/OrderController.java:77
```
public OrderResponse amendBuyer(@PathVariable UUID id,
                                    @Valid @RequestBody com.passlify.core.order.dto.UpdateOrderBuyerRequest req) {
        amendService.amend(id, req);
```

**Suggested fix.** apply the CachedBodyRequest size cap to the amend path too (or set a global JSON body limit).

### CR-38 processDue selects due orders using the DB clock (`now()`), but processOrder re-checks due-ness with the JVM clock and recordFailure writes next_attempt_at from the JVM clock.

- Location: wt-core:src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java:146
- Finder candidate: F13
- Graded: Minor — a preference with no material behavioural effect (self-healing one-sweep delay)

**What goes wrong.** processDue selects due orders using the DB clock (`now()`), but processOrder re-checks due-ness with the JVM clock and recordFailure writes next_attempt_at from the JVM clock. With the app clock behind the DB, a selected order is silently skipped for that sweep.

Scenario: JVM clock 2 s behind the DB: an order due per DB is selected, processOrder sees nextAttemptAt in the future and returns, and the retry is delayed one more sweep interval.

**Evidence.** src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java:146
```
Request r = oldestPending(orderId);
                    if (r == null || (dueOnly && r.nextAttemptAt().isAfter(Instant.now()))) {
                        return false;
```

**Suggested fix.** compare in SQL (`next_attempt_at <= now()`) inside oldestPending, or use one clock consistently.

### CR-39 The new constants were inserted between assertSellable's Javadoc and the method, so 'The ticket type must be on sale…' now documents nothing (a dangling doc comment before another Javadoc) and asse…

- Location: wt-core:src/main/java/com/passlify/core/order/CheckoutValidator.java:58
- Finder candidate: F14
- Graded: Minor — readability (dangling Javadoc)

**What goes wrong.** The new constants were inserted between assertSellable's Javadoc and the method, so 'The ticket type must be on sale…' now documents nothing (a dangling doc comment before another Javadoc) and assertSellable has none.

Scenario: Generated docs/IDE show no description for assertSellable; a dangling-doc-comment lint warning.

**Evidence.** src/main/java/com/passlify/core/order/CheckoutValidator.java:58
```
/** The ticket type must be on sale (published, active, in window) and within per-order limits. */
    /**
```

**Suggested fix.** move the constants above that Javadoc.

### CR-40 The server treats only PENDING_PAYMENT as a live hold.

- Location: wt-client:src/features/checkout/resume-server.ts:47
- Finder candidate: F19
- Graded: Minor — a preference with no behavioural effect (core never sets DRAFT)

**What goes wrong.** The server treats only PENDING_PAYMENT as a live hold. The checkout client (LIVE_STATUSES) and the order page (PENDING_STATUSES) also treat DRAFT as live. So a DRAFT hold of this event is reported as 'lapsed' and the page redirects to a new checkout with expired=1.

Scenario: A buyer comes back from the provider (canceled=1) or reloads (held=1) while core reports the order as DRAFT. The server redirects to `?expired=1` without the order, the buyer is told their hold expired and reserves again. That makes a second hold, which counts against TOO_MANY_PENDING_ORDERS while the first still holds seats.

**Evidence.** src/features/checkout/resume-server.ts:47
```
if (!sameEvent) return null
  const live = order.status === 'PENDING_PAYMENT' && (!order.expiresAt || Date.parse(order.expiresAt) > Date.now())
  return live ? { kind: 'resume', order } : { kind: 'lapsed' }
```

**Suggested fix.** use the shared PENDING_STATUSES (DRAFT and PENDING_PAYMENT) in the `live` check.

### CR-41 RV3-F35 lets a signed-in buyer's hold without a link token reach the review step through the session.

- Location: wt-client:src/features/checkout/checkout-form.tsx:387
- Finder candidate: F20
- Graded: Minor — a preference with no behavioural effect (core returns accessToken to the owner)

**What goes wrong.** RV3-F35 lets a signed-in buyer's hold without a link token reach the review step through the session. Pay still calls createPaymentSession through `api` straight to core, with no token and no Authorization header, and payment-session is not in the BFF allowlist. The INVALID_STATE fallback at line 411 also calls fetchOrder without `signedIn`.

Scenario: A signed-in buyer opens `/checkout?e=x&order=ID&held=1` with no t=. The server and client both load the hold through the session, but if the order has no accessToken, Pay gets 401/403 and shows an error. On a cancelled event's order, the fallback read fails silently, so the raw English 409 detail shows instead of the localized 'event cancelled' message.

**Evidence.** src/features/checkout/checkout-form.tsx:387
```
if (token) here.searchParams.set('t', token)
      return createPaymentSession(
        order!.id!,
```

**Suggested fix.** verify whether core returns accessToken on the owner's GET /orders/{id}. If it does not, route payment-session (and the fallback fetchOrder) through buyerApi with the BFF rule added.

### CR-42 The one-order-per-submit guard in submitBuyer checks only `createOrderMutation.isPending`, not `amendMutation.isPending`.

- Location: wt-client:src/features/checkout/checkout-form.tsx:421
- Finder candidate: F27
- Graded: Minor — a preference with no behavioural effect (submit buttons disabled during amend)

**What goes wrong.** The one-order-per-submit guard in submitBuyer checks only `createOrderMutation.isPending`, not `amendMutation.isPending`. The buttons are disabled during an amend, but a programmatic or implicit submit while the PATCH is in flight sends a second PATCH.

Scenario: While the first PATCH /orders/{id}/buyer is in flight, a second submit fires another amend. Both complete; with an e-mail change, the extra PATCH can push that e-mail's hold count to 429 TOO_MANY_PENDING_ORDERS.

**Evidence.** src/features/checkout/checkout-form.tsx:421
```
// flight would hold a second set of seats and count against the unpaid-orders limit (SEC-B-07).
    if (createOrderMutation.isPending) return
    if (!EMAIL_RE.test(email.trim())) {
```

**Suggested fix.** `if (createOrderMutation.isPending || amendMutation.isPending) return`.

### CR-43 backToForm rewrites `i=` but leaves `canceled=1` in the URL.

- Location: wt-client:src/features/checkout/checkout-form.tsx:493
- Finder candidate: F28
- Graded: Minor — a preference with no material behavioural effect (alert stays truthful)

**What goes wrong.** backToForm rewrites `i=` but leaves `canceled=1` in the URL. A reload during Edit resumes with resumeReturnedUnpaid and shows the red 'Payment not completed' alert again.

Scenario: A buyer returns unpaid from the provider, clicks Edit, then reloads. The checkout shows 'Payment not completed' again although they never tried to pay a second time.

**Evidence.** src/features/checkout/checkout-form.tsx:493
```
}
  const backToForm = () => {
    // CR-50 / RV3-F18 / F33: "Edit" keeps the hold live while the buyer edits — the seats (and any waitlist offer,
```

**Suggested fix.** delete `canceled` (and set `held=1`) in the replaceState in backToForm.

### CR-44 The doc comment for documentPollDelay ('Re-read delay while a document…') now sits above the `DocsSeen` type and the docs-seen helpers.

- Location: wt-client:src/features/order/order-confirmation.tsx:89
- Finder candidate: F29
- Graded: Minor — readability (misplaced doc comment)

**What goes wrong.** The doc comment for documentPollDelay ('Re-read delay while a document…') now sits above the `DocsSeen` type and the docs-seen helpers. documentPollDelay at line 116 has no doc, and DocsSeen has two stacked comments.

Scenario: Editor hovers and generated docs show the poll-delay description on `DocsSeen` and nothing on documentPollDelay.

**Evidence.** src/features/order/order-confirmation.tsx:89
```
/**
 * Re-read delay while a document the order will get is not there yet: core issues the fiscal receipt / invoice and
 * the credit note a moment *after* the payment or refund commits (core CR-01). Every 3 s, at most
```

**Suggested fix.** move that block down to documentPollDelay.

### CR-45 The hint write is still not fully off the scan path, which is what RV3-F7 intended.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt:106
- Finder candidate: F33
- Graded: Minor — a preference with no material behavioural effect (tiny page-cache write)

**What goes wrong.** The hint write is still not fully off the scan path, which is what RV3-F7 intended. recordUnsynced is @Synchronized on the same GateStorage monitor as db() and existing(). While the IO thread does the lazy mkdirs and writeText, a scan's storage.db() call waits for it.

Scenario: A busy door with slow flash storage: recount launches a hint write on IO that holds the GateStorage monitor during writeText. The next recordAdmission → storage.db() on the main thread blocks until that write finishes, so the verdict appears later.

**Evidence.** app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt:106
```
@Synchronized
    fun recordUnsynced(count: Int) {
        if (closed || open == null) return
```

**Suggested fix.** guard the hint with its own lock (or an atomic or volatile check of closed/open) so the file I/O never holds the DB monitor.

### CR-46 The 'permanent' storage message always says the phone lost the key.

- Location: wt-gate:app/src/main/res/values/strings.xml:327
- Finder candidate: F37
- Graded: Minor — readability (message wording)

**What goes wrong.** The 'permanent' storage message always says the phone lost the key. permanent is also true when the file is corrupt (SQLiteDatabaseCorruptException) or belongs to another key (isUnreadable in GateStorage.kt). The Serbian copies say the same.

Scenario: A corrupt gate_event.db with an intact key gives StorageUnrecoverable, so permanent=true. The operator is told the key was lost, which is wrong and sends support down the wrong path.

**Evidence.** app/src/main/res/values/strings.xml:327
```
<string name="storage_unavailable_body">The guest list and the scans not yet sent are still on this phone, but it couldn\'t open them just now. Try again — nothing has been deleted.</string>
    <string name="storage_unavailable_permanent">The guest list and the scans not yet sent are on this phone, but they can no longer be read (the phone lost the key that opens them).</string>
    <string name="storage_retry">Try again</string>
```

**Suggested fix.** use wording that covers both cases, for example 'can no longer be read on this phone'.

### CR-47 Negative money values in exported CSVs become text with an apostrophe in front.

- Location: wt-admin:src/features/home/lib/period.ts:98
- Finder candidate: F45
- Graded: Minor — a preference with no behavioural effect (exported revenue is never negative)

**What goes wrong.** Negative money values in exported CSVs become text with an apostrophe in front. Callers pass amounts as strings via toFixed(2) (HomePage revenue, AnalyticsPage revenue, EventsListPage gross revenue), and the formula guard prefixes any string that starts with '-'.

Scenario: A day whose net revenue is -12.50 (refunds larger than sales, if core nets them) exports as '-12.50. The spreadsheet shows it as text with a visible apostrophe and leaves it out of SUM.

**Evidence.** src/features/home/lib/period.ts:98
```
const raw = v == null ? '' : String(v)
          const s = typeof v === 'string' && FORMULA_START.test(raw) ? `'${raw}` : raw
          return /[",\n;]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s
```

**Suggested fix.** skip the prefix for strings that are plain numbers (e.g. /^-?\d+(\.\d+)?$/), or have callers pass numbers.

### CR-48 The tests save process.env.TZ, change it, and write the saved value back.

- Location: wt-admin:src/lib/review-baseline.test.ts:71
- Finder candidate: F47
- Graded: Minor — a preference with no behavioural effect (test hygiene, per-file isolation)

**What goes wrong.** The tests save process.env.TZ, change it, and write the saved value back. When TZ was unset, writing back undefined stores the string "undefined" (checked in Node), which makes local time UTC and the Intl default zone undefined. The same pattern is in src/features/events/zonedTimes.review.test.tsx:27 and src/features/events/promo/PromoCodeFormPage.review.test.tsx:41.

Scenario: On a machine or CI without TZ set, any test that runs later in the same worker sees TZ='undefined' and runs in UTC, so date tests can pass or fail depending on file order.

**Evidence.** src/lib/review-baseline.test.ts:71
```
afterEach(() => {
      process.env.TZ = tz
    })
```

**Suggested fix.** `if (tz === undefined) delete process.env.TZ; else process.env.TZ = tz`.

### CR-49 The CR-40 test replaces URL.createObjectURL and URL.revokeObjectURL by direct assignment.

- Location: wt-admin:src/lib/review-baseline.test.ts:58
- Finder candidate: F48
- Graded: Minor — a preference with no behavioural effect (test hygiene, per-file isolation)

**What goes wrong.** The CR-40 test replaces URL.createObjectURL and URL.revokeObjectURL by direct assignment. vi.restoreAllMocks in afterEach does not undo that, so the mocks stay for the rest of the run in that worker.

Scenario: A later test that relies on the real (or its own stubbed) createObjectURL in the same worker gets 'blob:x' from this leftover mock and its assertions on download URLs break.

**Evidence.** src/lib/review-baseline.test.ts:58
```
const revoke = vi.fn()
      URL.createObjectURL = vi.fn(() => 'blob:x')
      URL.revokeObjectURL = revoke
```

**Suggested fix.** use vi.spyOn(URL, 'createObjectURL') or vi.stubGlobal / Object.defineProperty with a matching restore.

### CR-50 initSentry's doc comment ('Error monitoring — dormant unless… Resolves to whether Sentry was started') is now attached to `type SentrySdk`, because the new declarations were inserted between the co…

- Location: wt-admin:src/lib/sentry.ts:9
- Finder candidate: F49
- Graded: Minor — readability (misplaced doc comment)

**What goes wrong.** initSentry's doc comment ('Error monitoring — dormant unless… Resolves to whether Sentry was started') is now attached to `type SentrySdk`, because the new declarations were inserted between the comment and the function. Editor tooltips and API docs for initSentry lose it.

Scenario: Hovering initSentry shows no docs, while the SentrySdk type shows the function's description.

**Evidence.** src/lib/sentry.ts:9
```
*/
type SentrySdk = typeof import('@sentry/react')
```

**Suggested fix.** move the type and module state above the comment, or move the comment down to initSentry.

## Reviewed

| Repository | Remote | Path | Branch | Base | Head | Fingerprint |
|---|---|---|---|---|---|---|
| wt-core | https://github.com/cune7/passlify-core-service.git | . | fix/review-baseline-core | 3948e24b4ff25c78457a55aaa8464a05a6daac23 | 8ae0b6838be6ab15a7c40e7274b1742cb007be9c | sha256:1505455e6cfb462af9cef81df789c46dc9745e6f630b24ed54fc0573fe6cb9d9 |
| wt-client | https://github.com/cune7/passlify-client-ui.git | ../wt-client | fix/review-baseline-client | 42fc4eb2bcaa390450d73f611a6b0293bae67a46 | 9561f6bad66d4eae9d8d1513e18f9f56514150d4 | sha256:f6058e694c18b1cfe9adf13b701d0c2f17c6e58b68f630b7a2f8eca6f85634a9 |
| wt-gate | https://github.com/cune7/passlify-gate-app.git | ../wt-gate | fix/review-baseline-gate | 8fc5779711ab21492bd44b3c40e52bbb636656e0 | 4b31bfa0c2f321a67285d976fbbf32da8e8dff4c | sha256:8243bcd192fa49e0fcbd8e9b07dc88d4d94dcaed1bb2fdccd15ffb4e72dba735 |
| wt-admin | https://github.com/cune7/passlify-admin-ui.git | ../wt-admin | fix/review-baseline-admin | 8982f7f035dcffa26b260c48aca5e1d18704ec57 | 1a80356a6878bb3774a8e58eb019791c69444c37 | sha256:621d04e35f36a4c1adc8b837e28ee9f228decb3cc66c279412b9810deef6afd1 |

- Excluded: none
- Reviewer: opus requested, claude-opus-5-5 ran; effort xhigh
- Finder candidates: 50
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
| wt-core | specs/001-review-baseline-core/tasks.md | 8835bc99d3d77361ce610b4a4018fc03c72d88cc |
| wt-core | src/main/java/com/passlify/core/access/BuyerAccessConfig.java | 5b3bbdb75e237f1db83278c70f0227897c00233b |
| wt-core | src/main/java/com/passlify/core/boxoffice/BoxOfficeService.java | a0aa6933c74e16adb224b4f4010f14f4dac4ef42 |
| wt-core | src/main/java/com/passlify/core/common/error/GlobalExceptionHandler.java | 45b7e24017e98e515adde40a9366a5bf80d479ae |
| wt-core | src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java | 7b78c26ebc4e7b958692e82bfed55171a7ade699 |
| wt-core | src/main/java/com/passlify/core/config/SecurityConfig.java | f40a95ed44583367e25fa524ecc2ed38d90002e9 |
| wt-core | src/main/java/com/passlify/core/event/EventPublicationReadinessValidator.java | cf5d01d81138d76db44c31ee635c36782b30d080 |
| wt-core | src/main/java/com/passlify/core/event/EventValidator.java | 67c818347868b0b0b83e6e60d9abc12ad70daa99 |
| wt-core | src/main/java/com/passlify/core/invoicing/FiscalDocumentListener.java | a5d1568673c7acee1bd1c55895e446ae3c8817f0 |
| wt-core | src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java | 9a3ffc7cefc2fc49b7977173e2662ac32539be6b |
| wt-core | src/main/java/com/passlify/core/invoicing/FiscalDocumentRequested.java | 154810c0b0d099467d31d91c18d89eb83eed63ca |
| wt-core | src/main/java/com/passlify/core/order/CheckoutService.java | 10710e9dc62ed94ed16a55d9dc119fa825e23bd5 |
| wt-core | src/main/java/com/passlify/core/order/CheckoutValidator.java | 4cd7e293cd0c8edca4064ba91c5bab515bac0ed2 |
| wt-core | src/main/java/com/passlify/core/order/OrderBuyerAmendService.java | edb572e39f35fdae6a7fa589cf18b22c6eba1b18 |
| wt-core | src/main/java/com/passlify/core/order/OrderController.java | c1ec2fc27877bdf90b9bf2f2e2d4b0efb4f24d16 |
| wt-core | src/main/java/com/passlify/core/order/ReservationExpiryService.java | 2deb6ed62d50bf4b1567ec146145a021e1e2dd02 |
| wt-core | src/main/java/com/passlify/core/order/dto/OrderActivityResponse.java | 3b1e6ccfe402656dfa05a14cf5002632c8bb7ccc |
| wt-core | src/main/java/com/passlify/core/order/dto/UpdateOrderBuyerRequest.java | 113178571814a8cc94ed17cede76c363316e781a |
| wt-core | src/main/java/com/passlify/core/organization/Organization.java | 5144f559a569c57c8026a0d25780d7038774c538 |
| wt-core | src/main/java/com/passlify/core/organization/OrganizationService.java | fdf47816587381293f7d45976023094b0f736532 |
| wt-core | src/main/java/com/passlify/core/organization/OrganizationValidator.java | c239d8e1c4ae6ed9012243a4bce59432c9f500e0 |
| wt-core | src/main/java/com/passlify/core/payment/PaymentRepository.java | 105262f09b0a551b213f0354df85e4a1f93da249 |
| wt-core | src/main/java/com/passlify/core/payment/PaymentService.java | 7ed4c804c176ec0a48870c6bdf2c74a9d660a891 |
| wt-core | src/main/java/com/passlify/core/payment/PaymentValidator.java | 1886e1595bf0aebf0d9298bfe54c81e792ed4a4e |
| wt-core | src/main/java/com/passlify/core/payment/gateway/PaymentGateway.java | 0eb392b222eb5e175776a3d18756c55b87acab11 |
| wt-core | src/main/java/com/passlify/core/payment/gateway/RaiffeisenNotifyController.java | 62a6a8645f0a9af380edc5c0313751a20725ce84 |
| wt-core | src/main/java/com/passlify/core/payment/gateway/RaiffeisenPaymentGateway.java | 0cfae7c09cd32b3f15dd09c54ec9e6cc79054e93 |
| wt-core | src/main/java/com/passlify/core/payment/gateway/RaiffeisenRedirectController.java | b72ef1c38a413606387ded83343c79de7c112ffb |
| wt-core | src/main/java/com/passlify/core/privacy/AccountDataService.java | 9d84554500fd062a478d2c83a1cb21910c0a074d |
| wt-core | src/main/java/com/passlify/core/registration/RegistrationGrantService.java | acb05549490ed7549aad28b46c1705ea7c00985d |
| wt-core | src/main/java/com/passlify/core/registration/RegistrationRequestRepository.java | 7a74844593173c885dcb7b093b5cf24808ff74c4 |
| wt-core | src/main/java/com/passlify/core/registration/RegistrationRequestService.java | c93d80a851dc29699f513f402866ceea5a51055b |
| wt-core | src/main/java/com/passlify/core/ticket/TicketTypeRepository.java | f88f8d8107dd46e5d95826f622f6048958baf436 |
| wt-core | src/main/java/com/passlify/core/ticket/TicketTypeService.java | be8645381737984f2921ab559d102a75a222d195 |
| wt-core | src/main/java/com/passlify/core/waitlist/WaitlistEntryRepository.java | b8b3023c92462b7d7843a8555290cdcba2884037 |
| wt-core | src/main/java/com/passlify/core/waitlist/WaitlistService.java | 3fd1ce2d3f58b3330222f2793090bcde8b99a94a |
| wt-core | src/main/resources/application.yml | 2aa125a43322b45a23556e7b2d0c2b05bd9c4c14 |
| wt-core | src/main/resources/db/migration/V91__organization_approved_bank_details.sql | 721c909e294375d5abaa1e06a262d4c577e0e3e7 |
| wt-core | src/main/resources/db/migration/V92__approval_tickets_sold_quantity_backfill.sql | 1e0ba2d3108b0995600f7621ee55a941104b53c7 |
| wt-core | src/main/resources/db/migration/V93__restore_lapsed_approval_grants.sql | 38c795c053eca2fe6913f1e5b3f791f0ca5c1acd |
| wt-core | src/main/resources/db/migration/V94__registration_request_converted_order_index.sql | 8f2518d4071ebea4f0596df683fc37f44e399233 |
| wt-core | src/main/resources/db/migration/V95__fiscal_document_request.sql | 055be116324c67a519329b4ee2790371cdaa05d9 |
| wt-core | src/test/java/com/passlify/core/boxoffice/BoxOfficeIntegrationTest.java | 46a635b764af149f42fbdc54a87235f4d7f1042f |
| wt-core | src/test/java/com/passlify/core/common/ratelimit/RateLimitIntegrationTest.java | a50d3142e5afe8e6d12740dd59f2df9df15fbc4a |
| wt-core | src/test/java/com/passlify/core/dashboard/AdminAnalyticsIntegrationTest.java | 12702a203a18824d05a47d9f04e0ebe7a3561663 |
| wt-core | src/test/java/com/passlify/core/fees/BuyerFeesIntegrationTest.java | 52613d9f353869424cc2f8672975946eb1b7ba6e |
| wt-core | src/test/java/com/passlify/core/invoicing/DocumentIssuanceIntegrationTest.java | 96f3dda086275719086b83ed80fe923b84329a22 |
| wt-core | src/test/java/com/passlify/core/invoicing/FiscalDocumentQueueIntegrationTest.java | c58ba60b64a99c288b919e50fa07cbf5a939651f |
| wt-core | src/test/java/com/passlify/core/notification/InAppNotificationIntegrationTest.java | ed5e3dca1e20d34b4246631efdb4a5ad12301ea0 |
| wt-core | src/test/java/com/passlify/core/order/AmendHoldIntegrationTest.java | 0587bca55284e7e2bc7b8eafb4ca1ac9b20e217a |
| wt-core | src/test/java/com/passlify/core/order/CheckoutLimitsIntegrationTest.java | f7358ec851b4b0a5da4bbc4eebda455720020095 |
| wt-core | src/test/java/com/passlify/core/order/OrderBuyerViewIntegrationTest.java | d5af5c617cda60a61aa60fea8ac0d89f705cf640 |
| wt-core | src/test/java/com/passlify/core/payment/BestEffortInvoicingIntegrationTest.java | effe5ad1be8b78a2fab318ff630e9e1816a91bc2 |
| wt-core | src/test/java/com/passlify/core/payment/ManualPaymentIntegrationTest.java | 74d396154ef62237af2fb407762436a0352b43ea |
| wt-core | src/test/java/com/passlify/core/payment/PaymentConcurrencyIntegrationTest.java | d5f0408afa170bb859b36fa1cc27dc5699a26a42 |
| wt-core | src/test/java/com/passlify/core/payment/PaymentIntegrityIntegrationTest.java | aad0024af62795b419080f6d8dcf45417ee5b2eb |
| wt-core | src/test/java/com/passlify/core/payment/PaymentValidatorTest.java | 6224f651634bbb6d0b54d6c98e61847941c28138 |
| wt-core | src/test/java/com/passlify/core/payment/gateway/RaiffeisenNotifyIntegrationTest.java | 5f7aec559a3428976840745e6be015d78d909f27 |
| wt-core | src/test/java/com/passlify/core/promo/PromoCodeRulesIntegrationTest.java | ca760ed26c32ab1e046bc499354997d4ebbe6a5e |
| wt-core | src/test/java/com/passlify/core/registration/ApprovalDataFixMigrationsIntegrationTest.java | 06244eb3c38d71c9432a853e3dd0fb8ee147d673 |
| wt-core | src/test/java/com/passlify/core/registration/RegistrationApprovalIntegrationTest.java | 43bb5511740fafe482f7e0d7b9cf2935ce4d6a89 |
| wt-core | src/test/java/com/passlify/core/support/AbstractIntegrationTest.java | b806721a3680512902ff488b7566bf8d06ad94a6 |
| wt-core | src/test/java/com/passlify/core/support/EventFixtures.java | 43f5e3699895e139cd3b1306c448ddd8336ee8be |
| wt-core | src/test/java/com/passlify/core/support/FiscalDocuments.java | f0ed549e2ebd447ce8280f432466242091a3f955 |
| wt-core | src/test/java/com/passlify/core/ticket/TicketTypeLifecycleIntegrationTest.java | 645f0d83d64d04f00bd2f53abd4ad74af0e42978 |
| wt-core | src/test/java/com/passlify/core/waitlist/WaitlistIntegrationTest.java | 1b8a72e87943a2cd9639b108fb9084110a93209b |
| wt-client | specs/001-review-baseline-client/analyze.md | 0ea3ad911b677b4a0fa7f8c0ad7894a3b2356dcc |
| wt-client | specs/001-review-baseline-client/checklists/requirements.md | ad75ebfe2c74658e55de4aa36eacf96966f76c83 |
| wt-client | specs/001-review-baseline-client/plan.md | 7af939606a3033ff5bdcfa4fed61c14c555db5a5 |
| wt-client | specs/001-review-baseline-client/spec.md | ba1106eaf25ac48ac190c76b7eb2eae0ecc44f62 |
| wt-client | specs/001-review-baseline-client/tasks.md | 84bfefe9e22437554bbd52b2e92f19d2e27d735c |
| wt-client | src/api/bff.test.ts | 85f401a8f20054409b06ca35c59f1d8319637ee0 |
| wt-client | src/api/bff.ts | 0fd0cf62718a5cb488aa4a3f5430d16e8e7dacac |
| wt-client | src/api/client.ssr.test.ts | 2d12b876486fdc600d6de11a8d99cad127bf580f |
| wt-client | src/api/client.ts | debfb6c9d6fd4fddda8d29993d473e37cc76f280 |
| wt-client | src/api/internal-headers.ts | 4f056eb35e68d23288897bf5baec13aac9878b23 |
| wt-client | src/api/schema.d.ts | 68c491a9e74321da990719242061403ef4e63268 |
| wt-client | src/api/ssr-context.ts | 9b35700f9662854d683f32a626b8a683ba8a387e |
| wt-client | src/app/[locale]/checkout/page.test.tsx | a7c5e64ecc94cfa787ea8ee55c01a056989d28f5 |
| wt-client | src/app/[locale]/checkout/page.tsx | 47a81e1ba34f3d788944cfebaa981972aa1d6b6d |
| wt-client | src/app/[locale]/events/[slug]/page.test.tsx | 3a960eb70667be7b9a444222c41839147525f4aa |
| wt-client | src/app/[locale]/events/[slug]/page.tsx | 25fdbfba9f73b9cae9fab1e80d780ba7901fdc49 |
| wt-client | src/app/[locale]/gate/[code]/page.tsx | 2592a9ae07acf41e33d4c8b3d4aa9e038870922b |
| wt-client | src/app/api/bff/[...path]/route.test.ts | bd751d8694211d1b905c971927c5af00fd32339b |
| wt-client | src/app/api/bff/[...path]/route.ts | 731828553de1625d650664614ad91695da2a9494 |
| wt-client | src/app/sitemap.test.ts | 52c0ae2a13e70296f9b5b1abbd18d83c1bc150c7 |
| wt-client | src/app/sitemap.ts | 177e85550749b5c7f395fcdfb8cf210d4a7495a6 |
| wt-client | src/components/layout/locale-switcher.test.tsx | fb00dee97aefdf31b4b8cac6e68eb00404cceb13 |
| wt-client | src/components/layout/locale-switcher.tsx | 1a722d642565aa8b7aab14a6842ad168eb618b7e |
| wt-client | src/features/account/api.test.ts | 8de106cb43ef94073a2e67e6cc8fd086d9e6a909 |
| wt-client | src/features/account/api.ts | f2c1e2bfec1356b4ecf7be7df11ba62e26098df5 |
| wt-client | src/features/checkout/amend.test.ts | 5fa7085b76a2b17bbec32125325d2de8a4988000 |
| wt-client | src/features/checkout/amend.ts | cf718c8a5d5c4b4b4b95b4307cb8537466225e45 |
| wt-client | src/features/checkout/checkout-form.review.test.tsx | 6d166a2483c2f057da148210ee52957439d4edf7 |
| wt-client | src/features/checkout/checkout-form.test.tsx | f0e0fb71fa2adcf2d43bf8135661965c98dfa059 |
| wt-client | src/features/checkout/checkout-form.tsx | 4c59d9ede6dcfc262200b6179b916c8c45913e86 |
| wt-client | src/features/checkout/custom-field.limits.test.tsx | cb3e0d55b3d43cd7737f320862e4b9fada6e3ea8 |
| wt-client | src/features/checkout/custom-field.tsx | 9aa18ac2850d7e419d959a3c3a67eca2ae576554 |
| wt-client | src/features/checkout/lines.test.ts | c0cf999f2f42c074a46b9b6311cc80438bf1c4ef |
| wt-client | src/features/checkout/lines.ts | 84c671870cf88d0dcfeab918422a2d0b391be55a |
| wt-client | src/features/checkout/resume-server.test.ts | a58daa3fca29ec20f4b79752bdf1409a710a0c74 |
| wt-client | src/features/checkout/resume-server.ts | 4131a49275396e4c4e469ec1f55c6a2758f7e9eb |
| wt-client | src/features/checkout/resume.test.ts | 8a57d0d065db4206bb191a845ea9c9a01ee3550e |
| wt-client | src/features/checkout/resume.ts | 76885b4be47f81bea8b5ee4744f2298d4b252b7d |
| wt-client | src/features/checkout/retry-notice.tsx | b9ec5c6cc0da87d3f44a8a48d5d249f5384c11af |
| wt-client | src/features/checkout/ticket-selector.test.tsx | 6ed1893a6e35cb94d95bd0042cf90b1dd3932e20 |
| wt-client | src/features/checkout/ticket-selector.tsx | 20be778346c09a0525410cbbbd183ca309a461e9 |
| wt-client | src/features/checkout/ticket-selector.waitlist.test.tsx | bf5e6dad071df220b032339e7833c16888c195e7 |
| wt-client | src/features/discovery/query.test.ts | 500df61a26f99517737b819f1d1f262d2c96a48b |
| wt-client | src/features/discovery/query.ts | 35616efd563f4c5ff5bc64e10907a84145c55667 |
| wt-client | src/features/discovery/search-bar.test.tsx | 37232d49737d966a06bf76b5ce552adce470cd35 |
| wt-client | src/features/discovery/search-bar.tsx | be03002b6eebed2893569b2b1f4ffab9d1cff4d9 |
| wt-client | src/features/event/api.test.ts | ae669d867561ca55e90f489bb6d047f59dc8ae52 |
| wt-client | src/features/event/api.ts | 7c82446092ccb9412dba06dbf7f8655a5b91e047 |
| wt-client | src/features/event/event-busy.tsx | db81c194d8b5e082c735bba7f414f136f756a76a |
| wt-client | src/features/event/price.ts | 452e06d6f59aa9dff44e57b99ca25cb2257a6429 |
| wt-client | src/features/event/retry-soon.tsx | a14e026c735a0583e761d4e1a3b7d72491e40d8f |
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
| wt-client | src/features/order/order-confirmation.test.tsx | 56516b43742c439a9acac3367c2e9f2974256b20 |
| wt-client | src/features/order/order-confirmation.tsx | 6b468a886b23899f959cb058430bc28012bec96e |
| wt-client | src/features/registration/request-to-attend.test.tsx | e7b30c718f576d4fa9b6d833e22adfa17f9fc641 |
| wt-client | src/features/registration/request-to-attend.tsx | 8ae0b626dce8f39b54670bc0c16d93b348881731 |
| wt-client | src/features/tickets/transfer-dialog.test.tsx | 0a60bb45af9d002d3c5a5759c879b65194a781ac |
| wt-client | src/features/tickets/transfer-dialog.tsx | 2b6c75b54c2519e9d2b0724d687814e3d8b45f12 |
| wt-client | src/features/waiting-room/edge.test.ts | bcca0eff5bd57f99f4bcc23f2639db7cced83324 |
| wt-client | src/features/waiting-room/edge.ts | 1eb3ddc740bc1e7504d9cd107470518420f99d59 |
| wt-client | src/features/waiting-room/held.ts | bbf0fff3fe14ae378f558792de83d5f702372b8a |
| wt-client | src/features/waiting-room/page-html.test.ts | 67461ba0d7b4139ef31d92849cb5ddd45f82263f |
| wt-client | src/features/waiting-room/page-html.ts | 162479039b3a456fff318b0b86d84d5f536a95fa |
| wt-client | src/features/waiting-room/pass-expiry.test.ts | 9e19022815052dbc0266e56bdd682e463edca83e |
| wt-client | src/features/waiting-room/pass-expiry.ts | 98731d3bb381ae954de17d4a64213755303c6193 |
| wt-client | src/i18n/messages/en.json | a6761b5420a153db00efdaded91c9f504b0c9be6 |
| wt-client | src/i18n/messages/sr.json | 02f8af0b26780abd07d20fecf275e75bd76848d4 |
| wt-client | src/lib/calendar.test.ts | 8afeb211d640688b91b8ca5a620803fc9d52bf6a |
| wt-client | src/lib/calendar.ts | 26fa29d1d8f5f1772e21a025e857dee022805569 |
| wt-client | src/lib/dates.test.ts | 969891dda912618fbec00d669495aa3abcb0f7bd |
| wt-client | src/lib/dates.ts | 90307f3416625e9a5e55c918d2acd274e5133506 |
| wt-client | src/lib/href.test.ts | f9a9a800112401da026c3384eb695a1f4822d263 |
| wt-client | src/lib/href.ts | 575d14f23458d11a196f83f7e0755c52c5370c2a |
| wt-client | src/lib/lru.test.ts | 44b4d7470e93f9f144f9a5c6c2d8142902569524 |
| wt-client | src/lib/lru.ts | 4e550c5ec5f8ee2e59a805c811a85e2a6df39686 |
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
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt | 57c08b6410dbaff92fae80c38e654c4a06221fcb |
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt | 96cbbe6e7b4c4d70144e2f3b8d235d38f3e64bae |
| wt-gate | app/src/main/kotlin/com/passlify/gate/platform/camera/CameraPreview.kt | fb6c9b33dec9ca83cf68aba6174968efc5848206 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/platform/feedback/ScanFeedback.kt | 6c0689f1290b8caa2a70745fe5a93cb4950db91d |
| wt-gate | app/src/main/kotlin/com/passlify/gate/scan/ScanJournal.kt | 5646a707b524bd8e20615a9a846c707fcfa4fdc8 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/session/SessionStore.kt | 5b57f720cd779fdf4da28946c75e5ede57dc8d13 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt | 212263183fdb272e421b5119fdd5672b38b59355 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/GateDatabase.kt | 2dc8c6ff98cf6f6b6f5c27bada57fc126b759989 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt | f9ef59efaead07365abafcb624a423b4ac493a42 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/LegacyFileStore.kt | f4b211ccfead092a61c0a7483c56b97e93b04ec7 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/Rows.kt | a7b94bdb18c8720fbef6ff3bce54e2219d9026dd |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt | c7b2c48bd6525a6fb07d64e1fe8cdc47bd34df8d |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/access/AccessLostScreen.kt | 171d6bda6d26527a965128fab4657fab1dc00f32 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/close/CloseEventDialog.kt | 210c597c8fd44f53733d6092b93e5fb7a8ef9e2e |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt | 1dde7bf2c237de6b28ff5e356ee289387a2b0499 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/storage/StorageUnavailableScreen.kt | c0ee990096c8127038c5daa9fb63275c1f47892c |
| wt-gate | app/src/main/res/values-b+sr+Latn/strings.xml | 0450d1f1525a4ffa4b81646e60c33b22ea63a9b6 |
| wt-gate | app/src/main/res/values-sr/strings.xml | 0450d1f1525a4ffa4b81646e60c33b22ea63a9b6 |
| wt-gate | app/src/main/res/values/strings.xml | a990fd5635318d3a43b20d84abfb513f88e53ab9 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/live/LiveScanStoreTest.kt | 681c5c914d35d6d30752bd85f32821e5c462a8c3 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/live/LiveTicketManifestTest.kt | ec51a6fdd364f8162584b15f398ac0869869289e |
| wt-gate | app/src/test/kotlin/com/passlify/gate/session/SessionStoreTest.kt | a1f0ba82563c5cbd64f356657d1d634549f844df |
| wt-gate | app/src/test/kotlin/com/passlify/gate/storage/GateStorageRecoveryTest.kt | a242a6702f98a18f971536fbd724668f29e1b746 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/testing/FakeStorage.kt | 21288f126693f63f64dedf9441d8ee8854f85016 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/ui/GateAppTest.kt | b04ff8931b44a1d9e8567daaacb61425e3fa4644 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/ui/scanner/ScannerViewModelTest.kt | 63fd031c688a20066f9a54ca3c2fff62790cbf51 |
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
| wt-gate | specs/001-review-baseline-fixes/tasks.md | e071923d2a4f7e30edfc4e0b8615ad1061ebe575 |
| wt-admin | specs/001-review-baseline-admin/analyze.md | b620637146256c038647e3ce9666357a82bfb968 |
| wt-admin | specs/001-review-baseline-admin/checklists/requirements.md | 99785215a3d93214065f0e5b8002c644b7603bcb |
| wt-admin | specs/001-review-baseline-admin/plan.md | 30fc33058a167a432786085161ae041eee53b71c |
| wt-admin | specs/001-review-baseline-admin/spec.md | bf2ebfdb6859b65af929ba87f262bd56374f7d01 |
| wt-admin | specs/001-review-baseline-admin/tasks.md | 862c4ebbe3d57b3c1d84bbcdbd915b6a6865cc2a |
| wt-admin | src/App.tsx | a2131c7ec794f7b838e80ee59649f80404f3df73 |
| wt-admin | src/auth/AuthProvider.tsx | 240e3ffd485e6e16b6a15c376f1b217088768918 |
| wt-admin | src/auth/returnTo.ts | f7a450c8b6ea0414977b21c72233e530e9f7ca7d |
| wt-admin | src/components/feedback/AppErrorBoundary.tsx | ae6361dc8f04776e414e026e9ed2679facb26c49 |
| wt-admin | src/components/feedback/RouteError.tsx | 56d7abc89af5516366ff146019610ba1974db08a |
| wt-admin | src/components/feedback/reportErrors.test.tsx | 96b7a51d42572b90c1b5c5b40a61bcabbf50b501 |
| wt-admin | src/components/ui/date-time-controller.tsx | 8821e51feeed325e6ca82b050461b9a0b6a1464f |
| wt-admin | src/components/ui/date-time-field.tsx | 24c3996f1578c0b5897d5efd046deabeb514af65 |
| wt-admin | src/features/admin/OrgFeeSettingsCard.review.test.tsx | 47d13bfee6418768cf3050cc9dcb9d23ab1af4de |
| wt-admin | src/features/admin/OrgFeeSettingsCard.tsx | 183c76fa26244f2a1806f522d2454f12cb04fe2b |
| wt-admin | src/features/events/api/sameEventPrevious.test.tsx | 56174640e92931c3b1a390e74a2a418d40033417 |
| wt-admin | src/features/events/api/sameEventPrevious.ts | 0133da3f06a87a9ff7ca4999284e9e965061e61e |
| wt-admin | src/features/events/api/useAttendees.ts | d1da8f5dee768c3eb324e174aa0720f6ecf313b9 |
| wt-admin | src/features/events/api/useGateCodes.ts | 66b360387ceae012c76d7ed35b119fd13063a1e2 |
| wt-admin | src/features/events/api/useInvoices.ts | a04dd9815f66e77f87d8f9f8094b747b62154d8a |
| wt-admin | src/features/events/api/useOrders.ts | cd3ad6edb1050b39d3661eaa5f7ebd4b6c058358 |
| wt-admin | src/features/events/api/usePricePreview.rv2.test.tsx | a98347a0fab4e49d674b61b916fb6fbc9ebb0010 |
| wt-admin | src/features/events/api/useRegistrations.ts | 76956869ef92b0c6a6e5314c9e3de2b445053884 |
| wt-admin | src/features/events/api/useScanActivity.ts | 0325f846c3dfc361da2650554feb801b348fd4bb |
| wt-admin | src/features/events/api/useTicketTypes.ts | ea668e6cfa00f594447670e410b5fb0d66f82a0f |
| wt-admin | src/features/events/api/useTickets.ts | 968521da8e3bbbf09b34bdfcfb559383a70fc929 |
| wt-admin | src/features/events/api/useTraffic.ts | ee21816226a1d7e66f2cd41d4c05148105c1cf49 |
| wt-admin | src/features/events/api/useWaitingRoom.ts | 2cafbd91dbf714ed06a2d5ffb438e066559534dc |
| wt-admin | src/features/events/checkin/CheckInPage.review.test.tsx | 099b1a8134e80d181ef6fd310243ed306407abf6 |
| wt-admin | src/features/events/checkin/CheckInPage.tsx | c5fea0fcc2db23cea756024c03d12b3a3cc701f6 |
| wt-admin | src/features/events/checkin/QrCameraScanner.test.tsx | 8fd9b4f519d60d14186a0bcb641c2cacfd13e4eb |
| wt-admin | src/features/events/checkin/QrCameraScanner.tsx | beb0f1bbcc3d097316ffddd79c82db99d44cf97f |
| wt-admin | src/features/events/checkin/feedback.ts | 8f4b14232903c7ba910875694a266b3622af3af9 |
| wt-admin | src/features/events/checkin/useCheckIn.review.test.tsx | f58c657d456a0c760328be06f9865d67bdb111ff |
| wt-admin | src/features/events/checkin/useCheckIn.ts | f6816ec8925efc6717bb3f6a2fefc8601aca0288 |
| wt-admin | src/features/events/communications/CommunicationsPage.tsx | 78779e89111307fc622087768ef7e59a9cceb459 |
| wt-admin | src/features/events/components/readinessMessages.ts | db5c1280e9c9ddc5ab10bca294c4eb252f6ebe4c |
| wt-admin | src/features/events/contract-dep034.test.tsx | 3b0e5a30186efa3a0beb4a841720151c52e5ada0 |
| wt-admin | src/features/events/create/QuickCreateForm.tsx | 706f173f77736427b0b8be04120b647e943cd1a5 |
| wt-admin | src/features/events/create/quickCreate.ts | 563ed8176c4ffdb4aded059be686026fa2f276ae |
| wt-admin | src/features/events/orders/OrderActions.review.test.tsx | 29eb54aeaaf9b5c3d7e788ac0b9f26cc2b95b6a0 |
| wt-admin | src/features/events/orders/OrderActivityParts.tsx | 932512d2a72ad712b834367334c140d4e972007c |
| wt-admin | src/features/events/orders/OrderDetailParts.tsx | a0d2940cd921fd4e2b1338237d7cbf46d768a05d |
| wt-admin | src/features/events/orders/orderUi.tsx | bb93f66e2ab1194a8a35196ea4abf138368bcc84 |
| wt-admin | src/features/events/orders/orders.rv2.test.tsx | b1385095ea1b9f49e45b2b0aed252e036891b9ed |
| wt-admin | src/features/events/promo/PromoCodeFormPage.review.test.tsx | f9b469eb9f69094d6b7f6db30327ae758e41e5c6 |
| wt-admin | src/features/events/promo/PromoCodeFormPage.tsx | 042b2f31a3d3f4b2c1f4118295307d1d42545f6d |
| wt-admin | src/features/events/routes/EventsListPage.review.test.tsx | a044980bc04484fec7906ec5dd3a0d2243bd07b4 |
| wt-admin | src/features/events/routes/EventsListPage.tsx | fc2cb7a0eb6340f079b82f59f08238423dc8397c |
| wt-admin | src/features/events/setup/GeneralSetup.review.test.tsx | 9b231e4f9c582d7c02f55ebaff6f0df80e988e31 |
| wt-admin | src/features/events/setup/SetupSections.tsx | 290ab21408fb909df197c2b131a3c872a34e74e7 |
| wt-admin | src/features/events/setup/programme/ProgrammeCard.review.test.tsx | c37c688d78b90b4ca64dad0548f046af5ab3b32e |
| wt-admin | src/features/events/setup/programme/ProgrammeCard.tsx | 460914590a8ff43499945f15ff1ee17a149d0b60 |
| wt-admin | src/features/events/tickets/TicketFormPage.review.test.tsx | bec2949d6e6e9bedf54ee4b50fb0397d10a4f3f9 |
| wt-admin | src/features/events/tickets/TicketFormPage.tsx | e33d3d1e3f6e1bea62fc7527d9e4031a12487af3 |
| wt-admin | src/features/events/waiting-room/WaitingRoomPage.tsx | bcf299476e9c377273938919bc6be8730f19955e |
| wt-admin | src/features/events/waiting-room/waitingRoomModel.ts | c961f646a55c407fe6e614cf971101d62792df07 |
| wt-admin | src/features/events/zonedTimes.review.test.tsx | 5c824e1c70b8b30c85822c43ad8bece60de2e51b |
| wt-admin | src/features/home/lib/period.ts | e36e5bc954ee956207fcc3171656d970ff55c9f4 |
| wt-admin | src/features/payouts/api.ts | 24c94048dd621b586fd53baf0799a4e99d3e5df7 |
| wt-admin | src/i18n/messages/en.json | 7336b9e7aa964020ffdc2932b09286b27c388a16 |
| wt-admin | src/i18n/messages/sr.json | f0d8af14308296cee3b33916bec0abdf3431a0d9 |
| wt-admin | src/i18n/messages/v2/checkin.en.json | 0d5c3a756409f75eead1167f23f5be51da3d9aab |
| wt-admin | src/i18n/messages/v2/checkin.sr.json | 348d5abeb8af0c82055dfdbde2d1d7dddd66dbd7 |
| wt-admin | src/i18n/messages/v2/datetime.en.json | 7154a26edad0a876e8770d95e7ef7e829f1ae7e5 |
| wt-admin | src/i18n/messages/v2/datetime.sr.json | 1133a21f9c7d1f4286203d51c97b7c58e687e192 |
| wt-admin | src/i18n/messages/v2/events.en.json | 5dfbe2a39a2b71762270405da36acbb7f8117003 |
| wt-admin | src/i18n/messages/v2/events.sr.json | a1328f18c65c1e09f586e329967533e0f5408313 |
| wt-admin | src/i18n/messages/v2/orders.en.json | 54786e49f5bb467592d5dfa969ead7c0de9806ae |
| wt-admin | src/i18n/messages/v2/orders.sr.json | 50c6136b33f4e772dd129e137cf09582015faf9f |
| wt-admin | src/i18n/messages/v2/readiness.en.json | 2bc4367b7db8b98267f16abafc73197c24d371c4 |
| wt-admin | src/i18n/messages/v2/readiness.sr.json | efe01357e4aba2a98dd5c2510737ce1ab67929dd |
| wt-admin | src/i18n/messages/v2/security.en.json | 0be251dd79fac92bb019cc2ea2633d148fd32427 |
| wt-admin | src/i18n/messages/v2/security.sr.json | e0dd2275800983e391817d3bd9e5e6c46ad252d9 |
| wt-admin | src/i18n/messages/v2/setup.en.json | 6b7f3b8ae1641f193ee05a74337d6894241274e4 |
| wt-admin | src/i18n/messages/v2/setup.sr.json | 3a5ee3fc0ca1bd8f0e6e558399ee0d1867bc269a |
| wt-admin | src/lib/dateTime.ts | b7c1be9849e253991a2e575768987ade731d9ce2 |
| wt-admin | src/lib/download.ts | 3b1a7e80fb10bc52b92259190f337b5bc11d96e9 |
| wt-admin | src/lib/format.ts | cebf76d1194623318e9cf7736cc5efa1593feb25 |
| wt-admin | src/lib/jwt.ts | e2490f5e5cf9c34f483718b5e5be4daa075ccc5b |
| wt-admin | src/lib/problemCopy.ts | 680ba69e4b9d5efd13aef4b84647616c6a4fe119 |
| wt-admin | src/lib/query.ts | 4dc01488aecfc4c0c6cd227ae7795f84bc382d19 |
| wt-admin | src/lib/review-baseline.test.ts | 74bade83fd00899846c12d39f27c08de306e8c5a |
| wt-admin | src/lib/sentry-scrub.ts | f13989611d86ba9883908255222b23e5c6d894ca |
| wt-admin | src/lib/sentry.rv2.test.ts | 5e61e9e791ea04e33c624033dd09d58348ff48e9 |
| wt-admin | src/lib/sentry.ts | 075496102083f608ae2edba129ddd180b41ad405 |
| wt-admin | src/review-baseline.app.test.tsx | 4e69088cd68ebf331afa0404d5070e272ed81074 |
