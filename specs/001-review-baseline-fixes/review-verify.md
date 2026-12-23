# Code review: wt-core fix/review-baseline-core, wt-client fix/review-baseline-client, wt-gate fix/review-baseline-gate, wt-admin fix/review-baseline-admin

<!-- Written by wiser-code-review. Rendered by check-review.py: change it only through /wiser-code-review:waive or by running the review again. -->

Status: FAIL
Date: 2026-12-22

## Summary

- Target: wt-core on fix/review-baseline-core, 79 paths and 4823 changed lines since 3948e24; wt-client on fix/review-baseline-client, 91 paths and 3767 changed lines since 42fc4eb; wt-gate on fix/review-baseline-gate, 55 paths and 2641 changed lines since 8fc5779; wt-admin on fix/review-baseline-admin, 98 paths and 2950 changed lines since 8982f7f
- Open: 3 Blocker, 33 Major, 4 Minor
- Gate: FAIL until CR-01, CR-02, CR-03, CR-04, CR-05, CR-06, CR-07, CR-08, CR-09, CR-10, CR-11, CR-12, CR-13, CR-14, CR-15, CR-16, CR-17, CR-18, CR-19, CR-20, CR-21, CR-22, CR-23, CR-24, CR-25, CR-26, CR-27, CR-28, CR-29, CR-30, CR-31, CR-32, CR-33, CR-34, CR-35 and CR-36 are fixed and the review is run again, or waived
- Waived: none

## Findings

| ID | Severity | Category | Location | Rule | Title | Fix | Disposition | By | Date |
|---|---|---|---|---|---|---|---|---|---|
| CR-01 | Blocker | Correctness | wt-core:src/main/java/com/passlify/core/ticket/TicketTypeService.java:125 | - | Editing a ticket type while it is on sale can silently undo concurrent reservations or releases. | mark `soldQuantity` `@Column(updatable = false)` (or use `@DynamicUpdate`), or load the row FOR UPDATE in `update()`; `WaitlistService.setWaitlistEnabled` and `TicketVatController` have the same pr… | open | - | - |
| CR-02 | Blocker | Security | wt-core:src/main/java/com/passlify/core/payment/PaymentService.java:231 | - | An event-team member can end up with a buyer's order link token. | skip the token (or use a token-less URL) when `BuyerAccessGuard.admittedAsTeam()` is true. | open | - | - |
| CR-03 | Blocker | Correctness | wt-client:src/features/event/api.ts:116 | - | Any request for an event slug in a different case makes the real event page and its checkout answer 404 for 60 s on that server process. | key the 404 memory (and the delete) by the exact requested slug, or only store it under the lower-case key when `slug === slug.toLowerCase()`. | open | - | - |
| CR-04 | Major | Security | wt-core:src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:135 | - | The checkout and amend body cap (RV3-F7/RV4-F3/RVF-F9) only applies when the request is rate limited. | enforce the cap for `POST /api/v1/orders` and `PATCH /orders/*/buyer` before the `tier == null` early return, or with a container or Spring max request size. | open | - | - |
| CR-05 | Major | Correctness | wt-core:src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:253 | - | A legitimate large checkout can be rejected with 413. | compute the cap from the limits (lines × 100 × fields × 2000) or raise it, or bound the number of fields or the total answer size in `CheckoutValidator`. | open | - | - |
| CR-06 | Major | Correctness | wt-core:src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:97 | - | The BUYER_DETAILS_UPDATED audit entry can misreport what changed. | compare old and new attendee values, include e-mail changes by exact string, and skip the entry when `changed` is empty. | open | - | - |
| CR-07 | Major | Maintainability | wt-core:src/main/java/com/passlify/core/order/CheckoutService.java:477 | wt-core:CLAUDE.md:75 | The rule for when a bank-transfer checkout needs an approved account (MANUAL provider, a priced line, no promo code) is written as a private method in `CheckoutService`, with a second inline check … | move both checks into a validator method, as RVF-F15 did for the amend validation. | open | - | - |
| CR-08 | Major | Correctness | wt-core:src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java:221 | - | Retry timing mixes two clocks. | write `next_attempt_at` as `now() + interval` in SQL. | open | - | - |
| CR-09 | Major | Correctness | wt-core:src/main/java/com/passlify/core/registration/RegistrationGrantService.java:59 | - | A guest-pass holder gets the wrong error when checkout is refused. | prefer the refusal of a subject that has a grant (expired or wrong tier) over "no grant". | open | - | - |
| CR-10 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:478 | - | A failed Edit/Save on an order that was paid in the meantime opens the "Time's up — we released your tickets" dialog and offers "Reserve again", so the buyer can buy twice. | count only ORDER_EXPIRED as expiry. | open | - | - |
| CR-11 | Major | Correctness | wt-client:src/components/ui/retry-soon.tsx:12 | - | The 'busy, retrying' pages retry automatically only once. | re-arm on every server render, e.g. | open | - | - |
| CR-12 | Major | Correctness | wt-client:src/app/[locale]/checkout/page.tsx:73 | - | A 429 from core on the checkout's event read shows the "cart is empty / browse events" state instead of the busy-and-retry page the change adds for the resume read (RVF-F25) and the event page (RV3… | when asApiError(e)?.status === 429, return BusyRetry with `withQuery('/…/checkout', sp)`, and keep `empty` for 404 only. | open | - | - |
| CR-13 | Major | Correctness | wt-client:src/features/event/api.ts:133 | - | CR-47's case redirect never fires for a mixed-case slug, and publicIds are not resolved either. | lower-case the URL slug before reading core, or record a core dependency for a case-insensitive, publicId-aware lookup. | open | - | - |
| CR-14 | Major | Correctness | wt-client:src/features/discovery/query.ts:43 | - | A repeated query key crashes the home page with a 500. | run every RawSearchParams value through `firstParam` from `@/lib/href` before parsing. | open | - | - |
| CR-15 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:851 | - | While the buyer edits a held order, the waiting-room pass banner comes back. | use `!liveHold` (order ?? | open | - | - |
| CR-16 | Major | Correctness | wt-client:src/app/[locale]/events/[slug]/page.tsx:66 | - | The manual "Try again now" link on the event busy page drops the query string (`?ref=`, `utm_*`, `?access=`). | build it with `withQuery(..., await searchParams)` like the movedSlug redirect a few lines below. | open | - | - |
| CR-17 | Major | Correctness | wt-client:src/app/[locale]/checkout/page.tsx:102 | - | A hold that lapsed and was opened through `held=1` (a reload, or "Pay" on the open-orders page) redirects with `expired=1`. | pass `expired=1` only when the URL had `canceled`, or add separate "your reservation expired" copy for the held case. | open | - | - |
| CR-18 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:549 | - | After a successful amend, a second Edit still shows "please enter these details again" even though the form now holds everything the buyer re-entered. | call `setResumedFromUrl(false)` in amendMutation.onSuccess, because the hold now matches the form. | open | - | - |
| CR-19 | Major | Correctness | wt-client:src/features/checkout/checkout-form.tsx:1361 | - | An amend that fails with 429 TOO_MANY_PENDING_ORDERS (scope buyer: the new e-mail already has the maximum number of holds) shows the pending-limit alert with "Back to event". | for amend errors, also render the previous-hold note or button next to the 429 notices. | open | - | - |
| CR-20 | Major | Maintainability | wt-client:src/features/checkout/lines.ts:33 | wt-client:CLAUDE.md:49 | Core's per-line limit of 100 is hard-coded twice in the storefront: as a literal `100` here and as `MAX_PER_LINE` in ticket-selector.tsx:58. | import MAX_PER_LINE in lines.ts and record a dependency for core to expose the limit (e.g. | open | - | - |
| CR-21 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:212 | - | If the event database can't be opened when WorkManager starts the process, the background upload ends for good and the offline admissions stay on the phone. | return RETRY for StorageUnavailable, ideally after one `sessionStore.retryStorage()` attempt (also worth calling from `onForeground`). | open | - | - |
| CR-22 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt:142 | - | A server ALLOWED that arrives just after access was lost is thrown away: no green screen, no sound, nothing logged, no overlay update. | block only the `Unreachable` → `decideOffline` path when the session is AccessLost, and still show or log an `Answered` verdict (online wins). | open | - | - |
| CR-23 | Major | Compatibility | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/access/AccessLostScreen.kt:113 | - | On a small phone or at a large font, the 'Delete everything and close' button on the access-lost screen can be pushed off-screen, leaving the phone stuck. | add `verticalScroll(rememberScrollState())` as StorageUnavailableScreen does, moving the weighted spacer/list inside, and check phone widths at large font (CloseEventDialog's unread branch has the … | open | - | - |
| CR-24 | Major | Correctness | wt-gate:api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt:151 | - | With `retryOnConnectionFailure(false)` on POST /scan, safe transparent retries are lost too, so more scans fall back to offline or 'can't verify'. | keep the no-replay rule only for failures after the request was sent. | open | - | - |
| CR-25 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:320 | - | After 'close anyway' or 'start clean', the store reports a loaded queue while its internal `loaded` flag is still false. | set `loaded = true` in `wipe()` (memory now equals the deleted database), or publish `SyncState(loaded = loaded)`. | open | - | - |
| CR-26 | Major | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt:320 | - | `reset()` commits the new event in memory before reading this phone's admissions, so a failed read can leave them out for the rest of the event. | read `localUses()` (and `meta()`) first, then clear memory and set `eventId`, following `restore()`'s read-then-commit pattern. | open | - | - |
| CR-27 | Major | Maintainability | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:74 | wt-gate:CLAUDE.md:72 | A new full screen (`StorageUnavailableScreen`) is added although the repo's CLAUDE.md allows five screens and one modal. | get the owner's approval recorded in GATE_APP_SPEC §9 before merging, or present the state within the existing screens or modal. | open | - | - |
| CR-28 | Major | Correctness | wt-admin:src/features/events/api/useScan.ts:21 | wt-admin:CLAUDE.md:46 | At the door, a scan that core actually answered with an error is shown as "CAN'T VERIFY: the scan didn't reach Passlify, check the connection, then rescan". | only use the can't-verify state for network errors, 5xx and status 0; for a 4xx `ApiError`, show `problemCopy(error)` (or let the central toast run) and don't offer Rescan. | open | - | - |
| CR-29 | Major | Correctness | wt-admin:src/features/events/tickets/TicketFormPage.tsx:448 | - | When editing a ticket type, clearing the min or max per order does not reset it to 1/10 as the new hint "1–100 tickets per order. | add minPerOrder/maxPerOrder to `unclearable` (or send 1/10 explicitly when emptied on edit), and only show 'Empty = 1 and 10' on create. | open | - | - |
| CR-30 | Major | Correctness | wt-admin:src/features/events/checkin/useCheckIn.ts:58 | - | On another event's check-in page, the previous event's "CAN'T VERIFY: don't let them in yet" panel stays on screen, and its Rescan scans the old event's ticket. | reset the check-in state when `eventId` changes (an effect calling `reset()`, or key the hook state by eventId). | open | - | - |
| CR-31 | Major | Correctness | wt-admin:src/features/events/checkin/useCheckIn.ts:125 | - | Once the operator closes the can't-verify panel (X), the camera silently ignores that ticket for the rest of the session: no sound, no verdict, no panel. | keep the Rescan affordance until the token is resolved, or give visible/audible feedback (re-show the failure panel) when a failed token is shown to the camera again. | open | - | - |
| CR-32 | Major | Correctness | wt-admin:src/features/events/setup/SetupSections.tsx:170 | - | On the event Details page, choosing "Uncategorized" for the type and saving keeps the old event type. | send an explicit clear for the event type, or record a DEP item and block or hint the impossible clear as was done for tickets and promo codes. | open | - | - |
| CR-33 | Major | Correctness | wt-admin:src/features/events/orders/OrderActivityParts.tsx:107 | - | Order history says "Buyer updated their details" even when an event-team member made the change. | read `param(e, 'by')` and use a team-specific title (e.g. | open | - | - |
| CR-34 | Major | Correctness | wt-admin:src/components/ui/date-time-field.tsx:121 | - | The same visible field state saves differently depending on typing order. | treat an empty date with a non-empty time as invalid in both paths (or clear the time box), or at least flag it in `badText`. | open | - | - |
| CR-35 | Major | Maintainability | wt-admin:src/features/events/orders/OrderDetailParts.tsx:424 | wt-admin:CLAUDE.md:45 | Convention: CLAUDE.md (passlify-admin-ui/CLAUDE.md, Rules) says "**Backend is the single source of truth** — no business logic (pricing/inventory/state) here." This change extends the client-side c… | render the figures/bounds core returns (DEP-037), or record the exception at the call site as the constitution requires. | open | - | - |
| CR-36 | Major | Correctness | wt-admin:src/features/events/api/useScan.ts:21 | wt-admin:CLAUDE.md:46 | Convention: CLAUDE.md (passlify-admin-ui/CLAUDE.md, Rules) says "handle `401/403/409` via the central error layer." `meta: { suppressToast: true }` makes `toastError` (src/lib/query.ts) return befo… | narrow the opt-out to transport/5xx failures (e.g. | open | - | - |
| CR-37 | Minor | Maintainability | wt-core:src/main/java/com/passlify/core/waitlist/WaitlistService.java:139 | - | The new `@PersistenceContext EntityManager em` field sits between `leave()`'s Javadoc and the method, so that Javadoc now documents the field and `leave()` has none. | move the field above the Javadoc, next to the other fields. | open | - | - |
| CR-38 | Minor | Maintainability | wt-client:src/features/checkout/ticket-selector.tsx:55 | - | The JSDoc for `capOf` ("Max units selectable for one ticket type: min(maxPerOrder, availableQuantity)") was left above the new `MAX_PER_LINE` doc block. | move it back directly above `capOf` and add MAX_PER_LINE to the formula. | open | - | - |
| CR-39 | Minor | Correctness | wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:338 | - | 'Close anyway', which wipes an unread queue that may hold unsynced scans, is offered after background retries even if the operator never tapped Try again. | count only operator-initiated reloads (`reload()` from the UI) toward `MAX_LOAD_FAILURES`, or say in the KDoc and strings that background attempts count. | open | - | - |
| CR-40 | Minor | Maintainability | wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:195 | - | Half of `closeEvent`'s documentation never reaches the IDE or Dokka. | merge both into one KDoc block. | open | - | - |

## Details

### CR-01 Editing a ticket type while it is on sale can silently undo concurrent reservations or releases.

- Location: wt-core:src/main/java/com/passlify/core/ticket/TicketTypeService.java:125
- Finder candidate: F1
- Graded: Blocker — data loss or corruption

**What goes wrong.** Editing a ticket type while it is on sale can silently undo concurrent reservations or releases. `update()` (touched here for CR-26) loads the type without a row lock and changes its fields, so Hibernate writes every column back, including the stale `sold_quantity`. The `@Version` check doesn't catch it because `reserve`/`release`/`oversell` are bulk JPQL updates that never bump the version.

Scenario: Organizer saves a description/price edit (t loaded with sold=10) → a checkout commits reserve (sold=11) → the edit commits UPDATE ... sold_quantity=10 WHERE version=v (passes) → the reservation is lost and the unit is sold again (oversell). `assertCanSetTotalQuantity` also checks the stale sold count.

**Evidence.** src/main/java/com/passlify/core/ticket/TicketTypeService.java:125
```
@Transactional
    public TicketType update(UUID ticketTypeId, UpdateTicketTypeRequest req) {
        TicketType t = loadOwned(ticketTypeId, EventCapability.CONFIGURE_TICKETS);
```

**Suggested fix.** mark `soldQuantity` `@Column(updatable = false)` (or use `@DynamicUpdate`), or load the row FOR UPDATE in `update()`; `WaitlistService.setWaitlistEnabled` and `TicketVatController` have the same problem.

### CR-02 An event-team member can end up with a buyer's order link token.

- Location: wt-core:src/main/java/com/passlify/core/payment/PaymentService.java:231
- Finder candidate: F2
- Graded: Blocker — a security exposure

**What goes wrong.** An event-team member can end up with a buyer's order link token. When no success URL is given and the order has no return URL, `defaultSuccessUrl` puts `buyerAccess.orderToken(order)` into the gateway success URL. `POST /orders/{id}/payment-session` is also open to the team (MANAGE_PAYMENTS), so a team member who starts and completes the payment is redirected with the buyer's token, which keeps working after they leave the team. This breaks the BuyerAccessGuard rule that the team never receives buyer link tokens.

Scenario: Collaborator with MANAGE_PAYMENTS calls payment-session without successUrl on an order with no returnUrl → pays → lands on /order/{id}?t=<buyer token> → after removal from the team still opens the order JSON and ticket QRs with that token.

**Evidence.** src/main/java/com/passlify/core/payment/PaymentService.java:231
```
*/
    private String defaultSuccessUrl(Order order) {
        if (order.getReturnUrl() != null) {
```

**Suggested fix.** skip the token (or use a token-less URL) when `BuyerAccessGuard.admittedAsTeam()` is true.

### CR-03 Any request for an event slug in a different case makes the real event page and its checkout answer 404 for 60 s on that server process.

- Location: wt-client:src/features/event/api.ts:116
- Finder candidate: F10
- Graded: Blocker — broken user-visible behaviour on a normal path

**What goes wrong.** Any request for an event slug in a different case makes the real event page and its checkout answer 404 for 60 s on that server process. Core's slug lookup is case-sensitive, so `Rock-Fest` gets a 404. The direct-read path then runs `knownSlugs.delete(lower)` and `notFound.set(lower, …)` with the lower-cased key, which removes the canonical `rock-fest` from the known set and stores a 404 for it; the next `rock-fest` request hits the `notFound.get(lower)` check at line 116 before any read.

Scenario: No waiting room is live. A visitor follows a mixed-case link `/en/events/Rock-Fest`, or requests `/en/checkout?e=ROCK-FEST&i=…`. isKnown('Rock-Fest') is false, so the read goes direct; core returns 404; the code deletes 'rock-fest' from the known set and records a 404 for it for 60 s. For the next 60 s every visitor to `/en/events/rock-fest` and its checkout gets notFound() / the empty cart without core being asked. Hitting the variant once a minute keeps the event offline, including during an on-sale.

**Evidence.** src/features/event/api.ts:116
```
const lower = slug.toLowerCase()
  if ((notFound.get(lower) ?? 0) > Date.now()) throw toApiError(404, undefined)
  const loaded = await readDirect(slug, !inVisitorRequest())
```

**Suggested fix.** key the 404 memory (and the delete) by the exact requested slug, or only store it under the lower-case key when `slug === slug.toLowerCase()`. Better still, lower-case the slug before reading core.

### CR-04 The checkout and amend body cap (RV3-F7/RV4-F3/RVF-F9) only applies when the request is rate limited.

- Location: wt-core:src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:135
- Finder candidate: F3
- Graded: Major — a real defect on a less common path (rate limiting off or exempt internal call)

**What goes wrong.** The checkout and amend body cap (RV3-F7/RV4-F3/RVF-F9) only applies when the request is rate limited. `CachedBodyRequest.of` runs only after a tier was assigned, so with `passlify.ratelimit.enabled=false`, or for a trusted internal call with no forwarded visitor (tier reset to null), an unbounded body reaches Jackson.

Scenario: Rate limiting disabled in an environment, or storefront server-side call without a visitor header → multi-MB checkout JSON is fully buffered and bound despite the documented 1 MiB cap.

**Evidence.** src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:135
```
}
        Tier tier = enabled ? classify(request.getMethod(), normalizedPath(rawPath)) : null;
        String ip = tier == null ? null : ClientIps.proxiedIp(request);
```

**Suggested fix.** enforce the cap for `POST /api/v1/orders` and `PATCH /orders/*/buyer` before the `tier == null` early return, or with a container or Spring max request size.

### CR-05 A legitimate large checkout can be rejected with 413.

- Location: wt-core:src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:253
- Finder candidate: F4
- Graded: Major — a real defect on a less common path (very large legal order)

**What goes wrong.** A legitimate large checkout can be rejected with 413. The 1 MiB cap is below what validation allows: up to 100 attendees per line and 2000-character answers on any number of organizer-defined fields. The RVF-F8 comment marks this as left open.

Scenario: Event with 6 per-attendee text fields; a 100-ticket school order with 2000-char answers ≈ 1.2 MB → 413 PAYLOAD_TOO_LARGE although every value passes validation.

**Evidence.** src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java:253
```
*/
    private static final int MAX_CHECKOUT_BODY = 1024 * 1024;
```

**Suggested fix.** compute the cap from the limits (lines × 100 × fields × 2000) or raise it, or bound the number of fields or the total answer size in `CheckoutValidator`.

### CR-06 The BUYER_DETAILS_UPDATED audit entry can misreport what changed.

- Location: wt-core:src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:97
- Finder candidate: F5
- Graded: Major — a real defect on a less common path

**What goes wrong.** The BUYER_DETAILS_UPDATED audit entry can misreport what changed. "attendees" is listed whenever attendees are sent, even if identical; an entry is written even when nothing changed; and a case-only e-mail change (`equalsIgnoreCase`, line 56) is saved but not listed. RVF-F12 says the entry names every part that changed.

Scenario: Buyer re-submits the same attendees → timeline says "attendees" changed; buyer changes Ana@x.rs → ana@x.rs → stored, audit lists nothing.

**Evidence.** src/main/java/com/passlify/core/order/OrderBuyerAmendService.java:97
```
if (!changed.contains("attendees")) {
                changed.add("attendees");
            }
```

**Suggested fix.** compare old and new attendee values, include e-mail changes by exact string, and skip the entry when `changed` is empty.

### CR-07 The rule for when a bank-transfer checkout needs an approved account (MANUAL provider, a priced line, no promo code) is written as a private method in `CheckoutService`, with a second inline check …

- Location: wt-core:src/main/java/com/passlify/core/order/CheckoutService.java:477
- Finder candidate: F6
- Rule: wt-core:CLAUDE.md:75
- Rule text: **Validation** lives in dedicated `XxxValidator` @Services, not inline in service methods.
- Graded: Major — a preference with no behavioural effect

**What goes wrong.** The rule for when a bank-transfer checkout needs an approved account (MANUAL provider, a priced line, no promo code) is written as a private method in `CheckoutService`, with a second inline check at line ~404. Only the lookup is delegated to `OrganizationValidator`.

Scenario: CLAUDE.md (repo root): "**Validation** lives in dedicated `XxxValidator` @Services, not inline in service methods."

**Evidence.** src/main/java/com/passlify/core/order/CheckoutService.java:477
```
*/
    private void rejectBankTransferWithoutApprovedAccount(Event event, List<CreateOrderRequest.Line> lines,
                                                          String promoCode) {
```

**Suggested fix.** move both checks into a validator method, as RVF-F15 did for the amend validation.

### CR-08 Retry timing mixes two clocks.

- Location: wt-core:src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java:221
- Finder candidate: F7
- Graded: Major — a real defect on a less common path (clock drift)

**What goes wrong.** Retry timing mixes two clocks. RVF-F13 moved the due check to the database clock (`next_attempt_at <= now()`), but `next_attempt_at` is still written from the JVM clock here and in `insert()`. If the app and database clocks drift, retry delays stretch or shrink, and new requests can look not yet due to the sweep.

Scenario: JVM clock 3 min ahead of Postgres → a request inserted after a dropped fast-path task (queue full) is not due for the sweep for ~3 extra minutes; each backoff is shifted the same way.

**Evidence.** src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java:221
```
jdbc.update("update fiscal_document_request set next_attempt_at = ? where id = ?",
                        Timestamp.from(Instant.now().plus(delay)), requestId);
                log.warn("Fiscal {} for order {} failed (attempt {}), retrying in {}", kind, orderId, attempts, delay, e);
```

**Suggested fix.** write `next_attempt_at` as `now() + interval` in SQL.

### CR-09 A guest-pass holder gets the wrong error when checkout is refused.

- Location: wt-core:src/main/java/com/passlify/core/registration/RegistrationGrantService.java:59
- Finder candidate: F9
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** A guest-pass holder gets the wrong error when checkout is refused. When no subject qualifies, `admitAny` always throws the first subject's refusal, which is the signed-in account's. A buyer whose guest-pass grant has expired or is for another tier is told "not approved yet" instead of the real reason.

Scenario: Signed-in buyer with no own grant opens checkout via a guest-pass e-mail link whose grant expired → 422 "Your registration for this event is not approved yet" instead of "Your approval to buy has expired; request again".

**Evidence.** src/main/java/com/passlify/core/registration/RegistrationGrantService.java:59
```
}
        throw first;
    }
```

**Suggested fix.** prefer the refusal of a subject that has a grant (expired or wrong tier) over "no grant".

### CR-10 A failed Edit/Save on an order that was paid in the meantime opens the "Time's up — we released your tickets" dialog and offers "Reserve again", so the buyer can buy twice.

- Location: wt-client:src/features/checkout/checkout-form.tsx:478
- Finder candidate: F11
- Graded: Major — a real defect on a less common path (concurrent)

**What goes wrong.** A failed Edit/Save on an order that was paid in the meantime opens the "Time's up — we released your tickets" dialog and offers "Reserve again", so the buyer can buy twice. `amendExpired` treats every 409 INVALID_STATE from PATCH /orders/{id}/buyer as an expired hold, but core sends INVALID_STATE for any status other than PENDING_PAYMENT, PAID included. The same blind spot is in paymentMutation.onError (line ~412): an INVALID_STATE for a PAID order shows core's raw English detail.

Scenario: The buyer comes back from the provider with canceled=1 while the webhook is late, so the page loads the order as PENDING_PAYMENT. The webhook then marks it PAID. The buyer clicks Edit, fixes a typo and saves. PATCH returns 409 INVALID_STATE (status PAID), amendExpired becomes true, and the time's-up dialog says the tickets were released. "Reserve again" calls createOrder and leads to a second order and a second payment for the same seats.

**Evidence.** src/features/checkout/checkout-form.tsx:478
```
const amendError = asApiError(amendMutation.error)
  const amendExpired = amendError?.code === 'ORDER_EXPIRED' || amendError?.code === 'INVALID_STATE'
  const serverPibError = orderError?.code === 'INVALID_PIB' || amendError?.code === 'INVALID_PIB'
```

**Suggested fix.** count only ORDER_EXPIRED as expiry. On INVALID_STATE, re-read the order: if it is PAID or refunded, go to orderPagePath(id, token); if EXPIRED or CANCELLED, show the dialog.

### CR-11 The 'busy, retrying' pages retry automatically only once.

- Location: wt-client:src/components/ui/retry-soon.tsx:12
- Finder candidate: F12
- Graded: Major — a real defect on a less common path (busy core)

**What goes wrong.** The 'busy, retrying' pages retry automatically only once. RetrySoon sets its timer in an effect keyed on `[seconds, router]`. After `router.refresh()`, a server that is still busy renders the same BusyRetry tree with the same `seconds`, so RetrySoon is not remounted and no new timer is set. This affects the event page (RV3-F28) and the checkout resume read (RVF-F25).

Scenario: During an on-sale core answers 429 on the event page with no retryAfterSeconds (so the fallback is 5) or a fixed Retry-After. EventBusy renders and RetrySoon refreshes after 5 s. Core is still busy, so the same EventBusy with seconds=5 comes back. The effect does not run again, and the page stays on "Trying again in 5 s…" until the visitor clicks the link by hand.

**Evidence.** src/components/ui/retry-soon.tsx:12
```
return () => window.clearTimeout(id)
  }, [seconds, router])
  return null
```

**Suggested fix.** re-arm on every server render, e.g. pass a per-render nonce or key from the server, or schedule a timer on each render without the deps guard.

### CR-12 A 429 from core on the checkout's event read shows the "cart is empty / browse events" state instead of the busy-and-retry page the change adds for the resume read (RVF-F25) and the event page (RV3…

- Location: wt-client:src/app/[locale]/checkout/page.tsx:73
- Finder candidate: F13
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** A 429 from core on the checkout's event read shows the "cart is empty / browse events" state instead of the busy-and-retry page the change adds for the resume read (RVF-F25) and the event page (RV3-F28). `catch { return empty }` swallows every error from fetchPublicEventDetail.

Scenario: During an on-sale the buyer reaches `/en/checkout?e=fest&i=…`, or a resume URL with `order=…&held=1`, while core rate-limits the event read. The page says the cart is empty and offers "Browse events". The selection or held order seems gone even though a reload seconds later would work.

**Evidence.** src/app/[locale]/checkout/page.tsx:73
```
} catch {
    return empty
  }
```

**Suggested fix.** when asApiError(e)?.status === 429, return BusyRetry with `withQuery('/…/checkout', sp)`, and keep `empty` for 404 only.

### CR-13 CR-47's case redirect never fires for a mixed-case slug, and publicIds are not resolved either.

- Location: wt-client:src/features/event/api.ts:133
- Finder candidate: F14
- Graded: Major — a real defect on a less common path

**What goes wrong.** CR-47's case redirect never fires for a mixed-case slug, and publicIds are not resolved either. `movedSlug` assumes core answers 200 with the canonical slug for those, but core's `GET /public/events/{slug}` matches the slug exactly and only follows retired-slug redirects. So `/en/events/Rock-Fest` still returns 404 instead of redirecting. The unit test mocks core returning `{slug:'rock-fest'}` for 'Rock-Fest', which hides this.

Scenario: A poster or social post links `/en/events/Rock-Fest`. The storefront reads 'Rock-Fest' and core returns 404, so the page shows not-found instead of a 307 to `/en/events/rock-fest`. Through the 404 memory it also triggers the 60 s outage described in the first finding.

**Evidence.** src/features/event/api.ts:133
```
*/
export function movedSlug(requested: string, event: Pick<PublicEventDetail, 'slug'>): string | null {
  return event.slug && event.slug !== requested ? event.slug : null
```

**Suggested fix.** lower-case the URL slug before reading core, or record a core dependency for a case-insensitive, publicId-aware lookup.

### CR-14 A repeated query key crashes the home page with a 500.

- Location: wt-client:src/features/discovery/query.ts:43
- Finder candidate: F15
- Graded: Major — a real defect on a less common path (repeated query key)

**What goes wrong.** A repeated query key crashes the home page with a 500. Next passes `string[]` for a repeated key, but parseFilters treats each value as a string. The new `parseRange` calls `v.split` after `v.includes('..')`, which on an array is Array.includes; the same bug already existed for `sp.q?.trim()`, `eventType` and `city`.

Scenario: GET `/en?when=..&when=thisWeekend`: `['..','thisWeekend'].includes('..')` is true, then `v.split` throws "v.split is not a function", and the home page renders the error boundary. `/en?q=a&q=b` already crashed the same way through `sp.q.trim`.

**Evidence.** src/features/discovery/query.ts:43
```
if (!v?.includes(RANGE_SEP)) return undefined
  const [from, to] = v.split(RANGE_SEP)
  return { from: from || undefined, to: to || undefined }
```

**Suggested fix.** run every RawSearchParams value through `firstParam` from `@/lib/href` before parsing.

### CR-15 While the buyer edits a held order, the waiting-room pass banner comes back.

- Location: wt-client:src/features/checkout/checkout-form.tsx:851
- Finder candidate: F16
- Graded: Major — a real defect on a less common path

**What goes wrong.** While the buyer edits a held order, the waiting-room pass banner comes back. If the pass has lapsed, it says "Your waiting-room pass has expired. Continuing takes you back to the queue.", which is false: the hold is kept and the amend needs no pass. Edit now sets `order` to null and keeps the hold in `previousHold`, but the PassTimer condition is still `waitingRoomPassExpiresAt && !order`.

Scenario: A waiting room is live and the buyer has a pass that runs 10 more minutes. They reserve, wait about 10 minutes on the review step with the hold still live, then click Edit. The red banner says their pass expired and continuing sends them back to the queue, so the buyer may give up the seats they hold.

**Evidence.** src/features/checkout/checkout-form.tsx:851
```
{/* WR-01: the pass only matters until the hold exists — after "Reserve" the hold timer takes over. */}
        {waitingRoomPassExpiresAt && !order ? <PassTimer expiresAt={waitingRoomPassExpiresAt} className="mb-4" /> : null}
```

**Suggested fix.** use `!liveHold` (order ?? previousHold) in that condition.

### CR-16 The manual "Try again now" link on the event busy page drops the query string (`?ref=`, `utm_*`, `?access=`).

- Location: wt-client:src/app/[locale]/events/[slug]/page.tsx:66
- Finder candidate: F17
- Graded: Major — a real defect on a less common path (busy core)

**What goes wrong.** The manual "Try again now" link on the event busy page drops the query string (`?ref=`, `utm_*`, `?access=`). That contradicts RV2-F26/F46, which the same file follows for the slug redirect. The href is built as `/${locale}/events/${encodeURIComponent(slug)}` without searchParams.

Scenario: A visitor lands on `/en/events/fest?ref=AFF1&utm_source=ig` while core returns 429. They click "Try again now" and load `/en/events/fest` with no ref or utm. The event-page visit beacon and any attribution not yet captured are lost.

**Evidence.** src/app/[locale]/events/[slug]/page.tsx:66
```
if (apiError?.status === 429) {
      return <EventBusy retryAfterSeconds={apiError.retryAfterSeconds ?? 5} href={`/${locale}/events/${encodeURIComponent(slug)}`} />
    }
```

**Suggested fix.** build it with `withQuery(..., await searchParams)` like the movedSlug redirect a few lines below.

### CR-17 A hold that lapsed and was opened through `held=1` (a reload, or "Pay" on the open-orders page) redirects with `expired=1`.

- Location: wt-client:src/app/[locale]/checkout/page.tsx:102
- Finder candidate: F18
- Graded: Major — a real defect on a less common path (lapsed hold)

**What goes wrong.** A hold that lapsed and was opened through `held=1` (a reload, or "Pay" on the open-orders page) redirects with `expired=1`. That renders the red "Payment not completed" alert even though the buyer never went to the payment step. `expired` is set for every lapsed resume, and CheckoutForm reuses `returnedUnpaid` and the `paymentNotCompleted*` copy for it.

Scenario: The buyer opens the open-orders page after their hold has lapsed and clicks "Pay" (`…&order=X&held=1`). The server sees the hold as lapsed and redirects to `?expired=1`. The checkout shows "Payment not completed — The payment wasn't completed and the reservation has ended", but no payment was ever tried.

**Evidence.** src/app/[locale]/checkout/page.tsx:102
```
// RV3-F31: a lapsed hold says so on the new checkout (`expired=1`) instead of silently starting over.
    const expired = target?.kind === 'lapsed' ? '1' : undefined
    redirect(withQuery(`/${locale}/checkout`, sp, { order: undefined, held: undefined, canceled: undefined, t: undefined, expired }))
```

**Suggested fix.** pass `expired=1` only when the URL had `canceled`, or add separate "your reservation expired" copy for the held case.

### CR-18 After a successful amend, a second Edit still shows "please enter these details again" even though the form now holds everything the buyer re-entered.

- Location: wt-client:src/features/checkout/checkout-form.tsx:549
- Finder candidate: F19
- Graded: Major — a real defect on a less common path

**What goes wrong.** After a successful amend, a second Edit still shows "please enter these details again" even though the form now holds everything the buyer re-entered. `resumedFromUrl` is set once when the hold is restored from the URL and is never cleared by `amendMutation.onSuccess`.

Scenario: The buyer resumes a COMPANY hold from the provider's cancel URL, clicks Edit, re-enters the company details and saves; the amend succeeds. They click Edit again and the reenter note still lists "company details", "answers" and "attendee names" as missing, although those fields are filled in.

**Evidence.** src/features/checkout/checkout-form.tsx:549
```
// RVF-F21: what a hold resumed from the URL cannot restore into the form (the order carries only the billing type).
  const reenter = resumedFromUrl
    ? ([
```

**Suggested fix.** call `setResumedFromUrl(false)` in amendMutation.onSuccess, because the hold now matches the form.

### CR-19 An amend that fails with 429 TOO_MANY_PENDING_ORDERS (scope buyer: the new e-mail already has the maximum number of holds) shows the pending-limit alert with "Back to event".

- Location: wt-client:src/features/checkout/checkout-form.tsx:1361
- Finder candidate: F20
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** An amend that fails with 429 TOO_MANY_PENDING_ORDERS (scope buyer: the new e-mail already has the maximum number of holds) shows the pending-limit alert with "Back to event". It has no "Back to your reservation" action and does not say the existing hold is unchanged. The 429 branch sends the error to renderOrderError, and the `previous-hold` alert with resumePreviousHold renders only when the status is not 429.

Scenario: While editing a held order, the buyer changes the e-mail to one that already has 3 unpaid holds. Core answers 429 TOO_MANY_PENDING_ORDERS with scope buyer. The page shows "You already hold the maximum unpaid orders" with links to leave the page, and the only way back to the hold is to retype the old e-mail.

**Evidence.** src/features/checkout/checkout-form.tsx:1361
```
no-longer-pending hold opens the "time's up" dialog (see `expired`); anything else keeps the hold. */}
                    {previousHold && amendError && !amendExpired && amendError.status === 429
                      ? renderOrderError(amendError, () => amendMutation.mutate(), amendMutation.isPending)
```

**Suggested fix.** for amend errors, also render the previous-hold note or button next to the 429 notices.

### CR-20 Core's per-line limit of 100 is hard-coded twice in the storefront: as a literal `100` here and as `MAX_PER_LINE` in ticket-selector.tsx:58.

- Location: wt-client:src/features/checkout/lines.ts:33
- Finder candidate: F21
- Rule: wt-client:CLAUDE.md:49
- Rule text: **Backend is the single source of truth** — no pricing/inventory/order/payment logic here.
- Graded: Major — a preference with no behavioural effect

**What goes wrong.** Core's per-line limit of 100 is hard-coded twice in the storefront: as a literal `100` here and as `MAX_PER_LINE` in ticket-selector.tsx:58. Both copies must be kept in sync with core's `CheckoutValidator.PLATFORM_MAX_PER_LINE`.

Scenario: This breaks the rule in CLAUDE.md (repo root): "**Backend is the single source of truth** — no pricing/inventory/order/payment logic here." If core raises the limit, the selector and checkout lines still cap at 100.

**Evidence.** src/features/checkout/lines.ts:33
```
if (lines.some((l) => l.ticketTypeId === tk.id)) continue
    const perOrder = Math.min(tk.maxPerOrder && tk.maxPerOrder > 0 ? tk.maxPerOrder : Infinity, 100) // core's per-line cap
    const stock = typeof tk.availableQuantity === 'number' ? tk.availableQuantity : Infinity
```

**Suggested fix.** import MAX_PER_LINE in lines.ts and record a dependency for core to expose the limit (e.g. on PublicTicketTypeDto), or rely on `maxPerOrder` alone.

### CR-21 If the event database can't be opened when WorkManager starts the process, the background upload ends for good and the offline admissions stay on the phone.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:212
- Finder candidate: F23
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** If the event database can't be opened when WorkManager starts the process, the background upload ends for good and the offline admissions stay on the phone. `syncInBackground` returns DONE for any session that isn't Open, including the new `GateSession.StorageUnavailable`, so the worker reports success, and nothing retries the open automatically.

Scenario: The phone has 12 queued offline admits. The process is killed, and WorkManager later wakes it when the network returns. The Keystore or I/O is briefly unavailable, so `SessionStore.restore()` sets StorageUnavailable. `syncInBackground` returns DONE, the work succeeds and is not rescheduled. The pending count stays 0 because the queue was never loaded, so nothing schedules it again. The 12 admissions never upload unless someone opens the app and taps Try again.

**Evidence.** app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:212
```
override suspend fun syncInBackground(): BackgroundSync {
        if (session.state.value !is GateSession.Open) return BackgroundSync.DONE
        if (!ensureLoaded()) return BackgroundSync.RETRY
```

**Suggested fix.** return RETRY for StorageUnavailable, ideally after one `sessionStore.retryStorage()` attempt (also worth calling from `onForeground`).

### CR-22 A server ALLOWED that arrives just after access was lost is thrown away: no green screen, no sound, nothing logged, no overlay update.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt:142
- Finder candidate: F24
- Graded: Major — a real defect on a less common path (concurrent)

**What goes wrong.** A server ALLOWED that arrives just after access was lost is thrown away: no green screen, no sound, nothing logged, no overlay update. The RV3-F4 guard returns from `askServer` for any session that is no longer Open, so it drops `ServerAnswer.Answered` as well as the offline fallback it was meant to block. The server has already marked the ticket USED.

Scenario: A scan is in flight. A concurrent manifest or batch call gets a 401, and `main.post` flips the session to AccessLost. The scan request had already been committed server-side and returns ALLOWED. The answer is dropped and the operator sees only the access-lost screen. The guest is turned away although the server recorded them as admitted, and a later scan anywhere says ALREADY_USED.

**Evidence.** app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt:142
```
// drop the answer, and above all no offline fallback (RV3-F4).
                if ((sessionStore.state.value as? GateSession.Open)?.event?.id != active.event.id) return@launch
                when (answer) {
```

**Suggested fix.** block only the `Unreachable` → `decideOffline` path when the session is AccessLost, and still show or log an `Answered` verdict (online wins). Keep dropping everything when the session is None (closed).

### CR-23 On a small phone or at a large font, the 'Delete everything and close' button on the access-lost screen can be pushed off-screen, leaving the phone stuck.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/access/AccessLostScreen.kt:113
- Finder candidate: F25
- Graded: Major — a real defect on a less common path (small screen, large font)

**What goes wrong.** On a small phone or at a large font, the 'Delete everything and close' button on the access-lost screen can be pushed off-screen, leaving the phone stuck. The screen's Column (line 80) doesn't scroll. This change adds the long not-loaded banner and the long unread warning above the two buttons, and the `weight(1f)` spacer can only shrink to 0. This is the same failure RV3-F3 fixed for StorageUnavailableScreen.

Scenario: A 640dp-tall phone at font scale 1.3 loses access while its queue is unreadable. The operator taps 'Close anyway'. The header, body, banner and roughly 6-line warning use up the height, so the confirm button is clipped and the event can never be closed.

**Evidence.** app/src/main/kotlin/com/passlify/gate/ui/access/AccessLostScreen.kt:113
```
if (!queueLoaded && confirming && canCloseUnread) {
            Text(com.passlify.gate.ui.close.unreadWarning(unsyncedHint), style = MaterialTheme.typography.bodySmall, color = PasslifyColors.Danger)
            Spacer(Modifier.height(10.dp))
```

**Suggested fix.** add `verticalScroll(rememberScrollState())` as StorageUnavailableScreen does, moving the weighted spacer/list inside, and check phone widths at large font (CloseEventDialog's unread branch has the same risk).

### CR-24 With `retryOnConnectionFailure(false)` on POST /scan, safe transparent retries are lost too, so more scans fall back to offline or 'can't verify'.

- Location: wt-gate:api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt:151
- Finder candidate: F26
- Graded: Major — a real defect on a less common path (dead connection)

**What goes wrong.** With `retryOnConnectionFailure(false)` on POST /scan, safe transparent retries are lost too, so more scans fall back to offline or 'can't verify'. OkHttp's retry also covers failures where the server never saw the request: a dead pooled socket on write, an HTTP/2 GOAWAY or REFUSED_STREAM on Caddy's h2 connection, or a connection shutdown. Those now go straight to NetworkError.

Scenario: Caddy reloads or idles out the shared h2 connection between guests. The next scan fails on the dead connection without retrying, so a valid guest gets a provisional offline admit, or 'can't verify' if the ticket isn't in the manifest yet.

**Evidence.** api/src/main/kotlin/com/passlify/gate/api/GateApiClient.kt:151
```
}
            val client = http.newBuilder().callTimeout(timeout).apply { if (!retry) retryOnConnectionFailure(false) }.build()
            val call = client.newCall(builder.build())
```

**Suggested fix.** keep the no-replay rule only for failures after the request was sent. Options are an interceptor or EventListener that retries when no request bytes were written, or a short keep-alive/ConnectionPool for the scan client.

### CR-25 After 'close anyway' or 'start clean', the store reports a loaded queue while its internal `loaded` flag is still false.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:320
- Finder candidate: F28
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** After 'close anyway' or 'start clean', the store reports a loaded queue while its internal `loaded` flag is still false. `wipe()` publishes `SyncState()` (default `loaded = true`, `loadFailures = 0`) but never resets the private flag. If the next event's first read fails, the dialog shows the normal Close button, `closeEvent()` → `reload()` returns false, and the tap silently does nothing.

Scenario: The operator closes event A with 'close anyway' and redeems event B. The first scan-log read on B's database fails. The UI shows loaded with 0 pending, and tapping Close does nothing, with no message.

**Evidence.** app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:320
```
}
        _state.value = SyncState()
    }
```

**Suggested fix.** set `loaded = true` in `wipe()` (memory now equals the deleted database), or publish `SyncState(loaded = loaded)`.

### CR-26 `reset()` commits the new event in memory before reading this phone's admissions, so a failed read can leave them out for the rest of the event.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt:320
- Finder candidate: F29
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** `reset()` commits the new event in memory before reading this phone's admissions, so a failed read can leave them out for the rest of the event. It runs `clearMemory()` and sets `eventId = newEventId`, then calls `dao.localUses()`. If that read throws, `refreshNow` reports a failed download, but the next poll sees `eventId` matching and never calls `reset()` again, so the overlay stays empty.

Scenario: `reset()` runs with this event's `local_use` rows present (the no-meta case the comment names). `localUses()` hits a transient I/O error. Later offline lookups don't see this phone's provisional admits, so the same ticket can be admitted offline a second time.

**Evidence.** app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt:320
```
clearMemory()
        eventId = newEventId
        // Whatever this phone admitted for this event stays in force (no meta: after an unreadable salt).
```

**Suggested fix.** read `localUses()` (and `meta()`) first, then clear memory and set `eventId`, following `restore()`'s read-then-commit pattern.

### CR-27 A new full screen (`StorageUnavailableScreen`) is added although the repo's CLAUDE.md allows five screens and one modal.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:74
- Finder candidate: F30
- Rule: wt-gate:CLAUDE.md:72
- Rule text: **Five screens and one modal.**
- Graded: Major — a preference with no behavioural effect

**What goes wrong.** A new full screen (`StorageUnavailableScreen`) is added although the repo's CLAUDE.md allows five screens and one modal. The code's own comment says the exception (CR-83 / Q-034) is still awaiting owner approval.

Scenario: Breaks the rule in wt-gate:CLAUDE.md: "**Five screens and one modal.** If a feature doesn't help someone get through a door, it doesn't belong here." The code adds `is GateSession.StorageUnavailable -> StorageUnavailableScreen(...)` and itself notes "owner approval pending, Q-034".

**Evidence.** app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:74
```
// GATE_APP_SPEC §9 (owner approval pending, Q-034) — RV3-F8.
        is GateSession.StorageUnavailable -> StorageUnavailableScreen(
            state = current,
```

**Suggested fix.** get the owner's approval recorded in GATE_APP_SPEC §9 before merging, or present the state within the existing screens or modal.

### CR-28 At the door, a scan that core actually answered with an error is shown as "CAN'T VERIFY: the scan didn't reach Passlify, check the connection, then rescan".

- Location: wt-admin:src/features/events/api/useScan.ts:21
- Finder candidate: F32
- Rule: wt-admin:CLAUDE.md:46
- Rule text: handle `401/403/409` via the central error layer
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** At the door, a scan that core actually answered with an error is shown as "CAN'T VERIFY: the scan didn't reach Passlify, check the connection, then rescan". Core's reason is lost because `meta: { suppressToast: true }` removes the global toast, and `useCheckIn`'s `onError` (useCheckIn.ts:110) treats every error, 400/403/404 included, as a transport failure.

Scenario: The device's saved gate is deleted or deactivated by another admin. Every `POST /scan` now gets 400 "Unknown gate for this event" from `ScanService.resolveGate`. The operator sees CAN'T VERIFY / check the connection, presses Rescan, gets the same result forever, and never learns the gate is the cause. The same happens with 403 when the SCAN permission is revoked.

**Evidence.** src/features/events/api/useScan.ts:21
```
// RVF-F42: a scan without a verdict is shown as "can't verify" in the check-in panel, not as a toast per retry.
    meta: { suppressToast: true },
    /** `gateId` = a registered gate; else `gate` (a name — the backend registers unknown names). */
```

**Suggested fix.** only use the can't-verify state for network errors, 5xx and status 0; for a 4xx `ApiError`, show `problemCopy(error)` (or let the central toast run) and don't offer Rescan.

### CR-29 When editing a ticket type, clearing the min or max per order does not reset it to 1/10 as the new hint "1–100 tickets per order.

- Location: wt-admin:src/features/events/tickets/TicketFormPage.tsx:448
- Finder candidate: F33
- Graded: Major — a real defect on a less common path

**What goes wrong.** When editing a ticket type, clearing the min or max per order does not reset it to 1/10 as the new hint "1–100 tickets per order. Empty = 1 and 10." says. Core keeps the saved value (`req.maxPerOrder() != null ? … : t.getMaxPerOrder()`), but the client check (line 88) assumes 10, and `unclearable()` (line 120) does not list minPerOrder/maxPerOrder.

Scenario: A ticket is saved with min=2, max=4. The organizer sets min=8 and clears max. The client validates max as the default 10 (≥ 8) and saves. Core keeps max=4, so `validatePerOrderLimits(8,4)` answers 422. If the organizer only clears max, the save 'succeeds' but the limit silently stays 4.

**Evidence.** src/features/events/tickets/TicketFormPage.tsx:448
```
<Section title={t('tickets.v2.perOrder')}>
                <Field id="tt-min" label={t('tickets.v2.simple.perOrderRange')} hint={t('tickets.v2.perOrderRangeHint', { max: PER_ORDER_MAX })} error={err.minPerOrder?.message ?? err.maxPerOrder?.message}>
                  <div className="grid grid-cols-2 gap-2">
```

**Suggested fix.** add minPerOrder/maxPerOrder to `unclearable` (or send 1/10 explicitly when emptied on edit), and only show 'Empty = 1 and 10' on create.

### CR-30 On another event's check-in page, the previous event's "CAN'T VERIFY: don't let them in yet" panel stays on screen, and its Rescan scans the old event's ticket.

- Location: wt-admin:src/features/events/checkin/useCheckIn.ts:58
- Finder candidate: F34
- Graded: Major — a real defect on a less common path

**What goes wrong.** On another event's check-in page, the previous event's "CAN'T VERIFY: don't let them in yet" panel stays on screen, and its Rescan scans the old event's ticket. CR-33 explicitly supports switching events in the same mount, but the new `failure` state and `failedRef` (and `last`, `log`, `seenRef`) are never cleared when `eventId` changes.

Scenario: At event A a scan fails and the failure panel for token T_A shows. The operator switches to /events/B/check-in, and the component stays mounted. B shows A's can't-verify panel. Rescan calls `submit(T_A, {manual:true})`, which posts T_A for event B and shows a red wrong-event refusal. B's header also counts A's device scans.

**Evidence.** src/features/events/checkin/useCheckIn.ts:58
```
const [cooldown, setCooldown] = useState(false)
  const [failure, setFailure] = useState<CheckInFailure | null>(null)
```

**Suggested fix.** reset the check-in state when `eventId` changes (an effect calling `reset()`, or key the hook state by eventId).

### CR-31 Once the operator closes the can't-verify panel (X), the camera silently ignores that ticket for the rest of the session: no sound, no verdict, no panel.

- Location: wt-admin:src/features/events/checkin/useCheckIn.ts:125
- Finder candidate: F35
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** Once the operator closes the can't-verify panel (X), the camera silently ignores that ticket for the rest of the session: no sound, no verdict, no panel. `dismiss()` clears `failure`, which held the only Rescan button, but leaves the token in `failedRef`, and `submit` returns false for failed tokens from the camera (line 76).

Scenario: A network blip makes ticket T fail. The operator taps X and asks the guest to hold the QR up again. `onDetected(T)` returns false every frame and nothing happens. The camera looks frozen for this guest, and the only way through is typing the printed serial.

**Evidence.** src/features/events/checkin/useCheckIn.ts:125
```
/** Hide the current verdict (auto-dismiss) without clearing the log. */
  const dismiss = useCallback(() => {
    setLast(null)
```

**Suggested fix.** keep the Rescan affordance until the token is resolved, or give visible/audible feedback (re-show the failure panel) when a failed token is shown to the camera again.

### CR-32 On the event Details page, choosing "Uncategorized" for the type and saving keeps the old event type.

- Location: wt-admin:src/features/events/setup/SetupSections.tsx:170
- Finder candidate: F36
- Graded: Major — a real defect on a less common path (empty)

**What goes wrong.** On the event Details page, choosing "Uncategorized" for the type and saving keeps the old event type. `eventTypeId: v.eventTypeId || undefined` sends null, and core's PATCH only applies non-null values (`if (req.eventTypeId() != null)`). This is the same CR-07 problem this change fixed for `descriptionHtml` in the same `toPatch`, and an emptied `currency` is also kept.

Scenario: Event typed 'Concert' → organizer picks 'Uncategorized' → Save shows success → reload shows 'Concert' again.

**Evidence.** src/features/events/setup/SetupSections.tsx:170
```
name: v.name.trim(),
      eventTypeId: v.eventTypeId || undefined,
      tags: csvToList(v.tags),
```

**Suggested fix.** send an explicit clear for the event type, or record a DEP item and block or hint the impossible clear as was done for tickets and promo codes.

### CR-33 Order history says "Buyer updated their details" even when an event-team member made the change.

- Location: wt-admin:src/features/events/orders/OrderActivityParts.tsx:107
- Finder candidate: F37
- Graded: Major — a real defect on a less common path

**What goes wrong.** Order history says "Buyer updated their details" even when an event-team member made the change. Core sends `params.by = BUYER | TEAM` (RVF-F12, `OrderBuyerAmendService`), but `present()` ignores it, so the title contradicts the actor name shown next to it.

Scenario: Team member Marko fixes a buyer's e-mail. The timeline shows 'Buyer updated their details · Marko'. That is a misattributed audit entry.

**Evidence.** src/features/events/orders/OrderActivityParts.tsx:107
```
// DEP-042: the buyer amended their unpaid hold (PATCH /orders/{id}/buyer); `fields` = what changed.
      if (e.code === 'order.buyer_details_updated') return { icon: <UserPen />, tone: 'info', title: t('ordersV2.timeline.buyerDetailsUpdated') }
      // DEP-034 (CR-17): a refused payment the bank reversed — nothing was captured, nothing to refund.
```

**Suggested fix.** read `param(e, 'by')` and use a team-specific title (e.g. ordersV2.timeline.buyerDetailsUpdatedByTeam) when it is TEAM.

### CR-34 The same visible field state saves differently depending on typing order.

- Location: wt-admin:src/components/ui/date-time-field.tsx:121
- Finder candidate: F38
- Graded: Major — a real defect on a less common path (empty)

**What goes wrong.** The same visible field state saves differently depending on typing order. If the date is cleared while a time is in the box, the field emits '' (no value) with no message (RVF-F43). If the time is typed after the date was cleared, it emits `INVALID_DATE_TIME` (RV2-F27). An optional field (ticket sales end, promo validity, doors) can therefore be saved as 'none' while '21:30' is still visible.

Scenario: Creating a ticket, the organizer clears the sales-end date to retype it, gets distracted and saves. Sales end is saved as none even though '__.__.____ 21:30' is on screen, and no error is shown.

**Evidence.** src/components/ui/date-time-field.tsx:121
```
// RV2-F27: a time typed with no date is not "no value" either (see `timeWithoutDate`).
    if (!dateStr.trim()) return emit('')
    const date = parseDateText(dateStr)
```

**Suggested fix.** treat an empty date with a non-empty time as invalid in both paths (or clear the time box), or at least flag it in `badText`.

### CR-35 Convention: CLAUDE.md (passlify-admin-ui/CLAUDE.md, Rules) says "**Backend is the single source of truth** — no business logic (pricing/inventory/state) here." This change extends the client-side c…

- Location: wt-admin:src/features/events/orders/OrderDetailParts.tsx:424
- Finder candidate: F39
- Rule: wt-admin:CLAUDE.md:45
- Rule text: **Backend is the single source of truth** — no business logic (pricing/inventory/state) here.
- Graded: Major — a preference with no behavioural effect

**What goes wrong.** Convention: CLAUDE.md (passlify-admin-ui/CLAUDE.md, Rules) says "**Backend is the single source of truth** — no business logic (pricing/inventory/state) here." This change extends the client-side copy of core's refund cap (`keptFeeMinor`, now with the RV2-F29 parked-payment exception) and uses it to block refunds and word the hint. It also hard-codes core's per-order bound as `PER_ORDER_MAX = 100` (TicketFormPage.tsx:44).

Scenario: Breaks the CLAUDE.md rule "Backend is the single source of truth — no business logic (pricing/inventory/state) here": refund-cap pricing rules and ticket-limit validation are re-implemented in the console, so the UI can drift from core.

**Evidence.** src/features/events/orders/OrderDetailParts.tsx:424
```
// RV2-F29: a parked payment is always refunded in full by core — no fee is kept and there is no cap to state.
  const keptFeeMinor = parked.required || order.eventStatus === 'CANCELLED' ? 0 : (order.fees?.buyerFeeMinor ?? 0)
  const refundableMinor = (order.totalMinor ?? 0) - keptFeeMinor
```

**Suggested fix.** render the figures/bounds core returns (DEP-037), or record the exception at the call site as the constitution requires.

### CR-36 Convention: CLAUDE.md (passlify-admin-ui/CLAUDE.md, Rules) says "handle `401/403/409` via the central error layer." `meta: { suppressToast: true }` makes `toastError` (src/lib/query.ts) return befo…

- Location: wt-admin:src/features/events/api/useScan.ts:21
- Finder candidate: F40
- Rule: wt-admin:CLAUDE.md:46
- Rule text: handle `401/403/409` via the central error layer
- Graded: Major — a real defect on a less common path (error)

**What goes wrong.** Convention: CLAUDE.md (passlify-admin-ui/CLAUDE.md, Rules) says "handle `401/403/409` via the central error layer." `meta: { suppressToast: true }` makes `toastError` (src/lib/query.ts) return before any status handling, so 401/403/409 from `POST /scan` bypass the central layer entirely.

Scenario: Breaks the CLAUDE.md rule "handle 401/403/409 via the central error layer": a 403 or 409 on scan is rendered only as the local can't-verify panel.

**Evidence.** src/features/events/api/useScan.ts:21
```
// RVF-F42: a scan without a verdict is shown as "can't verify" in the check-in panel, not as a toast per retry.
    meta: { suppressToast: true },
    /** `gateId` = a registered gate; else `gate` (a name — the backend registers unknown names). */
```

**Suggested fix.** narrow the opt-out to transport/5xx failures (e.g. a `suppressTransportToast` flag) so that 401/403/409 still go through the central error layer.

### CR-37 The new `@PersistenceContext EntityManager em` field sits between `leave()`'s Javadoc and the method, so that Javadoc now documents the field and `leave()` has none.

- Location: wt-core:src/main/java/com/passlify/core/waitlist/WaitlistService.java:139
- Finder candidate: F8
- Graded: Minor — readability

**What goes wrong.** The new `@PersistenceContext EntityManager em` field sits between `leave()`'s Javadoc and the method, so that Javadoc now documents the field and `leave()` has none.

Scenario: Generated docs/IDE show the B8 'holder leaves the waitlist' description on `em`, and none on `leave()`.

**Evidence.** src/main/java/com/passlify/core/waitlist/WaitlistService.java:139
```
*/
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager em;
```

**Suggested fix.** move the field above the Javadoc, next to the other fields.

### CR-38 The JSDoc for `capOf` ("Max units selectable for one ticket type: min(maxPerOrder, availableQuantity)") was left above the new `MAX_PER_LINE` doc block.

- Location: wt-client:src/features/checkout/ticket-selector.tsx:55
- Finder candidate: F22
- Graded: Minor — readability

**What goes wrong.** The JSDoc for `capOf` ("Max units selectable for one ticket type: min(maxPerOrder, availableQuantity)") was left above the new `MAX_PER_LINE` doc block. It is now orphaned, and its formula no longer mentions the new limit of 100.

Scenario: No runtime effect. IDE hover on capOf shows no doc, and the comment misstates the cap as min(maxPerOrder, availableQuantity) without the 100 limit.

**Evidence.** src/features/checkout/ticket-selector.tsx:55
```
/** Max units selectable for one ticket type: min(maxPerOrder, availableQuantity).
 *  `availableQuantity == null` means unlimited inventory (→ Infinity). */
```

**Suggested fix.** move it back directly above `capOf` and add MAX_PER_LINE to the formula.

### CR-39 'Close anyway', which wipes an unread queue that may hold unsynced scans, is offered after background retries even if the operator never tapped Try again.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:338
- Finder candidate: F27
- Graded: Minor — a preference with no behavioural effect

**What goes wrong.** 'Close anyway', which wipes an unread queue that may hold unsynced scans, is offered after background retries even if the operator never tapped Try again. `loadFailures` goes up on every failed `ensureLoaded()`: the 30 s periodic tick, every `syncNow`/`startSync`, every session emission, and the close dialog's or access-lost screen's LaunchedEffect.

Scenario: The queue read keeps failing for about a minute in the background. The operator opens the close dialog and is immediately offered 'Close anyway', with a warning that relies on a possibly stale 'at least N' hint, after zero manual retries.

**Evidence.** app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt:338
```
val hint = runCatching { storage.unsyncedHint() }.getOrNull()
                _state.update { it.copy(loadFailures = it.loadFailures + 1, unsyncedHint = hint) }
                return false
```

**Suggested fix.** count only operator-initiated reloads (`reload()` from the UI) toward `MAX_LOAD_FAILURES`, or say in the KDoc and strings that background attempts count.

### CR-40 Half of `closeEvent`'s documentation never reaches the IDE or Dokka.

- Location: wt-gate:app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:195
- Finder candidate: F31
- Graded: Minor — readability

**What goes wrong.** Half of `closeEvent`'s documentation never reaches the IDE or Dokka. Two KDoc blocks sit back to back above the function, and Kotlin attaches only the last, so the description of `POST /gate/close` and the immediate local wipe is dropped.

Scenario: Hovering over `closeEvent` shows only the `[anyway]` paragraph and never mentions the server close or the local wipe.

**Evidence.** app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt:195
```
/**
     * Ends the device's session server-side (`POST /gate/close` — best effort, in the background)
     * and wipes everything local **now**. The code can never be redeemed again; the next start asks
```

**Suggested fix.** merge both into one KDoc block.

## Reviewed

| Repository | Remote | Path | Branch | Base | Head | Fingerprint |
|---|---|---|---|---|---|---|
| wt-core | https://github.com/cune7/passlify-core-service.git | . | fix/review-baseline-core | 3948e24b4ff25c78457a55aaa8464a05a6daac23 | 08a7f18586bbf63d0300cdf1b4fac90bdf0b02da | sha256:4d4e05f570430dd5091062088545dd67e8d57719e259412b2813484b7b23e037 |
| wt-client | https://github.com/cune7/passlify-client-ui.git | ../wt-client | fix/review-baseline-client | 42fc4eb2bcaa390450d73f611a6b0293bae67a46 | f9c659a6105cbf5664029fa77dae58926e3bbe50 | sha256:09d8ec91a76c031412e56dab410af47fca0cc15bf4e70cba28e39691c2dec20c |
| wt-gate | https://github.com/cune7/passlify-gate-app.git | ../wt-gate | fix/review-baseline-gate | 8fc5779711ab21492bd44b3c40e52bbb636656e0 | 30af67deaab8bc28226058f7de008fa68f6e2339 | sha256:1bc2f06c36088230632c67f4b40c26f8f4ff24212946060f5a9fe7bcce07e6e9 |
| wt-admin | https://github.com/cune7/passlify-admin-ui.git | ../wt-admin | fix/review-baseline-admin | 8982f7f035dcffa26b260c48aca5e1d18704ec57 | f040ac4753ed0676a769ff13592850283bf294db | sha256:e1012e4c84507f53cfe5b876d54a254274381619a175e03408a4db8e0728ce1a |

- Excluded: none
- Reviewer: opus requested, claude-opus-5-5 ran; effort xhigh
- Finder candidates: 40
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
| wt-core | specs/001-review-baseline-core/tasks.md | aca2ea891aa6c0030b201c9978456fce3b579394 |
| wt-core | src/main/java/com/passlify/core/access/BuyerAccessConfig.java | 5b3bbdb75e237f1db83278c70f0227897c00233b |
| wt-core | src/main/java/com/passlify/core/boxoffice/BoxOfficeService.java | a0aa6933c74e16adb224b4f4010f14f4dac4ef42 |
| wt-core | src/main/java/com/passlify/core/common/error/GlobalExceptionHandler.java | 45b7e24017e98e515adde40a9366a5bf80d479ae |
| wt-core | src/main/java/com/passlify/core/common/ratelimit/RateLimitFilter.java | 7a08b041c5574ae3cb4a0125fbb0047bfe885a7e |
| wt-core | src/main/java/com/passlify/core/config/SecurityConfig.java | f40a95ed44583367e25fa524ecc2ed38d90002e9 |
| wt-core | src/main/java/com/passlify/core/event/EventPublicationReadinessValidator.java | cf5d01d81138d76db44c31ee635c36782b30d080 |
| wt-core | src/main/java/com/passlify/core/event/EventValidator.java | 67c818347868b0b0b83e6e60d9abc12ad70daa99 |
| wt-core | src/main/java/com/passlify/core/event/PublicEventController.java | 6b8c6b1dc616daec283bcda53a9c8045c9dfbeb0 |
| wt-core | src/main/java/com/passlify/core/event/dto/PublicTicketTypeDto.java | be4b544b23ea048ce74ab27110a3de7a767c1f46 |
| wt-core | src/main/java/com/passlify/core/invoicing/FiscalDocumentListener.java | c6416c0fe9c6d9030d52d6244ee488ca05f9b04d |
| wt-core | src/main/java/com/passlify/core/invoicing/FiscalDocumentQueue.java | 3f990237657e95d4b6269de68135ad2d5f784389 |
| wt-core | src/main/java/com/passlify/core/invoicing/FiscalDocumentRequested.java | 154810c0b0d099467d31d91c18d89eb83eed63ca |
| wt-core | src/main/java/com/passlify/core/order/CheckoutService.java | 972f34aa1d3c7990ac589f640703f6b674f28cd0 |
| wt-core | src/main/java/com/passlify/core/order/CheckoutValidator.java | 4f86cf616c630e49ae4c1453622196bfc00c781e |
| wt-core | src/main/java/com/passlify/core/order/OrderAmendValidator.java | ff092e4699b3ff47d8d979e3d0b465376aeb536e |
| wt-core | src/main/java/com/passlify/core/order/OrderBuyerAmendService.java | d6cd3c453f9b345dbb3f4dee18b9b8694a8783da |
| wt-core | src/main/java/com/passlify/core/order/OrderController.java | c1ec2fc27877bdf90b9bf2f2e2d4b0efb4f24d16 |
| wt-core | src/main/java/com/passlify/core/order/ReservationExpiryService.java | 2deb6ed62d50bf4b1567ec146145a021e1e2dd02 |
| wt-core | src/main/java/com/passlify/core/order/dto/OrderActivityResponse.java | c334eb2fe5acff1657e14322e0d836a7a0fc6e97 |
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
| wt-core | src/main/java/com/passlify/core/registration/RegistrationRequestRepository.java | 476fdcb1e3ff851075581bff536dace63f86ac5f |
| wt-core | src/main/java/com/passlify/core/registration/RegistrationRequestService.java | c93d80a851dc29699f513f402866ceea5a51055b |
| wt-core | src/main/java/com/passlify/core/ticket/TicketTypeRepository.java | 247e9c3afacc5c2663339b36de3cbab5b84313b2 |
| wt-core | src/main/java/com/passlify/core/ticket/TicketTypeService.java | be8645381737984f2921ab559d102a75a222d195 |
| wt-core | src/main/java/com/passlify/core/ticket/TicketTypeValidator.java | 19e7dff362cf54c0db45135c8034257aae120344 |
| wt-core | src/main/java/com/passlify/core/waitlist/WaitlistEntryRepository.java | b8b3023c92462b7d7843a8555290cdcba2884037 |
| wt-core | src/main/java/com/passlify/core/waitlist/WaitlistService.java | 26509e63c223aee2b8826cb40150bcc641222ec4 |
| wt-core | src/main/resources/application.yml | 2aa125a43322b45a23556e7b2d0c2b05bd9c4c14 |
| wt-core | src/main/resources/db/migration/V91__organization_approved_bank_details.sql | 721c909e294375d5abaa1e06a262d4c577e0e3e7 |
| wt-core | src/main/resources/db/migration/V92__approval_tickets_sold_quantity_backfill.sql | 1e0ba2d3108b0995600f7621ee55a941104b53c7 |
| wt-core | src/main/resources/db/migration/V93__restore_lapsed_approval_grants.sql | fea664d1db257acd8a9eb945f351559e36ffe965 |
| wt-core | src/main/resources/db/migration/V94__registration_request_converted_order_index.sql | 8f2518d4071ebea4f0596df683fc37f44e399233 |
| wt-core | src/main/resources/db/migration/V95__fiscal_document_request.sql | 055be116324c67a519329b4ee2790371cdaa05d9 |
| wt-core | src/main/resources/db/migration/V96__ticket_type_per_order_platform_max.sql | 1c41e0a556a954fb8373ac0e2fba0fb320d00495 |
| wt-core | src/test/java/com/passlify/core/boxoffice/BoxOfficeIntegrationTest.java | 46a635b764af149f42fbdc54a87235f4d7f1042f |
| wt-core | src/test/java/com/passlify/core/common/ratelimit/RateLimitIntegrationTest.java | 55eeda5028cf59b332a7f5b0d48ad201011cf296 |
| wt-core | src/test/java/com/passlify/core/dashboard/AdminAnalyticsIntegrationTest.java | 12702a203a18824d05a47d9f04e0ebe7a3561663 |
| wt-core | src/test/java/com/passlify/core/fees/BuyerFeesIntegrationTest.java | 52613d9f353869424cc2f8672975946eb1b7ba6e |
| wt-core | src/test/java/com/passlify/core/invoicing/DocumentIssuanceIntegrationTest.java | 96f3dda086275719086b83ed80fe923b84329a22 |
| wt-core | src/test/java/com/passlify/core/invoicing/FiscalDocumentQueueIntegrationTest.java | c58ba60b64a99c288b919e50fa07cbf5a939651f |
| wt-core | src/test/java/com/passlify/core/notification/InAppNotificationIntegrationTest.java | ed5e3dca1e20d34b4246631efdb4a5ad12301ea0 |
| wt-core | src/test/java/com/passlify/core/order/AmendHoldIntegrationTest.java | a24848e9b36e8fc7c4d6ba98c8f368a181e032e5 |
| wt-core | src/test/java/com/passlify/core/order/CheckoutLimitsIntegrationTest.java | f7358ec851b4b0a5da4bbc4eebda455720020095 |
| wt-core | src/test/java/com/passlify/core/order/CheckoutWaitingRoomBypassTest.java | ff5621f781b6c69f5f7afe6ba66883886772934b |
| wt-core | src/test/java/com/passlify/core/order/OrderBuyerViewIntegrationTest.java | d5af5c617cda60a61aa60fea8ac0d89f705cf640 |
| wt-core | src/test/java/com/passlify/core/payment/BestEffortInvoicingIntegrationTest.java | f772049ee02055ca528b3a18b0b4dd9a5d415220 |
| wt-core | src/test/java/com/passlify/core/payment/ManualPaymentIntegrationTest.java | 74d396154ef62237af2fb407762436a0352b43ea |
| wt-core | src/test/java/com/passlify/core/payment/PaymentConcurrencyIntegrationTest.java | d5f0408afa170bb859b36fa1cc27dc5699a26a42 |
| wt-core | src/test/java/com/passlify/core/payment/PaymentIntegrityIntegrationTest.java | aad0024af62795b419080f6d8dcf45417ee5b2eb |
| wt-core | src/test/java/com/passlify/core/payment/PaymentValidatorTest.java | 6224f651634bbb6d0b54d6c98e61847941c28138 |
| wt-core | src/test/java/com/passlify/core/payment/gateway/RaiffeisenNotifyIntegrationTest.java | 5f7aec559a3428976840745e6be015d78d909f27 |
| wt-core | src/test/java/com/passlify/core/promo/PromoCodeRulesIntegrationTest.java | ca760ed26c32ab1e046bc499354997d4ebbe6a5e |
| wt-core | src/test/java/com/passlify/core/registration/ApprovalDataFixMigrationsIntegrationTest.java | d313a6fe09344a2419b9dbc397f99c500d60ac2b |
| wt-core | src/test/java/com/passlify/core/registration/RegistrationApprovalIntegrationTest.java | 471bc0b14494f9c507791c555b4be72d32760889 |
| wt-core | src/test/java/com/passlify/core/support/AbstractIntegrationTest.java | b806721a3680512902ff488b7566bf8d06ad94a6 |
| wt-core | src/test/java/com/passlify/core/support/EventFixtures.java | 43f5e3699895e139cd3b1306c448ddd8336ee8be |
| wt-core | src/test/java/com/passlify/core/support/FiscalDocuments.java | f0ed549e2ebd447ce8280f432466242091a3f955 |
| wt-core | src/test/java/com/passlify/core/ticket/TicketTypeLifecycleIntegrationTest.java | 81e4978630a1ed4937a187f7b17595c3a8b365ef |
| wt-core | src/test/java/com/passlify/core/waitlist/WaitlistIntegrationTest.java | a15df7d8376cbd16069c12b7d99fbec45aa0fbfc |
| wt-client | specs/001-review-baseline-client/analyze.md | 0ea3ad911b677b4a0fa7f8c0ad7894a3b2356dcc |
| wt-client | specs/001-review-baseline-client/checklists/requirements.md | ad75ebfe2c74658e55de4aa36eacf96966f76c83 |
| wt-client | specs/001-review-baseline-client/plan.md | 7af939606a3033ff5bdcfa4fed61c14c555db5a5 |
| wt-client | specs/001-review-baseline-client/spec.md | ba1106eaf25ac48ac190c76b7eb2eae0ecc44f62 |
| wt-client | specs/001-review-baseline-client/tasks.md | 2838c21291f66305d9bdacfccf580682ba74eec0 |
| wt-client | src/api/bff.test.ts | 85f401a8f20054409b06ca35c59f1d8319637ee0 |
| wt-client | src/api/bff.ts | 0fd0cf62718a5cb488aa4a3f5430d16e8e7dacac |
| wt-client | src/api/client.ssr.test.ts | 2d12b876486fdc600d6de11a8d99cad127bf580f |
| wt-client | src/api/client.ts | debfb6c9d6fd4fddda8d29993d473e37cc76f280 |
| wt-client | src/api/internal-headers.ts | 4f056eb35e68d23288897bf5baec13aac9878b23 |
| wt-client | src/api/schema.d.ts | 68c491a9e74321da990719242061403ef4e63268 |
| wt-client | src/api/ssr-context.ts | 9b35700f9662854d683f32a626b8a683ba8a387e |
| wt-client | src/app/[locale]/checkout/page.test.tsx | 6445ded25eb245da4f5000459a00567ab7e10904 |
| wt-client | src/app/[locale]/checkout/page.tsx | 9e3126d1f2bf27b24a1d0edac670bbf642ebe65b |
| wt-client | src/app/[locale]/events/[slug]/page.test.tsx | c9aa0f334e747a399b73092b6f11b11ed383d708 |
| wt-client | src/app/[locale]/events/[slug]/page.tsx | 048b2990cd6e3c19c2dbae6d8701d97a090f0a88 |
| wt-client | src/app/[locale]/gate/[code]/page.tsx | 2592a9ae07acf41e33d4c8b3d4aa9e038870922b |
| wt-client | src/app/api/bff/[...path]/route.test.ts | bd751d8694211d1b905c971927c5af00fd32339b |
| wt-client | src/app/api/bff/[...path]/route.ts | 731828553de1625d650664614ad91695da2a9494 |
| wt-client | src/app/sitemap.test.ts | 52c0ae2a13e70296f9b5b1abbd18d83c1bc150c7 |
| wt-client | src/app/sitemap.ts | 177e85550749b5c7f395fcdfb8cf210d4a7495a6 |
| wt-client | src/components/layout/locale-switcher.test.tsx | fb00dee97aefdf31b4b8cac6e68eb00404cceb13 |
| wt-client | src/components/layout/locale-switcher.tsx | 1a722d642565aa8b7aab14a6842ad168eb618b7e |
| wt-client | src/components/ui/busy-retry.tsx | b09bd9756a28f91d7cfbeb2aa981d10f80233be1 |
| wt-client | src/components/ui/retry-soon.tsx | a14e026c735a0583e761d4e1a3b7d72491e40d8f |
| wt-client | src/features/account/api.test.ts | 8de106cb43ef94073a2e67e6cc8fd086d9e6a909 |
| wt-client | src/features/account/api.ts | f2c1e2bfec1356b4ecf7be7df11ba62e26098df5 |
| wt-client | src/features/checkout/amend.test.ts | 5fa7085b76a2b17bbec32125325d2de8a4988000 |
| wt-client | src/features/checkout/amend.ts | cf718c8a5d5c4b4b4b95b4307cb8537466225e45 |
| wt-client | src/features/checkout/checkout-form.final.test.tsx | 592911c3e38e6510bb5880c65fb45d1c6f840a76 |
| wt-client | src/features/checkout/checkout-form.review.test.tsx | 3fcf4612c4cca10c55189b18db5fa4a79624741b |
| wt-client | src/features/checkout/checkout-form.test.tsx | f0e0fb71fa2adcf2d43bf8135661965c98dfa059 |
| wt-client | src/features/checkout/checkout-form.tsx | f1e63df1eb080379da5cd8e7fb930976a43aded7 |
| wt-client | src/features/checkout/custom-field.limits.test.tsx | cb3e0d55b3d43cd7737f320862e4b9fada6e3ea8 |
| wt-client | src/features/checkout/custom-field.tsx | 9aa18ac2850d7e419d959a3c3a67eca2ae576554 |
| wt-client | src/features/checkout/lines.test.ts | c0cf999f2f42c074a46b9b6311cc80438bf1c4ef |
| wt-client | src/features/checkout/lines.ts | 3e383cea5ff32d835a419e9830a85e4a827517c5 |
| wt-client | src/features/checkout/resume-server.test.ts | b7ec0ea935d914ece7808df7f5026b7ea5f59e52 |
| wt-client | src/features/checkout/resume-server.ts | 46b2533d9125eea0a59db784f96c881a95132f4c |
| wt-client | src/features/checkout/resume.test.ts | 8a57d0d065db4206bb191a845ea9c9a01ee3550e |
| wt-client | src/features/checkout/resume.ts | 76885b4be47f81bea8b5ee4744f2298d4b252b7d |
| wt-client | src/features/checkout/retry-notice.tsx | b9ec5c6cc0da87d3f44a8a48d5d249f5384c11af |
| wt-client | src/features/checkout/ticket-selector.test.tsx | a983938877b3f710f9a95b210b5c37a2082dd7fe |
| wt-client | src/features/checkout/ticket-selector.tsx | 0bc21b49da87726a9a81c2d81fed12d1bcefb54d |
| wt-client | src/features/checkout/ticket-selector.waitlist.test.tsx | 0aecea027b918a18c2c3a6ccf44158af218614b9 |
| wt-client | src/features/discovery/query.test.ts | 500df61a26f99517737b819f1d1f262d2c96a48b |
| wt-client | src/features/discovery/query.ts | 35616efd563f4c5ff5bc64e10907a84145c55667 |
| wt-client | src/features/discovery/search-bar.test.tsx | 37232d49737d966a06bf76b5ce552adce470cd35 |
| wt-client | src/features/discovery/search-bar.tsx | be03002b6eebed2893569b2b1f4ffab9d1cff4d9 |
| wt-client | src/features/event/api.test.ts | c95e45d8e40a41be9ebf8b79ba5e255e0403173c |
| wt-client | src/features/event/api.ts | 11101b1945bc68136a9fdeaef0dcbe131214e21d |
| wt-client | src/features/event/event-busy.tsx | 664abe1cc3cc4edb1a3cea57b70d4eb828e062af |
| wt-client | src/features/event/price.ts | 452e06d6f59aa9dff44e57b99ca25cb2257a6429 |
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
| wt-client | src/features/order/order-confirmation.tsx | 9d8740b54ceaf6a39b2d48c6bece55835d3e7d72 |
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
| wt-client | src/i18n/messages/en.json | 9d928d3ab7fc2eb3abcbc638ebcf8cefde40b648 |
| wt-client | src/i18n/messages/sr.json | d5fa21283e6de97e8e8018f8e13e9983fed809b1 |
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
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/LiveScanStore.kt | d21071fe7ee593f10bad0a38a2ae16fc22bc0ee0 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/live/LiveTicketManifest.kt | 96cbbe6e7b4c4d70144e2f3b8d235d38f3e64bae |
| wt-gate | app/src/main/kotlin/com/passlify/gate/platform/camera/CameraPreview.kt | c2df6f0d55ff06860c681d2b72bb082bc829009f |
| wt-gate | app/src/main/kotlin/com/passlify/gate/platform/feedback/ScanFeedback.kt | 6c0689f1290b8caa2a70745fe5a93cb4950db91d |
| wt-gate | app/src/main/kotlin/com/passlify/gate/scan/ScanJournal.kt | 8230865399d6fd31dc34b114a46bd391e9773467 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/session/SessionStore.kt | 5b57f720cd779fdf4da28946c75e5ede57dc8d13 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/DatabaseKey.kt | 212263183fdb272e421b5119fdd5672b38b59355 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/GateDatabase.kt | 2dc8c6ff98cf6f6b6f5c27bada57fc126b759989 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/GateStorage.kt | 2ee2eb9413d89d8b37a2e6e6d332af894fc05bb8 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/LegacyFileStore.kt | 0b70f503480601ba4dae93bad505300e336899f1 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/storage/Rows.kt | a7b94bdb18c8720fbef6ff3bce54e2219d9026dd |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/GateApp.kt | c54c8f6e6b3e1ba1f04730a785c96abce5b1de79 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/access/AccessLostScreen.kt | 0121ea0cd7b7d794c047586f38bf6cdfc7c64cf1 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/close/CloseEventDialog.kt | 12190eb15d91d542cdf943ba86b0f018720c3d0e |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerScreen.kt | 264def84885694ebcc536c61348251e8aa9011eb |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/scanner/ScannerViewModel.kt | ab1019eaad9c36a631a6edf4301b57fe82a990d6 |
| wt-gate | app/src/main/kotlin/com/passlify/gate/ui/storage/StorageUnavailableScreen.kt | 62cb13314118d4d9f9c763a37343309ac0d12a52 |
| wt-gate | app/src/main/res/values-b+sr+Latn/strings.xml | f5b9f8ab554cea744a20fba5c4cfccb1e38ab65c |
| wt-gate | app/src/main/res/values-sr/strings.xml | f5b9f8ab554cea744a20fba5c4cfccb1e38ab65c |
| wt-gate | app/src/main/res/values/strings.xml | f6c886aec96e7b08fa8248abb27f9dae471f63ec |
| wt-gate | app/src/test/kotlin/com/passlify/gate/live/LiveScanStoreTest.kt | 2dcbf1528db6e50b398f176dad0a87d0aa993b3e |
| wt-gate | app/src/test/kotlin/com/passlify/gate/live/LiveTicketManifestTest.kt | ac4f0dc46a3ef9596cf00442a799f9045050c6b7 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/session/SessionStoreTest.kt | a1f0ba82563c5cbd64f356657d1d634549f844df |
| wt-gate | app/src/test/kotlin/com/passlify/gate/storage/GateStorageRecoveryTest.kt | a242a6702f98a18f971536fbd724668f29e1b746 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/testing/FakeStorage.kt | 21288f126693f63f64dedf9441d8ee8854f85016 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/ui/GateAppTest.kt | f431559945957f87635ad5eb2e55844c23b966f3 |
| wt-gate | app/src/test/kotlin/com/passlify/gate/ui/scanner/ScannerViewModelTest.kt | 564d8c905bd08963a10b40fe39b1d27416555490 |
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
| wt-gate | specs/001-review-baseline-fixes/tasks.md | 04d36be09ec4157a6494ba5f3604aa2fd15a6980 |
| wt-admin | specs/001-review-baseline-admin/analyze.md | b620637146256c038647e3ce9666357a82bfb968 |
| wt-admin | specs/001-review-baseline-admin/checklists/requirements.md | 99785215a3d93214065f0e5b8002c644b7603bcb |
| wt-admin | specs/001-review-baseline-admin/plan.md | 30fc33058a167a432786085161ae041eee53b71c |
| wt-admin | specs/001-review-baseline-admin/spec.md | bf2ebfdb6859b65af929ba87f262bd56374f7d01 |
| wt-admin | specs/001-review-baseline-admin/tasks.md | d26ff7343d26650a2079b8e9acefb747b49ddda7 |
| wt-admin | src/App.tsx | a2131c7ec794f7b838e80ee59649f80404f3df73 |
| wt-admin | src/auth/AuthProvider.tsx | 240e3ffd485e6e16b6a15c376f1b217088768918 |
| wt-admin | src/auth/returnTo.ts | f7a450c8b6ea0414977b21c72233e530e9f7ca7d |
| wt-admin | src/components/feedback/AppErrorBoundary.tsx | ae6361dc8f04776e414e026e9ed2679facb26c49 |
| wt-admin | src/components/feedback/RouteError.tsx | 56d7abc89af5516366ff146019610ba1974db08a |
| wt-admin | src/components/feedback/reportErrors.test.tsx | 96b7a51d42572b90c1b5c5b40a61bcabbf50b501 |
| wt-admin | src/components/ui/date-time-controller.tsx | 8821e51feeed325e6ca82b050461b9a0b6a1464f |
| wt-admin | src/components/ui/date-time-field.rvf.test.tsx | ebd41d5d06f2f6ae4ab5dbcff40641f8f4619852 |
| wt-admin | src/components/ui/date-time-field.tsx | 9d045d40b70ec7090d828e3cc8d2b0be0a226d0a |
| wt-admin | src/features/admin/OrgFeeSettingsCard.review.test.tsx | 47d13bfee6418768cf3050cc9dcb9d23ab1af4de |
| wt-admin | src/features/admin/OrgFeeSettingsCard.tsx | 183c76fa26244f2a1806f522d2454f12cb04fe2b |
| wt-admin | src/features/events/api/sameEventPrevious.test.tsx | 56174640e92931c3b1a390e74a2a418d40033417 |
| wt-admin | src/features/events/api/sameEventPrevious.ts | 0133da3f06a87a9ff7ca4999284e9e965061e61e |
| wt-admin | src/features/events/api/useAttendees.ts | d1da8f5dee768c3eb324e174aa0720f6ecf313b9 |
| wt-admin | src/features/events/api/useGateCodes.ts | 66b360387ceae012c76d7ed35b119fd13063a1e2 |
| wt-admin | src/features/events/api/useInvoices.ts | a04dd9815f66e77f87d8f9f8094b747b62154d8a |
| wt-admin | src/features/events/api/useOrders.ts | b8d0082ef727344f0688600c3b4bf87f1bb5cae4 |
| wt-admin | src/features/events/api/usePricePreview.rv2.test.tsx | a98347a0fab4e49d674b61b916fb6fbc9ebb0010 |
| wt-admin | src/features/events/api/useRegistrations.ts | 76956869ef92b0c6a6e5314c9e3de2b445053884 |
| wt-admin | src/features/events/api/useScan.ts | 127a7aa073cacdafde21f0ffd57bf15dfebc80ff |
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
| wt-admin | src/features/events/checkin/scanToast.rvf.test.tsx | 797ef295f1be1eaba1f7590fa87b3312ef43ceec |
| wt-admin | src/features/events/checkin/useCheckIn.review.test.tsx | 0a6694cea63d038d2c4e9e486f53f53525f89dce |
| wt-admin | src/features/events/checkin/useCheckIn.ts | 4b5cec015a05d8e1f5142c0dccf092f20797f648 |
| wt-admin | src/features/events/communications/CommunicationsPage.tsx | 78779e89111307fc622087768ef7e59a9cceb459 |
| wt-admin | src/features/events/components/readinessMessages.ts | db5c1280e9c9ddc5ab10bca294c4eb252f6ebe4c |
| wt-admin | src/features/events/contract-dep034.test.tsx | afdab4ad78ad986d53b9ada0ceeb627b6554ce34 |
| wt-admin | src/features/events/create/QuickCreateForm.test.tsx | 93e5207620498ec61f4659adee94995bef9b6d56 |
| wt-admin | src/features/events/create/QuickCreateForm.tsx | d5fc5055cb94427d28799144f439ca0534da61e4 |
| wt-admin | src/features/events/create/quickCreate.ts | 563ed8176c4ffdb4aded059be686026fa2f276ae |
| wt-admin | src/features/events/orders/OrderActions.review.test.tsx | 29eb54aeaaf9b5c3d7e788ac0b9f26cc2b95b6a0 |
| wt-admin | src/features/events/orders/OrderActivityParts.tsx | 430ead0279a11a8ef7934a4844674ed9d8b109d4 |
| wt-admin | src/features/events/orders/OrderDetailPage.tsx | 98fc76eb4cb6c9ed28102c097cbae757344f1c6a |
| wt-admin | src/features/events/orders/OrderDetailParts.tsx | a0d2940cd921fd4e2b1338237d7cbf46d768a05d |
| wt-admin | src/features/events/orders/OrderDrawer.tsx | b5c2ecdcaed10d503bed78d0ca2cbed78f8a0170 |
| wt-admin | src/features/events/orders/orderUi.tsx | bb93f66e2ab1194a8a35196ea4abf138368bcc84 |
| wt-admin | src/features/events/orders/orders.rv2.test.tsx | ba64e3406b14b4ff123d8782160d07526273a99d |
| wt-admin | src/features/events/promo/PromoCodeFormPage.review.test.tsx | 368e71674daa309d2e35071fbba588af6a416564 |
| wt-admin | src/features/events/promo/PromoCodeFormPage.tsx | 042b2f31a3d3f4b2c1f4118295307d1d42545f6d |
| wt-admin | src/features/events/routes/EventsListPage.review.test.tsx | a044980bc04484fec7906ec5dd3a0d2243bd07b4 |
| wt-admin | src/features/events/routes/EventsListPage.tsx | fc2cb7a0eb6340f079b82f59f08238423dc8397c |
| wt-admin | src/features/events/rvf.test.tsx | 83d015e003d7c2224fb53420c38d037687061f15 |
| wt-admin | src/features/events/setup/GeneralSetup.review.test.tsx | 8d4fa3aa2d331895a2b6ab7f6e824263cdd6dd41 |
| wt-admin | src/features/events/setup/SetupSections.tsx | 40f699e4d113b77e1c7e408c0e2173f9bc24e25c |
| wt-admin | src/features/events/setup/programme/ProgrammeCard.review.test.tsx | 3263fb3ac7b44ee5443c0a2d2c4a3c01521426c0 |
| wt-admin | src/features/events/setup/programme/ProgrammeCard.tsx | e640f32324cb48fe1513c01b19bdeb49d3f70d9c |
| wt-admin | src/features/events/setup/programme/programmeModel.ts | bd73e721dee7eb2fa97434fe4b7f85fd6474adea |
| wt-admin | src/features/events/tickets/TicketFormPage.review.test.tsx | bec2949d6e6e9bedf54ee4b50fb0397d10a4f3f9 |
| wt-admin | src/features/events/tickets/TicketFormPage.test.tsx | 56f4bb631bd8bcef38dd4d48a63bf435d8c2488b |
| wt-admin | src/features/events/tickets/TicketFormPage.tsx | 3ee5a44d796b510524578ae0bc56403972f631eb |
| wt-admin | src/features/events/waiting-room/WaitingRoomPage.tsx | 810cdb2b0837de76211c1486d7ee7ded5d063eb2 |
| wt-admin | src/features/events/waiting-room/waitingRoomModel.ts | 5df1d598979614798ee5d183638b8a213ebd36c9 |
| wt-admin | src/features/events/zonedTimes.review.test.tsx | 117e42da0fc950e244d02981b0f4d794aaaca74b |
| wt-admin | src/features/home/lib/period.ts | 1e3a3e059ca5f4101d773fea2bec697ede0bc32f |
| wt-admin | src/features/payouts/api.ts | 24c94048dd621b586fd53baf0799a4e99d3e5df7 |
| wt-admin | src/i18n/messages/en.json | 7336b9e7aa964020ffdc2932b09286b27c388a16 |
| wt-admin | src/i18n/messages/sr.json | f0d8af14308296cee3b33916bec0abdf3431a0d9 |
| wt-admin | src/i18n/messages/v2/checkin.en.json | 0d5c3a756409f75eead1167f23f5be51da3d9aab |
| wt-admin | src/i18n/messages/v2/checkin.sr.json | 348d5abeb8af0c82055dfdbde2d1d7dddd66dbd7 |
| wt-admin | src/i18n/messages/v2/datetime.en.json | 7154a26edad0a876e8770d95e7ef7e829f1ae7e5 |
| wt-admin | src/i18n/messages/v2/datetime.sr.json | 1133a21f9c7d1f4286203d51c97b7c58e687e192 |
| wt-admin | src/i18n/messages/v2/events.en.json | 5dfbe2a39a2b71762270405da36acbb7f8117003 |
| wt-admin | src/i18n/messages/v2/events.sr.json | a1328f18c65c1e09f586e329967533e0f5408313 |
| wt-admin | src/i18n/messages/v2/orders.en.json | c5730a91b89d17658879ac30655256d0ac78818f |
| wt-admin | src/i18n/messages/v2/orders.sr.json | 58224b0c77fac2016fb614fd7be13ad4a1dc6418 |
| wt-admin | src/i18n/messages/v2/readiness.en.json | 2bc4367b7db8b98267f16abafc73197c24d371c4 |
| wt-admin | src/i18n/messages/v2/readiness.sr.json | efe01357e4aba2a98dd5c2510737ce1ab67929dd |
| wt-admin | src/i18n/messages/v2/security.en.json | 0be251dd79fac92bb019cc2ea2633d148fd32427 |
| wt-admin | src/i18n/messages/v2/security.sr.json | e0dd2275800983e391817d3bd9e5e6c46ad252d9 |
| wt-admin | src/i18n/messages/v2/setup.en.json | 6b7f3b8ae1641f193ee05a74337d6894241274e4 |
| wt-admin | src/i18n/messages/v2/setup.sr.json | 3a5ee3fc0ca1bd8f0e6e558399ee0d1867bc269a |
| wt-admin | src/i18n/messages/v2/tickets.en.json | 09b704762710dd7840a90c337dae857cc56f91ed |
| wt-admin | src/i18n/messages/v2/tickets.sr.json | b8b8a89386c9cb27992ec7a425b517dd25a1fc5f |
| wt-admin | src/lib/dateTime.ts | b7c1be9849e253991a2e575768987ade731d9ce2 |
| wt-admin | src/lib/download.ts | 3b1a7e80fb10bc52b92259190f337b5bc11d96e9 |
| wt-admin | src/lib/format.ts | cebf76d1194623318e9cf7736cc5efa1593feb25 |
| wt-admin | src/lib/jwt.ts | e2490f5e5cf9c34f483718b5e5be4daa075ccc5b |
| wt-admin | src/lib/problemCopy.ts | 680ba69e4b9d5efd13aef4b84647616c6a4fe119 |
| wt-admin | src/lib/query.ts | ec23400a9ebf53bcf1409355139758741f55223b |
| wt-admin | src/lib/review-baseline.test.ts | 471e0f3e4924beaf4c6ec0c72b02b89cb4365bad |
| wt-admin | src/lib/sentry-scrub.ts | f13989611d86ba9883908255222b23e5c6d894ca |
| wt-admin | src/lib/sentry.rv2.test.ts | 5e61e9e791ea04e33c624033dd09d58348ff48e9 |
| wt-admin | src/lib/sentry.ts | 26881d1623ab8bc3f3cb0e38d577c653c80e132b |
| wt-admin | src/review-baseline.app.test.tsx | 4e69088cd68ebf331afa0404d5070e272ed81074 |
