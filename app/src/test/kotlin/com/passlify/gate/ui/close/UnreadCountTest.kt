package com.passlify.gate.ui.close

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** OFF-CR-21: the close-anyway warning names at least what memory knows, not only the file hint. */
class UnreadCountTest {

    @Test
    fun `OFF-CR-21 the larger of the remembered count and this session's pending admissions`() {
        unreadCount(hint = 0, pending = 7) shouldBe 7
        unreadCount(hint = null, pending = 7) shouldBe 7
        unreadCount(hint = 9, pending = 7) shouldBe 9
        unreadCount(hint = null, pending = 0).shouldBeNull()
        unreadCount(hint = 0, pending = 0).shouldBeNull()
    }
}
