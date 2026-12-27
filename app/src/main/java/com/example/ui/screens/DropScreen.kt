package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BrandConfig
import com.example.data.PromptLibrary
import com.example.data.PublicProfile
import com.example.data.ReportTargetType
import com.example.data.UserAccount
import com.example.ui.components.AvatarBadge
import com.example.ui.components.ReportDialog
import com.example.ui.theme.CoralPink
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.launch

@Composable
fun DropScreen(
    currentAccount: UserAccount,
    activeProfiles: List<PublicProfile>,
    initialHandle: String?,
    blockLinks: Boolean,
    isBusy: Boolean,
    onLookupProfile: suspend (String) -> Result<PublicProfile?>,
    onSendDrop: (
        recipient: PublicProfile,
        text: String,
        promptTag: String,
        blockLinks: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) -> Unit,
    onReportProfile: (targetId: String, reason: String, details: String) -> Unit,
    onClearInitialHandle: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var handleInput by remember { mutableStateOf(initialHandle ?: "") }
    var selectedProfile by remember { mutableStateOf<PublicProfile?>(null) }
    var lookupError by remember { mutableStateOf<String?>(null) }
    var isSearching by remember { mutableStateOf(false) }

    var messageText by remember { mutableStateOf("") }
    var selectedPromptTag by remember { mutableStateOf("") }
    var sendError by remember { mutableStateOf<String?>(null) }
    var sentSuccess by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialHandle) {
        if (!initialHandle.isNullOrBlank()) {
            handleInput = initialHandle
            isSearching = true
            lookupError = null
            onLookupProfile(initialHandle).onSuccess { found ->
                selectedProfile = found
                if (found == null) lookupError = "No profile found for @$initialHandle."
            }.onFailure {
                lookupError = "Couldn't load @$initialHandle."
            }
            isSearching = false
            onClearInitialHandle()
        }
    }

    if (showReportDialog && selectedProfile != null) {
        ReportDialog(
            title = "Report @${selectedProfile!!.username}",
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                onReportProfile(selectedProfile!!.usernameLower, reason, details)
                showReportDialog = false
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Drop a note", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Look up any @handle — your identity is never stored with the drop.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Handle search bar
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = { handleInput = it.replace(" ", "").removePrefix("@") },
                        placeholder = { Text("Enter @username") },
                        prefix = { Text("@") },
                        singleLine = true,
                        trailingIcon = {
                            if (handleInput.isNotEmpty()) {
                                IconButton(onClick = { handleInput = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear handle")
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f).testTag("drop_handle_input"),
                    )
                    Button(
                        onClick = {
                            if (handleInput.isBlank()) return@Button
                            scope.launch {
                                isSearching = true
                                lookupError = null
                                sentSuccess = false
                                sendError = null
                                onLookupProfile(handleInput).onSuccess { found ->
                                    selectedProfile = found
                                    if (found == null) lookupError = "No profile found for @$handleInput."
                                }.onFailure {
                                    lookupError = "Search failed. Please try again."
                                }
                                isSearching = false
                            }
                        },
                        enabled = handleInput.isNotBlank() && !isSearching,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.height(54.dp).testTag("drop_lookup_button"),
                    ) {
                        if (isSearching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        else Icon(Icons.Rounded.Search, contentDescription = "Find user")
                    }
                }
            }

            if (lookupError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            lookupError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            // Active recipient composer
            if (selectedProfile != null) {
                val target = selectedProfile!!
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(Brush.linearGradient(listOf(ElectricPurple, CoralPink)))
                            .padding(20.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AvatarBadge(presetId = target.avatarPreset, displayName = target.displayName, size = 48.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(target.displayName, style = MaterialTheme.typography.titleLarge, color = Color.White)
                                        Text(
                                            "@${target.username}" + if (target.ownerUid == currentAccount.uid) " · You" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                                Row {
                                    IconButton(onClick = { showReportDialog = true }) {
                                        Icon(Icons.Rounded.Flag, contentDescription = "Report profile", tint = Color.White)
                                    }
                                    IconButton(onClick = { selectedProfile = null; sentSuccess = false }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Close composer", tint = Color.White)
                                    }
                                }
                            }

                            if (target.promptText.isNotBlank() || target.bio.isNotBlank()) {
                                Text(
                                    text = target.promptText.ifBlank { target.bio },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                )
                            }

                            AnimatedVisibility(visible = sentSuccess) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.White,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, null, tint = SuccessGreen, modifier = Modifier.size(38.dp))
                                        Text("Drop delivered!", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            "Your anonymous note is now waiting in @${target.username}'s private inbox.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                        OutlinedButton(
                                            onClick = { sentSuccess = false; messageText = ""; selectedPromptTag = "" },
                                            shape = RoundedCornerShape(14.dp),
                                        ) {
                                            Text("Send another")
                                        }
                                    }
                                }
                            }

                            if (!sentSuccess) {
                                OutlinedTextField(
                                    value = messageText,
                                    onValueChange = {
                                        if (it.length <= BrandConfig.MAX_MESSAGE_LENGTH) {
                                            messageText = it
                                            sendError = null
                                        }
                                    },
                                    placeholder = { Text("Ask something fun, kind, or curious...") },
                                    minLines = 3,
                                    maxLines = 5,
                                    shape = RoundedCornerShape(20.dp),
                                    supportingText = {
                                        Text(
                                            "${messageText.length}/${BrandConfig.MAX_MESSAGE_LENGTH}",
                                            color = Color.White.copy(alpha = 0.9f),
                                        )
                                    },
                                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White.copy(alpha = 0.96f),
                                        focusedTextColor = Color(0xFF1A1625),
                                        unfocusedTextColor = Color(0xFF1A1625),
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("drop_message_input"),
                                )

                                // Quick prompt suggestions
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(PromptLibrary.curatedPrompts.take(8)) { prompt ->
                                        SuggestionChip(
                                            onClick = {
                                                messageText = prompt.text.take(BrandConfig.MAX_MESSAGE_LENGTH)
                                                selectedPromptTag = prompt.category
                                                sendError = null
                                            },
                                            label = { Text(prompt.category, maxLines = 1) },
                                            icon = { Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(14.dp)) },
                                        )
                                    }
                                }

                                if (sendError != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White.copy(alpha = 0.92f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            sendError ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(10.dp),
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        sendError = null
                                        onSendDrop(
                                            target,
                                            messageText,
                                            selectedPromptTag,
                                            blockLinks,
                                            { sentSuccess = true; messageText = "" },
                                            { err -> sendError = err },
                                        )
                                    },
                                    enabled = messageText.trim().isNotEmpty() && !isBusy && target.acceptingMessages,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF1A1625),
                                        contentColor = Color.White,
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("send_anonymous_drop_button"),
                                ) {
                                    if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                                    else {
                                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Send Anonymously")
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.Lock, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Zero sender identity saved · Protected by safety filters",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Discover active profiles (real Firestore query!)
            item {
                Text("Active drop boxes", style = MaterialTheme.typography.titleLarge)
            }

            if (activeProfiles.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "No active profiles yet. Search a @handle above to send an anonymous note.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(activeProfiles, key = { it.usernameLower }) { profile ->
                    val isSelf = profile.ownerUid == currentAccount.uid
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedProfile = profile
                                handleInput = profile.username
                                sentSuccess = false
                                sendError = null
                                lookupError = null
                            }
                            .testTag("profile_card_${profile.usernameLower}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarBadge(presetId = profile.avatarPreset, displayName = profile.displayName, size = 48.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
                                    if (isSelf) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                        ) {
                                            Text(
                                                "Your link",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "@${profile.username}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (profile.bio.isNotBlank()) {
                                    Text(
                                        profile.bio,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Icon(Icons.Rounded.Send, contentDescription = "Send drop", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}
