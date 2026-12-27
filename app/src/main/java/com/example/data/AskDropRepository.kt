package com.example.data

import android.content.Context
import com.example.BrandConfig
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class AskDropRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    private fun <T> safeLogFlow(flow: Flow<T>, path: String, op: OperationType, expectedUid: String?): Flow<T> =
        flow.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // ---- Reactive Streams ----

    fun observeUserAccount(uid: String): Flow<UserAccount?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            safeLogFlow(
                db.collection("users").document(uid).snapshots().map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                },
                path,
                OperationType.GET,
                uid,
            )
        )
    }

    fun observeSettings(uid: String): Flow<UserSettings> = flow {
        if (uid.isBlank()) {
            emit(UserSettings())
            return@flow
        }
        val path = "users/$uid/settings/preferences"
        emitAll(
            safeLogFlow(
                db.collection("users").document(uid).collection("settings").document("preferences")
                    .snapshots()
                    .map { snap ->
                        if (snap.exists()) {
                            snap.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?: UserSettings()
                        } else UserSettings()
                    },
                path,
                OperationType.GET,
                uid,
            )
        )
    }

    fun observeMessages(uid: String): Flow<List<AnonymousMessage>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/messages"
        emitAll(
            safeLogFlow(
                db.collection("users").document(uid).collection("messages")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(100)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(AnonymousMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                path,
                OperationType.LIST,
                uid,
            )
        )
    }

    fun observeInstagramConnection(uid: String): Flow<InstagramConnection> = flow {
        if (uid.isBlank()) {
            emit(InstagramConnection())
            return@flow
        }
        val path = "users/$uid/instagramConnections/default"
        emitAll(
            safeLogFlow(
                db.collection("users").document(uid).collection("instagramConnections").document("default")
                    .snapshots()
                    .map { snap ->
                        if (snap.exists()) {
                            snap.toObject(InstagramConnection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?: InstagramConnection()
                        } else InstagramConnection()
                    },
                path,
                OperationType.GET,
                uid,
            ).catch {
                emit(InstagramConnection())
            }
        )
    }

    fun observeInstagramIdentities(uid: String): Flow<Map<String, InstagramIdentity>> = flow {
        if (uid.isBlank()) {
            emit(emptyMap())
            return@flow
        }
        val path = "users/$uid/instagramIdentities"
        emitAll(
            safeLogFlow(
                db.collection("users").document(uid).collection("instagramIdentities")
                    .limit(100)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(InstagramIdentity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .associateBy { it.igsid.ifBlank { it.id } }
                    },
                path,
                OperationType.LIST,
                uid,
            ).catch {
                emit(emptyMap())
            }
        )
    }

    fun observeReplies(uid: String): Flow<List<ReplyCard>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/replies"
        emitAll(
            safeLogFlow(
                db.collection("users").document(uid).collection("replies")
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .limit(50)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(ReplyCard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                path,
                OperationType.LIST,
                uid,
            )
        )
    }

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/notifications"
        emitAll(
            safeLogFlow(
                db.collection("users").document(uid).collection("notifications")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(50)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                path,
                OperationType.LIST,
                uid,
            )
        )
    }

    fun observeReports(uid: String): Flow<List<AbuseReport>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/reports"
        emitAll(
            safeLogFlow(
                db.collection("users").document(uid).collection("reports")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(50)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(AbuseReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                path,
                OperationType.LIST,
                uid,
            )
        )
    }

    fun observeBlocks(uid: String): Flow<List<BlockedSource>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/blocks"
        emitAll(
            safeLogFlow(
                db.collection("users").document(uid).collection("blocks")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(50)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(BlockedSource::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                path,
                OperationType.LIST,
                uid,
            )
        )
    }

    fun observeActiveProfiles(): Flow<List<PublicProfile>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "publicProfiles"
        emitAll(
            safeLogFlow(
                db.collection("publicProfiles")
                    .whereEqualTo("acceptingMessages", true)
                    .limit(30)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                path,
                OperationType.LIST,
                uid,
            )
        )
    }

    fun observePublishedCards(): Flow<List<PublishedCard>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "publishedCards"
        emitAll(
            safeLogFlow(
                db.collection("publishedCards")
                    .whereEqualTo("published", true)
                    .limit(40)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(PublishedCard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    },
                path,
                OperationType.LIST,
                uid,
            )
        )
    }

    fun observeQuestionPrompts(): Flow<List<QuestionPrompt>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(PromptLibrary.curatedPrompts)
            return@flow
        }
        val path = "questionPrompts"
        emitAll(
            safeLogFlow(
                db.collection("questionPrompts")
                    .whereEqualTo("active", true)
                    .limit(100)
                    .snapshots()
                    .map { snap ->
                        val remote = snap.toObjects(QuestionPrompt::class.java)
                        if (remote.isEmpty()) PromptLibrary.curatedPrompts else remote
                    },
                path,
                OperationType.LIST,
                uid,
            ).catch {
                emit(PromptLibrary.curatedPrompts)
            }
        )
    }

    // ---- Username & Profile Operations ----

    suspend fun isUsernameAvailable(rawUsername: String, currentUid: String): Result<Boolean> {
        val lower = rawUsername.trim().removePrefix("@").lowercase()
        return try {
            val snap = db.collection("usernames").document(lower).get().await()
            val available = !snap.exists() || snap.getString("ownerUid") == currentUid
            Result.success(available)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$lower")
            Result.failure(e)
        }
    }

    suspend fun lookupPublicProfile(rawUsername: String): Result<PublicProfile?> {
        val lower = rawUsername.trim().removePrefix("@").lowercase()
        if (lower.length < BrandConfig.USERNAME_MIN_LENGTH || lower.length > BrandConfig.USERNAME_MAX_LENGTH) {
            return Result.success(null)
        }
        return try {
            val snap = db.collection("publicProfiles").document(lower).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "publicProfiles/$lower")
            Result.failure(e)
        }
    }

    suspend fun completeOnboarding(
        username: String,
        displayName: String,
        bio: String,
        avatarPreset: String,
        acceptingMessages: Boolean,
        filterSensitive: Boolean,
        accentTheme: AccentTheme,
        promptText: String,
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Please sign in first."))
        val uid = user.uid
        val valid = ModerationEngine.validateUsername(username)
        if (valid is UsernameCheckResult.Invalid) {
            return Result.failure(IllegalArgumentException(valid.message))
        }
        val cleanUsername = (valid as UsernameCheckResult.Valid).normalized
        val lower = cleanUsername.lowercase()
        val cleanDisplay = displayName.trim().take(BrandConfig.MAX_DISPLAY_NAME_LENGTH)
        if (cleanDisplay.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter a display name."))
        }
        val cleanBio = bio.trim().take(BrandConfig.MAX_BIO_LENGTH)
        val cleanPrompt = promptText.trim().take(BrandConfig.MAX_PROMPT_LENGTH)

        return try {
            val existingReservation = db.collection("usernames").document(lower).get().await()
            if (existingReservation.exists() && existingReservation.getString("ownerUid") != uid) {
                return Result.failure(IllegalStateException("That @handle is already taken. Try another one!"))
            }

            val batch = db.batch()
            val now = FieldValue.serverTimestamp()

            val userRef = db.collection("users").document(uid)
            val userPayload = mapOf(
                "uid" to uid,
                "email" to (user.email?.take(160)),
                "username" to cleanUsername,
                "usernameLower" to lower,
                "displayName" to cleanDisplay,
                "bio" to cleanBio,
                "avatarPreset" to avatarPreset,
                "themeId" to accentTheme.name,
                "onboardingComplete" to true,
                "accountStatus" to "ACTIVE",
                "totalReceived" to 0L,
                "createdAt" to now,
                "updatedAt" to now,
            ).filterValues { it != null }
            batch.set(userRef, userPayload)

            if (!existingReservation.exists()) {
                val resRef = db.collection("usernames").document(lower)
                batch.set(
                    resRef,
                    mapOf(
                        "ownerUid" to uid,
                        "username" to cleanUsername,
                        "usernameLower" to lower,
                        "createdAt" to now,
                    )
                )
            }

            val pubRef = db.collection("publicProfiles").document(lower)
            batch.set(
                pubRef,
                mapOf(
                    "ownerUid" to uid,
                    "username" to cleanUsername,
                    "usernameLower" to lower,
                    "displayName" to cleanDisplay,
                    "bio" to cleanBio,
                    "avatarPreset" to avatarPreset,
                    "themeId" to accentTheme.name,
                    "acceptingMessages" to acceptingMessages,
                    "filterSensitive" to filterSensitive,
                    "promptText" to cleanPrompt,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            val settingsRef = userRef.collection("settings").document("preferences")
            batch.set(
                settingsRef,
                mapOf(
                    "themeMode" to ThemeMode.SYSTEM.name,
                    "accentTheme" to accentTheme.name,
                    "acceptingMessages" to acceptingMessages,
                    "filterSensitive" to filterSensitive,
                    "requirePromptContext" to false,
                    "blockLinksInMessages" to true,
                    "lockScreenPrivacy" to true,
                    "notifyNewMessages" to true,
                    "notifyModeration" to true,
                    "showWatermarkOnCards" to true,
                    "updatedAt" to now,
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        account: UserAccount,
        displayName: String,
        bio: String,
        avatarPreset: String,
        promptText: String,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cleanDisplay = displayName.trim().take(BrandConfig.MAX_DISPLAY_NAME_LENGTH)
        require(cleanDisplay.isNotEmpty()) { "Display name cannot be empty." }
        val cleanBio = bio.trim().take(BrandConfig.MAX_BIO_LENGTH)
        val cleanPrompt = promptText.trim().take(BrandConfig.MAX_PROMPT_LENGTH)
        val now = FieldValue.serverTimestamp()

        val batch = db.batch()
        batch.update(
            db.collection("users").document(uid),
            mapOf(
                "displayName" to cleanDisplay,
                "bio" to cleanBio,
                "avatarPreset" to avatarPreset,
                "updatedAt" to now,
            )
        )
        if (account.usernameLower.isNotBlank()) {
            batch.update(
                db.collection("publicProfiles").document(account.usernameLower),
                mapOf(
                    "displayName" to cleanDisplay,
                    "bio" to cleanBio,
                    "avatarPreset" to avatarPreset,
                    "promptText" to cleanPrompt,
                    "updatedAt" to now,
                )
            )
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
        Result.failure(e)
    }

    suspend fun changeUsername(
        account: UserAccount,
        settings: UserSettings,
        newRawUsername: String,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val valid = ModerationEngine.validateUsername(newRawUsername)
        if (valid is UsernameCheckResult.Invalid) {
            return Result.failure(IllegalArgumentException(valid.message))
        }
        val cleanUsername = (valid as UsernameCheckResult.Valid).normalized
        val newLower = cleanUsername.lowercase()
        val oldLower = account.usernameLower
        if (newLower == oldLower) return Result.success(Unit)

        val check = db.collection("usernames").document(newLower).get().await()
        if (check.exists() && check.getString("ownerUid") != uid) {
            return Result.failure(IllegalStateException("That @handle is already taken."))
        }

        val now = FieldValue.serverTimestamp()
        val batch = db.batch()
        batch.set(
            db.collection("usernames").document(newLower),
            mapOf(
                "ownerUid" to uid,
                "username" to cleanUsername,
                "usernameLower" to newLower,
                "createdAt" to now,
            )
        )
        batch.set(
            db.collection("publicProfiles").document(newLower),
            mapOf(
                "ownerUid" to uid,
                "username" to cleanUsername,
                "usernameLower" to newLower,
                "displayName" to account.displayName.ifBlank { cleanUsername },
                "bio" to account.bio,
                "avatarPreset" to account.avatarPreset,
                "themeId" to settings.accentTheme,
                "acceptingMessages" to settings.acceptingMessages,
                "filterSensitive" to settings.filterSensitive,
                "promptText" to "",
                "createdAt" to now,
                "updatedAt" to now,
            )
        )
        batch.update(
            db.collection("users").document(uid),
            mapOf(
                "username" to cleanUsername,
                "usernameLower" to newLower,
                "lastUsernameChangeAt" to now,
                "updatedAt" to now,
            )
        )
        if (oldLower.isNotBlank()) {
            batch.delete(db.collection("usernames").document(oldLower))
            batch.delete(db.collection("publicProfiles").document(oldLower))
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "usernames/$newRawUsername")
        Result.failure(e)
    }

    suspend fun updateSettings(account: UserAccount, settings: UserSettings): Result<Unit> = try {
        val uid = requireUserId()
        val now = FieldValue.serverTimestamp()
        val batch = db.batch()
        val settingsRef = db.collection("users").document(uid).collection("settings").document("preferences")
        batch.set(
            settingsRef,
            mapOf(
                "themeMode" to settings.themeMode,
                "accentTheme" to settings.accentTheme,
                "acceptingMessages" to settings.acceptingMessages,
                "filterSensitive" to settings.filterSensitive,
                "requirePromptContext" to settings.requirePromptContext,
                "blockLinksInMessages" to settings.blockLinksInMessages,
                "lockScreenPrivacy" to settings.lockScreenPrivacy,
                "notifyNewMessages" to settings.notifyNewMessages,
                "notifyModeration" to settings.notifyModeration,
                "showWatermarkOnCards" to settings.showWatermarkOnCards,
                "updatedAt" to now,
            )
        )
        if (account.usernameLower.isNotBlank()) {
            batch.update(
                db.collection("publicProfiles").document(account.usernameLower),
                mapOf(
                    "themeId" to settings.accentTheme,
                    "acceptingMessages" to settings.acceptingMessages,
                    "filterSensitive" to settings.filterSensitive,
                    "updatedAt" to now,
                )
            )
        }
        batch.update(
            db.collection("users").document(uid),
            mapOf(
                "themeId" to settings.accentTheme,
                "accountStatus" to if (settings.acceptingMessages) "ACTIVE" else "PAUSED",
                "updatedAt" to now,
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/settings/preferences")
        Result.failure(e)
    }

    // ---- Anonymous Message Submission (Zero Sender PII Stored!) ----

    suspend fun submitAnonymousMessage(
        recipient: PublicProfile,
        content: String,
        promptTag: String,
        moderationStatus: ModerationStatus,
    ): Result<Unit> = try {
        requireUserId() // Ensures authenticated session without storing sender UID in the message doc!
        val cleanContent = ModerationEngine.sanitizeText(content).take(BrandConfig.MAX_MESSAGE_LENGTH)
        require(cleanContent.isNotEmpty()) { "Message cannot be empty." }
        require(recipient.acceptingMessages) { "@${recipient.username} is pausing anonymous drops right now." }

        val targetUid = recipient.ownerUid
        val msgRef = db.collection("users").document(targetUid).collection("messages").document()
        val notifRef = db.collection("users").document(targetUid).collection("notifications").document()
        val now = FieldValue.serverTimestamp()

        val msgPayload = mapOf(
            "recipientUid" to targetUid,
            "content" to cleanContent,
            "source" to MessageSource.ANONYMOUS.wireValue,
            "promptTag" to promptTag.trim().take(120).ifEmpty { null },
            "status" to MessageStatus.UNREAD.name,
            "starred" to false,
            "moderationStatus" to moderationStatus.name,
            "createdAt" to now,
            "updatedAt" to now,
        ).filterValues { it != null }

        val notifPayload = mapOf(
            "recipientUid" to targetUid,
            "type" to if (moderationStatus == ModerationStatus.FLAGGED) {
                NotificationType.MODERATION.name
            } else {
                NotificationType.NEW_MESSAGE.name
            },
            "title" to if (moderationStatus == ModerationStatus.FLAGGED) {
                "Filtered drop received"
            } else {
                "New anonymous drop"
            },
            "preview" to "Open your inbox to read your new note privately.",
            "referenceId" to msgRef.id,
            "read" to false,
            "createdAt" to now,
            "updatedAt" to now,
        )

        val batch = db.batch()
        batch.set(msgRef, msgPayload)
        batch.set(notifRef, notifPayload)
        batch.update(
            db.collection("users").document(targetUid),
            mapOf(
                "totalReceived" to FieldValue.increment(1L),
                "updatedAt" to now,
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/${recipient.ownerUid}/messages")
        Result.failure(e)
    }

    // ---- Inbox Management ----

    suspend fun updateMessage(
        messageId: String,
        status: MessageStatus? = null,
        starred: Boolean? = null,
        moderationStatus: ModerationStatus? = null,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (status != null) updates["status"] = status.name
        if (starred != null) updates["starred"] = starred
        if (moderationStatus != null) updates["moderationStatus"] = moderationStatus.name
        db.collection("users").document(uid).collection("messages").document(messageId)
            .update(updates)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/messages/$messageId")
        Result.failure(e)
    }

    suspend fun deleteMessage(messageId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("messages").document(messageId)
            .delete()
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/messages/$messageId")
        Result.failure(e)
    }

    // ---- Reply & Consent-Gated Publishing ----

    suspend fun saveReplyCard(
        account: UserAccount,
        message: AnonymousMessage,
        responseText: String,
        template: CardTemplate,
        showIdentity: Boolean,
        showWatermark: Boolean,
        publishToCommunity: Boolean,
        existingReplyId: String? = null,
    ): Result<String> = try {
        val uid = requireUserId()
        val cleanResponse = ModerationEngine.sanitizeText(responseText).take(BrandConfig.MAX_RESPONSE_LENGTH)
        require(cleanResponse.isNotEmpty()) { "Write a reply first!" }
        val now = FieldValue.serverTimestamp()

        val replyCol = db.collection("users").document(uid).collection("replies")
        val replyRef = if (!existingReplyId.isNullOrBlank()) {
            replyCol.document(existingReplyId)
        } else {
            replyCol.document()
        }

        val batch = db.batch()
        if (existingReplyId.isNullOrBlank()) {
            val payload = mapOf(
                "recipientUid" to uid,
                "messageId" to message.id,
                "questionText" to message.content.take(BrandConfig.MAX_MESSAGE_LENGTH),
                "responseText" to cleanResponse,
                "templateId" to template.name,
                "showIdentity" to showIdentity,
                "showWatermark" to showWatermark,
                "publicationStatus" to if (publishToCommunity) PublicationStatus.PUBLISHED.name else PublicationStatus.DRAFT.name,
                "publishedAt" to if (publishToCommunity) now else null,
                "createdAt" to now,
                "updatedAt" to now,
            ).filterValues { it != null }
            batch.set(replyRef, payload)
        } else {
            val updates = mapOf(
                "responseText" to cleanResponse,
                "templateId" to template.name,
                "showIdentity" to showIdentity,
                "showWatermark" to showWatermark,
                "publicationStatus" to if (publishToCommunity) PublicationStatus.PUBLISHED.name else PublicationStatus.DRAFT.name,
                "publishedAt" to if (publishToCommunity) now else null,
                "updatedAt" to now,
            ).filterValues { it != null }
            batch.update(replyRef, updates)
        }

        batch.update(
            db.collection("users").document(uid).collection("messages").document(message.id),
            mapOf(
                "status" to MessageStatus.READ.name,
                "replyId" to replyRef.id,
                "updatedAt" to now,
            )
        )

        if (publishToCommunity) {
            val cardRef = db.collection("publishedCards").document(replyRef.id)
            val cardPayload = mapOf(
                "ownerUid" to uid,
                "username" to if (showIdentity) account.username.take(20) else null,
                "displayName" to if (showIdentity) account.displayName.take(40) else null,
                "questionText" to message.content.take(BrandConfig.MAX_MESSAGE_LENGTH),
                "responseText" to cleanResponse,
                "templateId" to template.name,
                "showIdentity" to showIdentity,
                "showWatermark" to showWatermark,
                "published" to true,
                "createdAt" to now,
                "updatedAt" to now,
            ).filterValues { it != null }
            batch.set(cardRef, cardPayload)
        }

        batch.commit().await()
        Result.success(replyRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/replies")
        Result.failure(e)
    }

    suspend fun deletePublishedCard(cardId: String): Result<Unit> = try {
        requireUserId()
        db.collection("publishedCards").document(cardId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "publishedCards/$cardId")
        Result.failure(e)
    }

    // ---- Safety: Reports, Blocks & Notifications ----

    suspend fun submitReport(
        targetType: ReportTargetType,
        targetId: String,
        reason: String,
        details: String,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val now = FieldValue.serverTimestamp()
        val ref = db.collection("users").document(uid).collection("reports").document()
        val payload = mapOf(
            "reporterUid" to uid,
            "targetType" to targetType.name,
            "targetId" to targetId.take(128),
            "reason" to reason.take(80),
            "details" to details.trim().take(500).ifEmpty { null },
            "status" to ReportStatus.OPEN.name,
            "createdAt" to now,
            "updatedAt" to now,
        ).filterValues { it != null }
        ref.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/reports")
        Result.failure(e)
    }

    suspend fun appealReport(reportId: String, appealNote: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("reports").document(reportId)
            .update(
                mapOf(
                    "status" to ReportStatus.APPEALED.name,
                    "appealNote" to appealNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/reports/$reportId")
        Result.failure(e)
    }

    suspend fun addBlockToken(rawSeed: String, reason: String): Result<Unit> = try {
        val uid = requireUserId()
        val token = ModerationEngine.privacyToken(rawSeed)
        val ref = db.collection("users").document(uid).collection("blocks").document()
        ref.set(
            mapOf(
                "recipientUid" to uid,
                "sourceToken" to token,
                "reason" to reason.trim().take(120),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/blocks")
        Result.failure(e)
    }

    suspend fun removeBlock(blockId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("blocks").document(blockId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/blocks/$blockId")
        Result.failure(e)
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("notifications").document(notificationId)
            .update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/notifications/$notificationId")
        Result.failure(e)
    }

    suspend fun markAllNotificationsRead(items: List<NotificationItem>): Result<Unit> = try {
        val uid = requireUserId()
        val unread = items.filter { !it.read }
        if (unread.isEmpty()) return Result.success(Unit)
        val batch = db.batch()
        val now = FieldValue.serverTimestamp()
        unread.forEach { n ->
            val ref = db.collection("users").document(uid).collection("notifications").document(n.id)
            batch.update(ref, mapOf("read" to true, "updatedAt" to now))
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/notifications")
        Result.failure(e)
    }

    // ---- Data Export & Account Deletion ----

    fun buildExportJson(
        account: UserAccount?,
        settings: UserSettings,
        messages: List<AnonymousMessage>,
        replies: List<ReplyCard>,
        reports: List<AbuseReport>,
    ): String {
        val root = JSONObject()
        root.put("platform", BrandConfig.APP_NAME)
        root.put("exportedAtMillis", System.currentTimeMillis())
        root.put(
            "account",
            JSONObject().apply {
                put("username", account?.username ?: "")
                put("displayName", account?.displayName ?: "")
                put("bio", account?.bio ?: "")
                put("totalReceived", account?.totalReceived ?: 0L)
            }
        )
        root.put(
            "settings",
            JSONObject().apply {
                put("themeMode", settings.themeMode)
                put("accentTheme", settings.accentTheme)
                put("acceptingMessages", settings.acceptingMessages)
                put("filterSensitive", settings.filterSensitive)
                put("blockLinksInMessages", settings.blockLinksInMessages)
            }
        )
        root.put(
            "messages",
            JSONArray().apply {
                messages.forEach { m ->
                    put(
                        JSONObject().apply {
                            put("content", m.content)
                            put("promptTag", m.promptTag)
                            put("status", m.status)
                            put("starred", m.starred)
                            put("moderationStatus", m.moderationStatus)
                        }
                    )
                }
            }
        )
        root.put(
            "replies",
            JSONArray().apply {
                replies.forEach { r ->
                    put(
                        JSONObject().apply {
                            put("question", r.questionText)
                            put("response", r.responseText)
                            put("template", r.templateId)
                            put("publicationStatus", r.publicationStatus)
                        }
                    )
                }
            }
        )
        root.put("reportsCount", reports.size)
        return root.toString(2)
    }

    suspend fun deleteAccountData(account: UserAccount?): Result<Unit> = try {
        val uid = requireUserId()
        val userRef = db.collection("users").document(uid)
        val subcollections = listOf(
            "messages",
            "replies",
            "reports",
            "blocks",
            "notifications",
            "settings",
            "instagramConnections",
            "instagramIdentities",
            "instagramConversations",
        )

        for (col in subcollections) {
            val snap = userRef.collection(col).get().await()
            if (!snap.isEmpty) {
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }

        val pubCards = db.collection("publishedCards")
            .whereEqualTo("published", true)
            .whereEqualTo("ownerUid", uid)
            .get().await()
        if (!pubCards.isEmpty) {
            val batch = db.batch()
            pubCards.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        val finalBatch = db.batch()
        if (!account?.usernameLower.isNullOrBlank()) {
            finalBatch.delete(db.collection("usernames").document(account!!.usernameLower))
            finalBatch.delete(db.collection("publicProfiles").document(account.usernameLower))
        }
        finalBatch.delete(userRef)
        finalBatch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}")
        Result.failure(e)
    }

    // ---- Instagram Messaging API Server Calls (Bearer Firebase ID Token) ----

    suspend fun startInstagramOAuth(): Result<String> = withContext(Dispatchers.IO) {
        try {
            val user = auth.currentUser ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
            if (!BrandConfig.hasLiveWebDomain) {
                return@withContext Result.failure(IllegalStateException("Hosted web domain is not configured."))
            }
            val idToken = user.getIdToken(false).await().token
                ?: return@withContext Result.failure(IllegalStateException("Could not verify your sign-in session."))
            val url = URL("https://${BrandConfig.LINK_DOMAIN}/api/instagram/oauth/start")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
            }
            conn.outputStream.use { it.write("{}".toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = JSONObject(body.ifBlank { "{}" })
            if (code in 200..299 && json.has("authorizeUrl")) {
                Result.success(json.getString("authorizeUrl"))
            } else {
                val err = json.optString("error").ifBlank {
                    "Instagram server setup is not complete yet. Check INSTAGRAM_SETUP.md."
                }
                Result.failure(IllegalStateException(err))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Could not reach Blaboo Instagram service."))
        }
    }

    suspend fun disconnectInstagram(deleteMessages: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val user = auth.currentUser ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
            if (!BrandConfig.hasLiveWebDomain) {
                return@withContext Result.failure(IllegalStateException("Hosted web domain is not configured."))
            }
            val idToken = user.getIdToken(false).await().token
                ?: return@withContext Result.failure(IllegalStateException("Could not verify your sign-in session."))
            val url = URL("https://${BrandConfig.LINK_DOMAIN}/api/instagram/disconnect")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
            }
            val payload = JSONObject().put("deleteMessages", deleteMessages).toString()
            conn.outputStream.use { it.write(payload.toByteArray()) }
            val code = conn.responseCode
            if (code in 200..299) {
                Result.success(Unit)
            } else {
                val body = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val err = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Could not disconnect Instagram account."
                Result.failure(IllegalStateException(err))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Could not disconnect Instagram account."))
        }
    }
}
