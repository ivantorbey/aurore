package com.ivantorbey.aurore.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AurorePayloadTest {
    @Test
    fun roundTrip() {
        val p = AurorePayload("alert-1", "msg-42")
        assertEquals(p, AurorePayload.decode(p.encode()))
    }

    @Test
    fun rejectsGarbage() {
        assertNull(AurorePayload.decode(null))
        assertNull(AurorePayload.decode("nope".toByteArray()))
        assertNull(AurorePayload.decode("|x".toByteArray()))
    }
}
