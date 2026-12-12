package com.passlify.gate.platform.crash

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.sentry.Breadcrumb
import io.sentry.SentryEvent
import io.sentry.SentryOptions
import io.sentry.protocol.Device
import io.sentry.protocol.Message
import io.sentry.protocol.Request
import io.sentry.protocol.SentryException
import io.sentry.protocol.User
import org.junit.jupiter.api.Test

/** Crash reports leave the phone without the guest list, tokens or codes (OBSERVABILITY.md §2). */
class CrashScrubberTest {

    private val qr = "eyJ0aWQiOiJhYmMiLCJlaWQiOiJ4eXoifQ.c2lnbmF0dXJlc2lnbmF0dXJl"

    @Test
    fun `the shared rules match core's scrubber`() {
        val s = CrashScrubber.scrub(
            "scan $qr by ana@example.rs Bearer abc.def code 7HQZ-3K9M-2XR4-TB8V tel +381 64 123 4567 " +
                "or 064 123 4567 url https://x/y?t=secret&code=oauth device pgd_AbCdEf123 order 0b8e2c4e-8d55-4b67-9d1e-2b2f1f0e4c11",
        )
        s shouldNotContain qr
        s shouldNotContain "ana@example.rs"
        s shouldNotContain "abc.def"
        s shouldNotContain "7HQZ-3K9M-2XR4-TB8V"
        s shouldNotContain "123 4567"
        s shouldNotContain "secret"
        s shouldNotContain "oauth"
        s shouldNotContain "pgd_AbCdEf123"
        s shouldContain "0b8e2c4e-8d55-4b67-9d1e-2b2f1f0e4c11" // UUIDs stay: they make a report actionable
    }

    @Test
    fun `an undashed gate code and long random tokens go, ordinary words stay`() {
        CrashScrubber.scrub("redeem 7HQZ3K9M2XR4TB8V failed") shouldBe "redeem [Filtered] failed"
        CrashScrubber.scrub("key ${"a".repeat(40)}") shouldBe "key [Filtered]"
        CrashScrubber.scrub("LiveTicketManifest refresh failed") shouldBe "LiveTicketManifest refresh failed"
    }

    @Test
    fun `an exception value that carries data is replaced whole`() {
        // A decode error quoting the manifest, a data class with a holder name: no pattern finds "Ana Petrović".
        CrashScrubber.scrubValue("""Unexpected JSON token at offset 40: {"attendeeName":"Ana Petrović"}""") shouldBe "[Filtered]"
        CrashScrubber.scrubValue("ScanRecord(id=1, attendeeName=Ana Petrović)") shouldBe "[Filtered]"
        CrashScrubber.scrubValue("database disk image is malformed") shouldBe "database disk image is malformed"
    }

    @Test
    fun `the event loses user, request, breadcrumbs, device name and params`() {
        val event = SentryEvent().apply {
            user = User().apply { id = "install-1"; ipAddress = "10.0.0.1" }
            request = Request().apply { url = "https://api/x?t=1" }
            breadcrumbs = listOf(Breadcrumb("tapped Ana"))
            contexts.setDevice(Device().apply { name = "Miloš telefon" })
            message = Message().apply { formatted = "sync failed for ana@example.rs"; params = listOf("Ana") }
            exceptions = listOf(SentryException().apply { type = "SerializationException"; value = """bad {"n":"Ana"}""" })
            setTag("gate", "Ulaz A")
            setExtra("raw", qr)
        }

        val out = CrashScrubber.scrubEvent(event)!!

        out.user.shouldBeNull()
        out.request.shouldBeNull()
        (out.breadcrumbs ?: emptyList()).shouldBeEmpty()
        out.contexts.device!!.name.shouldBeNull()
        out.message!!.formatted shouldBe "sync failed for [Filtered]"
        out.message!!.params shouldBe listOf("[Filtered]")
        out.exceptions!!.single().value shouldBe "[Filtered]"
        out.exceptions!!.single().type shouldBe "SerializationException"
        out.getExtra("raw") shouldBe "[Filtered]"
        CrashScrubber.dropBreadcrumb(Breadcrumb("x")).shouldBeNull()
    }

    @Test
    fun `off without a DSN and always off in debug`() {
        CrashReporting.enabled(dsn = "", debug = false) shouldBe false
        CrashReporting.enabled(dsn = "https://k@o1.ingest.sentry.io/1", debug = true) shouldBe false
        CrashReporting.enabled(dsn = "https://k@o1.ingest.sentry.io/1", debug = false) shouldBe true
    }

    @Test
    fun `the options send no PII, no traces, no sessions and no breadcrumbs, through the scrubber`() {
        val o = SentryOptions()
        CrashReporting.configure(o)
        o.isSendDefaultPii shouldBe false
        o.tracesSampleRate.shouldBeNull()
        o.isEnableAutoSessionTracking shouldBe false
        o.maxBreadcrumbs shouldBe 0
        o.release!! shouldContain "passlify-gate@"
        o.beforeSend!!.execute(SentryEvent().apply { user = User() }, io.sentry.Hint())!!.user.shouldBeNull()
    }
}
