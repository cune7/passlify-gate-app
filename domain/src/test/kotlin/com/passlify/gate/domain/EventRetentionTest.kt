package com.passlify.gate.domain

import io.kotest.matchers.shouldBe
import java.time.Duration
import java.time.Instant
import org.junit.jupiter.api.Test

class EventRetentionTest {
    private val now = Instant.parse("2026-12-20T12:00:00Z")
    private fun ago(days: Long) = now.minus(Duration.ofDays(days))

    @Test
    fun `purged once a week has passed since the window, the event and the last activity`() {
        EventRetention.isAbandoned(expiresAt = ago(8), eventEndsAt = ago(9), lastActivity = ago(8), now = now) shouldBe true
    }

    @Test
    fun `recent activity keeps it`() {
        EventRetention.isAbandoned(expiresAt = ago(30), eventEndsAt = ago(30), lastActivity = ago(2), now = now) shouldBe false
    }

    @Test
    fun `an open gate window keeps it`() {
        EventRetention.isAbandoned(expiresAt = now.plus(Duration.ofDays(1)), eventEndsAt = null, lastActivity = ago(10), now = now) shouldBe false
    }

    @Test
    fun `exactly seven days is not yet abandoned, and no information at all never purges`() {
        EventRetention.isAbandoned(expiresAt = ago(7), eventEndsAt = null, lastActivity = null, now = now) shouldBe false
        EventRetention.isAbandoned(null, null, null, now) shouldBe false
    }
}
