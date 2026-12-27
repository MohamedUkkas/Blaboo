package com.example.data

import com.example.BrandConfig
import java.security.MessageDigest

sealed interface UsernameCheckResult {
    data class Valid(val normalized: String) : UsernameCheckResult
    data class Invalid(val message: String) : UsernameCheckResult
}

data class ModerationAssessment(
    val status: ModerationStatus,
    val blocked: Boolean,
    val selfHarmDetected: Boolean,
    val threatDetected: Boolean,
    val spamDetected: Boolean,
    val linkDetected: Boolean,
    val reason: String? = null,
)

object ModerationEngine {
    private val usernameRegex = Regex("^[a-zA-Z0-9_]+$")
    private val urlRegex = Regex("""(https?://|www\.|[a-z0-9\-]+\.(com|net|org|io|app|gg|xyz|co|me)/)""", RegexOption.IGNORE_CASE)
    private val repeatedCharRegex = Regex("""(.)\1{7,}""")

    val reservedUsernames = setOf(
        "admin", "administrator", "support", "help", "moderator", "mod",
        "blaboo", "askdrop", "official", "staff", "team", "system", "security",
        "privacy", "terms", "legal", "safety", "root", "null", "undefined",
        "login", "signup", "settings", "inbox", "api", "app", "web",
    )

    private val selfHarmTerms = listOf(
        "kill myself", "end my life", "want to die", "self harm", "hurt myself",
        "suicide", "no reason to live",
    )

    private val threatTerms = listOf(
        "kill you", "i will find you", "hurt you", "dox you", "swat you",
        "i know where you live", "beat you up",
    )

    private val harassmentTerms = listOf(
        "loser", "idiot", "stupid", "ugly", "pathetic", "shut up", "worthless",
        "trash", "hate you", "creep", "nobody likes you", "go away",
    )

    fun validateUsername(raw: String): UsernameCheckResult {
        val trimmed = raw.trim().removePrefix("@")
        if (trimmed.length < BrandConfig.USERNAME_MIN_LENGTH) {
            return UsernameCheckResult.Invalid("Use at least ${BrandConfig.USERNAME_MIN_LENGTH} characters.")
        }
        if (trimmed.length > BrandConfig.USERNAME_MAX_LENGTH) {
            return UsernameCheckResult.Invalid("Keep it under ${BrandConfig.USERNAME_MAX_LENGTH + 1} characters.")
        }
        if (!usernameRegex.matches(trimmed)) {
            return UsernameCheckResult.Invalid("Only letters, numbers, and underscores allowed.")
        }
        val lower = trimmed.lowercase()
        if (lower in reservedUsernames) {
            return UsernameCheckResult.Invalid("That handle is reserved.")
        }
        return UsernameCheckResult.Valid(trimmed)
    }

    private val playfulPrefixes = listOf("hey", "ask", "real", "its", "dear", "just", "hi")
    private val playfulSuffixes = listOf(
        "drops", "vibes", "qna", "notes", "asks", "glow", "spark", "diaries", "irl", "pop",
    )
    private val fallbackBases = listOf("sunny", "nova", "vibe", "pixel", "cloud", "berry", "luna", "echo")

    fun suggestUsernames(displayName: String, seed: Int = 0, count: Int = 6): List<String> {
        val rawFirst = displayName
            .trim()
            .lowercase()
            .split(Regex("\\s+"))
            .firstOrNull()
            ?.replace(Regex("[^a-z0-9]"), "")
            ?.take(10)
            .orEmpty()

        val base = if (rawFirst.length >= 2) rawFirst else fallbackBases[seed.mod(fallbackBases.size)]
        val suffixA = playfulSuffixes[seed.mod(playfulSuffixes.size)]
        val suffixB = playfulSuffixes[(seed + 3).mod(playfulSuffixes.size)]
        val suffixC = playfulSuffixes[(seed + 6).mod(playfulSuffixes.size)]
        val prefixA = playfulPrefixes[seed.mod(playfulPrefixes.size)]
        val numTag = ((seed * 17 + 23) % 89 + 10).toString()

        val candidates = listOf(
            "${base}_$suffixA",
            "${prefixA}_$base",
            "${base}$suffixB",
            "${base}_$numTag",
            "ask$base",
            "${base}_$suffixC",
            "${fallbackBases[(seed + 2).mod(fallbackBases.size)]}_$suffixA",
            "${fallbackBases[(seed + 5).mod(fallbackBases.size)]}$numTag",
        )

        return candidates
            .map { it.take(BrandConfig.USERNAME_MAX_LENGTH) }
            .filter { validateUsername(it) is UsernameCheckResult.Valid }
            .distinctBy { it.lowercase() }
            .take(count)
    }

    fun sanitizeText(raw: String): String =
        raw.replace("\r\n", "\n")
            .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")
            .replace(Regex(" {3,}"), "  ")
            .trim()

    fun assessMessage(
        rawContent: String,
        filterSensitive: Boolean,
        blockLinks: Boolean,
        lastMessageSentText: String? = null,
    ): ModerationAssessment {
        val clean = sanitizeText(rawContent)
        val lower = clean.lowercase()

        val selfHarm = selfHarmTerms.any { lower.contains(it) }
        val threat = threatTerms.any { lower.contains(it) }
        val harassment = harassmentTerms.any { lower.contains(it) }
        val hasLink = urlRegex.containsMatchIn(clean)
        val isRepeatSpam = lastMessageSentText != null &&
            lastMessageSentText.trim().equals(clean, ignoreCase = true)
        val isCharSpam = repeatedCharRegex.containsMatchIn(clean)
        val spam = isRepeatSpam || isCharSpam

        if (selfHarm) {
            return ModerationAssessment(
                status = ModerationStatus.FLAGGED,
                blocked = true,
                selfHarmDetected = true,
                threatDetected = false,
                spamDetected = false,
                linkDetected = hasLink,
                reason = "It looks like you or someone you know may need support right now.",
            )
        }
        if (threat) {
            return ModerationAssessment(
                status = ModerationStatus.FLAGGED,
                blocked = true,
                selfHarmDetected = false,
                threatDetected = true,
                spamDetected = false,
                linkDetected = hasLink,
                reason = "Threats or intimidation are not allowed on ${BrandConfig.APP_NAME}.",
            )
        }
        if (spam) {
            return ModerationAssessment(
                status = ModerationStatus.FLAGGED,
                blocked = true,
                selfHarmDetected = false,
                threatDetected = false,
                spamDetected = true,
                linkDetected = hasLink,
                reason = "Please avoid sending duplicate or spammy drops.",
            )
        }
        if (blockLinks && hasLink) {
            return ModerationAssessment(
                status = ModerationStatus.FLAGGED,
                blocked = true,
                selfHarmDetected = false,
                threatDetected = false,
                spamDetected = false,
                linkDetected = true,
                reason = "Links are turned off for this drop box to help prevent spam.",
            )
        }
        if (filterSensitive && harassment) {
            return ModerationAssessment(
                status = ModerationStatus.FLAGGED,
                blocked = false,
                selfHarmDetected = false,
                threatDetected = false,
                spamDetected = false,
                linkDetected = hasLink,
                reason = "Flagged for sensitive tone before landing in inbox.",
            )
        }
        return ModerationAssessment(
            status = ModerationStatus.CLEAN,
            blocked = false,
            selfHarmDetected = false,
            threatDetected = false,
            spamDetected = false,
            linkDetected = hasLink,
        )
    }

    /**
     * Generates a one-way truncated SHA-256 token for privacy-preserving blocklist entries.
     * Never exposes raw identifiers or emails to the recipient.
     */
    fun privacyToken(seed: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return "tok_" + digest.take(8).joinToString("") { "%02x".format(it) }
    }
}

class ClientRateLimiter(private val cooldownMs: Long = BrandConfig.DROP_COOLDOWN_MS) {
    private var lastSentAtMs: Long = 0L
    private var lastContent: String? = null

    fun remainingCooldownSeconds(nowMs: Long = System.currentTimeMillis()): Int {
        if (lastSentAtMs == 0L) return 0
        val elapsed = nowMs - lastSentAtMs
        return if (elapsed >= cooldownMs) 0 else ((cooldownMs - elapsed + 999L) / 1000L).toInt()
    }

    fun lastSentText(): String? = lastContent

    fun recordSent(content: String, nowMs: Long = System.currentTimeMillis()) {
        lastSentAtMs = nowMs
        lastContent = content
    }
}
