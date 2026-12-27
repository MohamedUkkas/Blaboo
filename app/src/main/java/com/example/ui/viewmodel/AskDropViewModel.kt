package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AbuseReport
import com.example.data.AccentTheme
import com.example.data.AnonymousMessage
import com.example.data.AskDropRepository
import com.example.data.BlockedSource
import com.example.data.CardTemplate
import com.example.data.ClientRateLimiter
import com.example.data.InstagramConnection
import com.example.data.InstagramIdentity
import com.example.data.MessageStatus
import com.example.data.ModerationAssessment
import com.example.data.ModerationEngine
import com.example.data.ModerationStatus
import com.example.data.NotificationItem
import com.example.data.PromptLibrary
import com.example.data.PublicProfile
import com.example.data.PublishedCard
import com.example.data.QuestionPrompt
import com.example.data.ReplyCard
import com.example.data.ReportTargetType
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.UserSettings
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AskDropViewModel(
    val repository: AskDropRepository,
    val currentUserId: String,
) : ViewModel() {

    private val rateLimiter = ClientRateLimiter()

    private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError, "Unable to load $label")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val accountState: StateFlow<UiState<UserAccount?>> =
        repository.observeUserAccount(currentUserId).asUiState("account")

    val settings: StateFlow<UserSettings> =
        repository.observeSettings(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing settings", firestoreError ?: error)
                emit(UserSettings())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UserSettings())

    val messagesState: StateFlow<UiState<List<AnonymousMessage>>> =
        repository.observeMessages(currentUserId).asUiState("inbox")

    val instagramConnection: StateFlow<InstagramConnection> =
        repository.observeInstagramConnection(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), InstagramConnection())

    val instagramIdentities: StateFlow<Map<String, InstagramIdentity>> =
        repository.observeInstagramIdentities(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val replies: StateFlow<List<ReplyCard>> =
        repository.observeReplies(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val notifications: StateFlow<List<NotificationItem>> =
        repository.observeNotifications(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val reports: StateFlow<List<AbuseReport>> =
        repository.observeReports(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val blocks: StateFlow<List<BlockedSource>> =
        repository.observeBlocks(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activeProfiles: StateFlow<List<PublicProfile>> =
        repository.observeActiveProfiles()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val publishedCards: StateFlow<List<PublishedCard>> =
        repository.observePublishedCards()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val questionPrompts: StateFlow<List<QuestionPrompt>> =
        repository.observeQuestionPrompts()
            .catch { emit(PromptLibrary.curatedPrompts) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PromptLibrary.curatedPrompts)

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _crisisAlertVisible = MutableStateFlow(false)
    val crisisAlertVisible: StateFlow<Boolean> = _crisisAlertVisible.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun showMessage(msg: String) {
        _toastMessage.value = msg
    }

    fun clearMessage() {
        _toastMessage.value = null
    }

    fun dismissCrisisAlert() {
        _crisisAlertVisible.value = false
    }

    fun openCrisisAlert() {
        _crisisAlertVisible.value = true
    }

    suspend fun checkUsernameAvailability(username: String): Result<Boolean> =
        repository.isUsernameAvailable(username, currentUserId)

    suspend fun lookupProfile(username: String): Result<PublicProfile?> =
        repository.lookupPublicProfile(username)

    fun completeOnboarding(
        username: String,
        displayName: String,
        bio: String,
        avatarPreset: String,
        acceptingMessages: Boolean,
        filterSensitive: Boolean,
        accentTheme: AccentTheme,
        promptText: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.completeOnboarding(
                username = username,
                displayName = displayName,
                bio = bio,
                avatarPreset = avatarPreset,
                acceptingMessages = acceptingMessages,
                filterSensitive = filterSensitive,
                accentTheme = accentTheme,
                promptText = promptText,
            )
            _isBusy.value = false
            result.onSuccess {
                showMessage("Your drop link is live!")
                onDone()
            }.onFailure {
                showMessage(friendlyFirestoreMessage(it, "Could not finish setup."))
            }
        }
    }

    fun updateProfile(
        account: UserAccount,
        displayName: String,
        bio: String,
        avatarPreset: String,
        promptText: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateProfile(account, displayName, bio, avatarPreset, promptText)
            _isBusy.value = false
            result.onSuccess {
                showMessage("Profile saved!")
                onSuccess()
            }.onFailure {
                showMessage(friendlyFirestoreMessage(it, "Could not update profile."))
            }
        }
    }

    fun changeUsername(
        account: UserAccount,
        currentSettings: UserSettings,
        newUsername: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.changeUsername(account, currentSettings, newUsername)
            _isBusy.value = false
            result.onSuccess {
                showMessage("Handle updated to @$newUsername")
                onSuccess()
            }.onFailure {
                showMessage(friendlyFirestoreMessage(it, "Could not change handle."))
            }
        }
    }

    fun updateSettings(account: UserAccount, updated: UserSettings) {
        viewModelScope.launch {
            val result = repository.updateSettings(account, updated)
            result.onFailure {
                showMessage(friendlyFirestoreMessage(it, "Could not save setting."))
            }
        }
    }

    fun sendAnonymousDrop(
        recipient: PublicProfile,
        rawText: String,
        promptTag: String,
        blockLinks: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val cooldown = rateLimiter.remainingCooldownSeconds()
        if (cooldown > 0) {
            onError("Easy there! Please wait ${cooldown}s before sending another drop.")
            return
        }
        val assessment: ModerationAssessment = ModerationEngine.assessMessage(
            rawContent = rawText,
            filterSensitive = recipient.filterSensitive,
            blockLinks = blockLinks,
            lastMessageSentText = rateLimiter.lastSentText(),
        )
        if (assessment.selfHarmDetected) {
            _crisisAlertVisible.value = true
            onError(assessment.reason ?: "Support resources are available if you need someone to talk to.")
            return
        }
        if (assessment.blocked) {
            onError(assessment.reason ?: "This message could not be sent.")
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitAnonymousMessage(
                recipient = recipient,
                content = rawText,
                promptTag = promptTag,
                moderationStatus = assessment.status,
            )
            _isBusy.value = false
            res.onSuccess {
                rateLimiter.recordSent(ModerationEngine.sanitizeText(rawText))
                onSuccess()
            }.onFailure {
                onError(friendlyFirestoreMessage(it, "Couldn't send your drop right now."))
            }
        }
    }

    fun updateMessageStatus(messageId: String, status: MessageStatus) {
        viewModelScope.launch {
            repository.updateMessage(messageId, status = status).onFailure {
                showMessage(friendlyFirestoreMessage(it))
            }
        }
    }

    fun toggleMessageStar(message: AnonymousMessage) {
        viewModelScope.launch {
            repository.updateMessage(message.id, starred = !message.starred).onFailure {
                showMessage(friendlyFirestoreMessage(it))
            }
        }
    }

    fun hideOrRestoreMessage(message: AnonymousMessage, hide: Boolean) {
        viewModelScope.launch {
            val next = if (hide) ModerationStatus.HIDDEN else ModerationStatus.CLEAN
            repository.updateMessage(message.id, moderationStatus = next).onFailure {
                showMessage(friendlyFirestoreMessage(it))
            }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(messageId).onSuccess {
                showMessage("Drop deleted.")
            }.onFailure {
                showMessage(friendlyFirestoreMessage(it))
            }
        }
    }

    fun saveReply(
        account: UserAccount,
        message: AnonymousMessage,
        responseText: String,
        template: CardTemplate,
        showIdentity: Boolean,
        showWatermark: Boolean,
        publishToCommunity: Boolean,
        existingReplyId: String? = null,
        onSaved: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveReplyCard(
                account = account,
                message = message,
                responseText = responseText,
                template = template,
                showIdentity = showIdentity,
                showWatermark = showWatermark,
                publishToCommunity = publishToCommunity,
                existingReplyId = existingReplyId,
            )
            _isBusy.value = false
            res.onSuccess { replyId ->
                showMessage(
                    if (publishToCommunity) "Reply card published with your consent!"
                    else "Reply card saved privately."
                )
                onSaved(replyId)
            }.onFailure {
                showMessage(friendlyFirestoreMessage(it, "Could not save reply card."))
            }
        }
    }

    fun deletePublishedCard(cardId: String) {
        viewModelScope.launch {
            repository.deletePublishedCard(cardId).onSuccess {
                showMessage("Removed from community showcase.")
            }.onFailure {
                showMessage(friendlyFirestoreMessage(it))
            }
        }
    }

    fun submitReport(targetType: ReportTargetType, targetId: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, reason, details).onSuccess {
                showMessage("Report submitted. Thank you for keeping things safe.")
            }.onFailure {
                showMessage(friendlyFirestoreMessage(it))
            }
        }
    }

    fun appealReport(reportId: String, note: String) {
        viewModelScope.launch {
            repository.appealReport(reportId, note).onSuccess {
                showMessage("Appeal recorded for review.")
            }.onFailure {
                showMessage(friendlyFirestoreMessage(it))
            }
        }
    }

    fun blockSourceFromMessage(message: AnonymousMessage, reason: String) {
        viewModelScope.launch {
            repository.addBlockToken(seedForBlock = message.id, reason = reason).onSuccess {
                repository.updateMessage(message.id, status = MessageStatus.ARCHIVED, moderationStatus = ModerationStatus.HIDDEN)
                showMessage("Source token blocked and message hidden.")
            }.onFailure {
                showMessage(friendlyFirestoreMessage(it))
            }
        }
    }

    private suspend fun AskDropRepository.addBlockToken(seedForBlock: String, reason: String): Result<Unit> =
        this.addBlockToken(rawSeed = seedForBlock, reason = reason)

    fun removeBlock(blockId: String) {
        viewModelScope.launch {
            repository.removeBlock(blockId).onSuccess {
                showMessage("Block removed.")
            }.onFailure {
                showMessage(friendlyFirestoreMessage(it))
            }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun markAllNotificationsRead(items: List<NotificationItem>) {
        viewModelScope.launch {
            repository.markAllNotificationsRead(items)
        }
    }

    fun deleteAccount(account: UserAccount?, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteAccountData(account)
            _isBusy.value = false
            res.onSuccess {
                onDeleted()
            }.onFailure {
                showMessage(friendlyFirestoreMessage(it, "Could not delete account data."))
            }
        }
    }

    fun startInstagramConnect(onOpenUrl: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.startInstagramOAuth()
            _isBusy.value = false
            res.onSuccess { authUrl ->
                onOpenUrl(authUrl)
            }.onFailure { err ->
                showMessage(err.message ?: "Instagram integration is awaiting Meta app setup.")
            }
        }
    }

    fun disconnectInstagram(deleteMessages: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.disconnectInstagram(deleteMessages)
            _isBusy.value = false
            res.onSuccess {
                showMessage(
                    if (deleteMessages) "Instagram disconnected and DM history removed."
                    else "Instagram disconnected."
                )
            }.onFailure { err ->
                showMessage(err.message ?: "Could not disconnect Instagram.")
            }
        }
    }

    private companion object {
        const val TAG = "AskDropVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
