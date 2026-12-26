package com.example

import com.example.data.model.CallStatus
import com.example.data.model.ConversationKind
import com.example.data.model.safeEnum
import com.example.util.directConversationId
import com.example.util.formatBytes
import com.example.util.formatDuration
import com.example.util.sanitizeFirestoreId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectlyUtilityTest {

    @Test
    fun directConversationIdIsDeterministicAndOrderIndependent() {
        val ab = directConversationId("uid_alpha", "uid_beta")
        val ba = directConversationId("uid_beta", "uid_alpha")
        assertEquals(ab, ba)
        assertTrue(ab.matches(Regex("^[a-zA-Z0-9_\\-]+$")))
    }

    @Test
    fun sanitizeFirestoreIdRemovesInvalidCharacters() {
        val clean = sanitizeFirestoreId("hello world/foo@bar#123")
        assertTrue(clean.matches(Regex("^[a-zA-Z0-9_\\-]+$")))
    }

    @Test
    fun formatDurationFormatsMinutesAndSeconds() {
        assertEquals("00:00", formatDuration(0))
        assertEquals("01:05", formatDuration(65))
        assertEquals("12:34", formatDuration(754))
    }

    @Test
    fun formatBytesScalesCorrectly() {
        assertEquals("512 B", formatBytes(512))
        assertEquals("2 KB", formatBytes(2048))
        assertEquals("1.5 MB", formatBytes((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun safeEnumHandlesUnknownValuesGracefully() {
        assertEquals(CallStatus.RINGING, safeEnum("UNKNOWN_STATUS", CallStatus.RINGING))
        assertEquals(ConversationKind.CHANNEL, safeEnum("CHANNEL", ConversationKind.DIRECT))
    }
}
