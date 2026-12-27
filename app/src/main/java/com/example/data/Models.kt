package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class AccentTheme(val label: String) {
    ELECTRIC("Electric"),
    CORAL("Coral"),
    MINT("Mint"),
    SUNSET("Sunset"),
}

enum class MessageStatus {
    UNREAD,
    READ,
    ARCHIVED,
}

enum class MessageSource(val wireValue: String) {
    ANONYMOUS("anonymous"),
    INSTAGRAM_DM("instagram_dm"),
}

enum class ModerationStatus {
    CLEAN,
    FLAGGED,
    HIDDEN,
}

enum class PublicationStatus {
    DRAFT,
    PUBLISHED,
}

enum class CardTemplate(val label: String) {
    PLAYFUL("Playful"),
    GRADIENT("Gradient"),
    MINIMAL("Minimal"),
    COLORFUL("Colorful"),
    DARK("Dark"),
    EDITORIAL("Editorial"),
}

enum class ReportTargetType {
    MESSAGE,
    PROFILE,
}

enum class ReportStatus {
    OPEN,
    REVIEWED,
    APPEALED,
    CLOSED,
}

enum class NotificationType {
    NEW_MESSAGE,
    MODERATION,
    SECURITY,
}

data class AvatarPreset(
    val id: String,
    val label: String,
    val glyph: String,
    val startHex: Long,
    val endHex: Long,
)

val AVATAR_PRESETS = listOf(
    AvatarPreset("electric", "Spark", "✦", 0xFF5B3FE0, 0xFF9C6BFF),
    AvatarPreset("coral", "Heart", "♡", 0xFFFF5C8A, 0xFFFF9A76),
    AvatarPreset("mint", "Leaf", "❋", 0xFF1CC598, 0xFF5CE1E6),
    AvatarPreset("sunset", "Sun", "☀", 0xFFFF7A45, 0xFFFFD15C),
    AvatarPreset("sky", "Cloud", "☁", 0xFF3DA5FF, 0xFF8C74FF),
    AvatarPreset("night", "Moon", "☾", 0xFF2B2244, 0xFF5B3FE0),
    AvatarPreset("berry", "Star", "★", 0xFFC23BE8, 0xFFFF5C8A),
    AvatarPreset("peach", "Bolt", "⚡", 0xFFFF9F43, 0xFFFF6B81),
)

fun avatarPresetById(id: String): AvatarPreset =
    AVATAR_PRESETS.firstOrNull { it.id == id } ?: AVATAR_PRESETS.first()

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarPreset: String = "electric",
    val themeId: String = "ELECTRIC",
    val onboardingComplete: Boolean = false,
    val accountStatus: String = "ACTIVE",
    val totalReceived: Long = 0L,
    @ServerTimestamp val lastUsernameChangeAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarPreset: String = "electric",
    val themeId: String = "ELECTRIC",
    val acceptingMessages: Boolean = true,
    val filterSensitive: Boolean = true,
    val promptText: String = "",
    val instagramConnected: Boolean = false,
    val instagramUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val themeMode: String = "SYSTEM",
    val accentTheme: String = "ELECTRIC",
    val acceptingMessages: Boolean = true,
    val filterSensitive: Boolean = true,
    val requirePromptContext: Boolean = false,
    val blockLinksInMessages: Boolean = true,
    val lockScreenPrivacy: Boolean = true,
    val notifyNewMessages: Boolean = true,
    val notifyModeration: Boolean = true,
    val showWatermarkOnCards: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AnonymousMessage(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val content: String = "",
    val promptTag: String = "",
    val status: String = "UNREAD",
    val starred: Boolean = false,
    val moderationStatus: String = "CLEAN",
    val replyId: String = "",
    val source: String = "anonymous",
    val instagramMessageId: String = "",
    val instagramConversationId: String = "",
    val instagramIdentityId: String = "",
    val correlationCode: String = "",
    val originVerified: Boolean = false,
    val deliveryStatus: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun messageStatusEnum(): MessageStatus = safeEnum(status, MessageStatus.UNREAD)
    fun moderationStatusEnum(): ModerationStatus = safeEnum(moderationStatus, ModerationStatus.CLEAN)
    fun isInstagramDm(): Boolean = source.equals(MessageSource.INSTAGRAM_DM.wireValue, ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class InstagramIdentity(
    @DocumentId val id: String = "",
    val igsid: String = "",
    val username: String = "",
    val usernameVerified: Boolean = false,
    val displayName: String = "",
    val profilePicUrl: String = "",
    val connectedAccountId: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class InstagramConnection(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val igAccountId: String = "",
    val igUsername: String = "",
    val accountType: String = "",
    val status: String = "DISCONNECTED",
    val permissionStatus: String = "MISSING",
    val webhookStatus: String = "PENDING",
    val lastError: String = "",
    @ServerTimestamp val tokenExpiresAt: Timestamp? = null,
    @ServerTimestamp val lastSyncedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isConnected: Boolean get() = status.equals("CONNECTED", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class ReplyCard(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val messageId: String = "",
    val questionText: String = "",
    val responseText: String = "",
    val templateId: String = "PLAYFUL",
    val showIdentity: Boolean = true,
    val showWatermark: Boolean = true,
    val publicationStatus: String = "DRAFT",
    @ServerTimestamp val publishedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun templateEnum(): CardTemplate = safeEnum(templateId, CardTemplate.PLAYFUL)
    fun publicationEnum(): PublicationStatus = safeEnum(publicationStatus, PublicationStatus.DRAFT)
}

@Keep
@IgnoreExtraProperties
data class PublishedCard(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val questionText: String = "",
    val responseText: String = "",
    val templateId: String = "PLAYFUL",
    val showIdentity: Boolean = true,
    val showWatermark: Boolean = true,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun templateEnum(): CardTemplate = safeEnum(templateId, CardTemplate.PLAYFUL)
}

@Keep
@IgnoreExtraProperties
data class AbuseReport(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val targetType: String = "MESSAGE",
    val targetId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    val appealNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun statusEnum(): ReportStatus = safeEnum(status, ReportStatus.OPEN)
}

@Keep
@IgnoreExtraProperties
data class BlockedSource(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val sourceToken: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val type: String = "NEW_MESSAGE",
    val title: String = "",
    val preview: String = "",
    val referenceId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun typeEnum(): NotificationType = safeEnum(type, NotificationType.NEW_MESSAGE)
}

@Keep
@IgnoreExtraProperties
data class QuestionPrompt(
    @DocumentId val id: String = "",
    val text: String = "",
    val category: String = "Fun",
    val active: Boolean = true,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
