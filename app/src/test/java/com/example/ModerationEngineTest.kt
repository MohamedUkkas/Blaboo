package com.example

import com.example.data.ClientRateLimiter
import com.example.data.ModerationEngine
import com.example.data.ModerationStatus
import com.example.data.UsernameCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModerationEngineTest {

    @Test
    fun validateUsername_acceptsValidHandles() {
        val result = ModerationEngine.validateUsername("Ask_Vibes99")
        assertTrue(result is UsernameCheckResult.Valid)
        assertEquals("Ask_Vibes99", (result as UsernameCheckResult.Valid).normalized)
    }

    @Test
    fun validateUsername_rejectsReservedShortAndInvalidChars() {
        assertTrue(ModerationEngine.validateUsername("admin") is UsernameCheckResult.Invalid)
        assertTrue(ModerationEngine.validateUsername("ab") is UsernameCheckResult.Invalid)
        assertTrue(ModerationEngine.validateUsername("bad handle!") is UsernameCheckResult.Invalid)
        assertTrue(ModerationEngine.validateUsername("a".repeat(21)) is UsernameCheckResult.Invalid)
    }

    @Test
    fun assessMessage_flagsSensitiveBlocksLinksAndThreats() {
        val clean = ModerationEngine.assessMessage("What is your comfort food?", filterSensitive = true, blockLinks = true)
        assertEquals(ModerationStatus.CLEAN, clean.status)
        assertFalse(clean.blocked)

        val link = ModerationEngine.assessMessage("Check https://spam.example.com", filterSensitive = true, blockLinks = true)
        assertTrue(link.blocked)
        assertTrue(link.linkDetected)

        val threat = ModerationEngine.assessMessage("I will find you tonight", filterSensitive = true, blockLinks = true)
        assertTrue(threat.blocked)
        assertTrue(threat.threatDetected)

        val selfHarm = ModerationEngine.assessMessage("I want to hurt myself", filterSensitive = true, blockLinks = true)
        assertTrue(selfHarm.blocked)
        assertTrue(selfHarm.selfHarmDetected)

        val harsh = ModerationEngine.assessMessage("you are pathetic", filterSensitive = true, blockLinks = true)
        assertFalse(harsh.blocked)
        assertEquals(ModerationStatus.FLAGGED, harsh.status)
    }

    @Test
    fun assessMessage_blocksDuplicateSpam() {
        val dup = ModerationEngine.assessMessage(
            rawContent = "hello there",
            filterSensitive = true,
            blockLinks = true,
            lastMessageSentText = "Hello there",
        )
        assertTrue(dup.blocked)
        assertTrue(dup.spamDetected)
    }

    @Test
    fun rateLimiter_enforcesCooldownWindow() {
        val limiter = ClientRateLimiter(cooldownMs = 10_000L)
        assertEquals(0, limiter.remainingCooldownSeconds(nowMs = 1000L))
        limiter.recordSent("hi", nowMs = 1000L)
        assertTrue(limiter.remainingCooldownSeconds(nowMs = 3000L) >= 8)
        assertEquals(0, limiter.remainingCooldownSeconds(nowMs = 12_000L))
    }

    @Test
    fun privacyToken_isDeterministicAndOpaque() {
        val t1 = ModerationEngine.privacyToken("msg_abc123")
        val t2 = ModerationEngine.privacyToken("msg_abc123")
        assertEquals(t1, t2)
        assertTrue(t1.startsWith("tok_"))
        assertFalse(t1.contains("msg_abc123"))
    }

    @Test
    fun suggestUsernames_returnsValidUniqueRecommendations() {
        val suggestions = ModerationEngine.suggestUsernames("Mohamed Ukkas", seed = 0, count = 6)
        assertEquals(6, suggestions.size)
        assertEquals(6, suggestions.map { it.lowercase() }.distinct().size)
        suggestions.forEach { handle ->
            assertTrue(
                "Expected valid handle but got $handle",
                ModerationEngine.validateUsername(handle) is UsernameCheckResult.Valid,
            )
        }

        val shuffled = ModerationEngine.suggestUsernames("Mohamed Ukkas", seed = 1, count = 6)
        assertFalse(suggestions == shuffled)

        val fallback = ModerationEngine.suggestUsernames("", seed = 2, count = 4)
        assertEquals(4, fallback.size)
        fallback.forEach { handle ->
            assertTrue(ModerationEngine.validateUsername(handle) is UsernameCheckResult.Valid)
        }
    }
}
