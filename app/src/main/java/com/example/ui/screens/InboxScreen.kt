package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AnonymousMessage
import com.example.data.InstagramIdentity
import com.example.data.MessageStatus
import com.example.data.ModerationStatus
import com.example.data.ReportTargetType
import com.example.data.UiState
import com.example.ui.components.EmptyInboxArtwork
import com.example.ui.components.ReportDialog
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.CoralPink
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MintFresh
import com.example.ui.theme.SunsetOrange
import com.example.ui.theme.SunshineYellow

private enum class InboxFilter(val label: String) {
    ALL("All"),
    ANONYMOUS("Anonymous"),
    INSTAGRAM("Instagram"),
    UNREAD("Unread"),
    READ("Read"),
    SAVED("Saved"),
    ARCHIVED("Archived"),
    FLAGGED("Filtered"),
}

@Composable
fun InboxScreen(
    messagesState: UiState<List<AnonymousMessage>>,
    instagramIdentities: Map<String, InstagramIdentity> = emptyMap(),
    onReplyMessage: (AnonymousMessage) -> Unit,
    onMarkRead: (AnonymousMessage) -> Unit,
    onToggleStar: (AnonymousMessage) -> Unit,
    onArchive: (AnonymousMessage) -> Unit,
    onDelete: (AnonymousMessage) -> Unit,
    onReport: (targetType: ReportTargetType, targetId: String, reason: String, details: String) -> Unit,
    onBlockSource: (AnonymousMessage, String) -> Unit,
    onGoToDrop: () -> Unit,
) {
    var filter by remember { mutableStateOf(InboxFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var newestFirst by remember { mutableStateOf(true) }
    var reportTarget by remember { mutableStateOf<AnonymousMessage?>(null) }

    if (reportTarget != null) {
        val target = reportTarget!!
        ReportDialog(
            title = "Report this drop",
            onDismiss = { reportTarget = null },
            onSubmit = { reason, details ->
                onReport(ReportTargetType.MESSAGE, target.id, reason, details)
                reportTarget = null
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Inbox", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Anonymous notes stay private · Verified IG DMs labeled clearly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { newestFirst = !newestFirst }) {
                    Icon(Icons.Rounded.SwapVert, contentDescription = "Toggle sort order")
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search messages or prompt tags...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("inbox_search_input"),
            )

            Spacer(Modifier.height(10.dp))

            // Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(InboxFilter.entries) { item ->
                    FilterChip(
                        selected = filter == item,
                        onClick = { filter = item },
                        label = { Text(item.label) },
                        modifier = Modifier.height(48.dp),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            when (messagesState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Text(
                                text = messagesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val all = messagesState.data
                    val filtered = remember(all, filter, searchQuery, newestFirst, instagramIdentities) {
                        all.filter { msg ->
                            val matchesFilter = when (filter) {
                                InboxFilter.ALL -> msg.messageStatusEnum() != MessageStatus.ARCHIVED &&
                                    msg.moderationStatusEnum() != ModerationStatus.HIDDEN
                                InboxFilter.ANONYMOUS -> !msg.isInstagramDm() &&
                                    msg.messageStatusEnum() != MessageStatus.ARCHIVED &&
                                    msg.moderationStatusEnum() != ModerationStatus.HIDDEN
                                InboxFilter.INSTAGRAM -> msg.isInstagramDm() &&
                                    msg.messageStatusEnum() != MessageStatus.ARCHIVED &&
                                    msg.moderationStatusEnum() != ModerationStatus.HIDDEN
                                InboxFilter.UNREAD -> msg.messageStatusEnum() == MessageStatus.UNREAD &&
                                    msg.moderationStatusEnum() != ModerationStatus.HIDDEN
                                InboxFilter.READ -> msg.messageStatusEnum() == MessageStatus.READ
                                InboxFilter.SAVED -> msg.starred
                                InboxFilter.ARCHIVED -> msg.messageStatusEnum() == MessageStatus.ARCHIVED
                                InboxFilter.FLAGGED -> msg.moderationStatusEnum() == ModerationStatus.FLAGGED ||
                                    msg.moderationStatusEnum() == ModerationStatus.HIDDEN
                            }
                            val q = searchQuery.trim().lowercase()
                            val igUsername = if (msg.isInstagramDm()) {
                                instagramIdentities[msg.instagramIdentityId]?.username?.lowercase().orEmpty()
                            } else {
                                ""
                            }
                            val matchesSearch = q.isEmpty() ||
                                msg.content.lowercase().contains(q) ||
                                msg.promptTag.lowercase().contains(q) ||
                                igUsername.contains(q)
                            matchesFilter && matchesSearch
                        }.let { list ->
                            if (newestFirst) list.sortedByDescending { it.createdAt?.seconds ?: 0L }
                            else list.sortedBy { it.createdAt?.seconds ?: 0L }
                        }
                    }

                    if (filtered.isEmpty()) {
                        EmptyInboxArtwork(
                            title = if (filter == InboxFilter.ALL) "No drops yet" else "Nothing in ${filter.label}",
                            subtitle = when (filter) {
                                InboxFilter.INSTAGRAM -> "Connect an Instagram Professional account in Settings to receive incoming DMs here."
                                InboxFilter.ALL -> "Share your link with friends or try sending an anonymous note to yourself right now."
                                else -> "Try switching filters or clearing your search."
                            },
                            ctaLabel = if (filter == InboxFilter.ALL) "Send a Test Drop" else null,
                            onCta = if (filter == InboxFilter.ALL) onGoToDrop else null,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(filtered, key = { it.id }) { msg ->
                                val identity = if (msg.isInstagramDm() && msg.instagramIdentityId.isNotBlank()) {
                                    instagramIdentities[msg.instagramIdentityId]
                                } else {
                                    null
                                }
                                InboxMessageCard(
                                    message = msg,
                                    instagramIdentity = identity,
                                    onReply = {
                                        onMarkRead(msg)
                                        onReplyMessage(msg)
                                    },
                                    onMarkRead = { onMarkRead(msg) },
                                    onToggleStar = { onToggleStar(msg) },
                                    onArchive = { onArchive(msg) },
                                    onDelete = { onDelete(msg) },
                                    onReport = { reportTarget = msg },
                                    onBlock = { onBlockSource(msg, "Blocked from inbox") },
                                )
                            }
                            item { Spacer(Modifier.height(12.dp)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxMessageCard(
    message: AnonymousMessage,
    instagramIdentity: InstagramIdentity?,
    onReply: () -> Unit,
    onMarkRead: () -> Unit,
    onToggleStar: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
) {
    val context = LocalContext.current
    val isUnread = message.messageStatusEnum() == MessageStatus.UNREAD
    val isFlagged = message.moderationStatusEnum() == ModerationStatus.FLAGGED
    val isInstagram = message.isInstagramDm()
    val verifiedUsername = if (isInstagram && instagramIdentity?.usernameVerified == true && instagramIdentity.username.isNotBlank()) {
        instagramIdentity.username
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (isUnread) 3.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onReply() }
            .testTag("inbox_message_card_${message.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isUnread) CoralPink else MaterialTheme.colorScheme.outline),
                    )
                    if (isInstagram) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(SunsetOrange, CoralPink, ElectricPurple),
                                    ),
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Forum,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    "Instagram",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    "Anonymous",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    Text(
                        text = formatRelativeTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!isInstagram && message.promptTag.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = message.promptTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (isFlagged) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SunshineYellow.copy(alpha = 0.45f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.WarningAmber, null, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Filtered", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                if (message.replyId.isNotBlank()) {
                    Text(
                        "Replied",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricPurple,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (isInstagram) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val picUrl = instagramIdentity?.profilePicUrl.orEmpty()
                        if (picUrl.isNotBlank()) {
                            AsyncImage(
                                model = picUrl,
                                contentDescription = verifiedUsername?.let { "@$it profile picture" } ?: "Instagram sender avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(36.dp).clip(CircleShape),
                            )
                        } else {
                            Icon(
                                Icons.Rounded.AccountCircle,
                                contentDescription = "Instagram sender avatar",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = verifiedUsername?.let { "@$it" } ?: "Instagram username unavailable",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (verifiedUsername != null) {
                                    Icon(
                                        Icons.Rounded.Verified,
                                        contentDescription = "Verified by Meta API",
                                        tint = ElectricPurple,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            val displayName = instagramIdentity?.displayName.orEmpty()
                            if (displayName.isNotBlank()) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (message.originVerified) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MintFresh.copy(alpha = 0.2f),
                            ) {
                                Text(
                                    "From Blaboo link",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
            )

            // Primary Reply + Secondary Actions Row (spacious on compact phones, all 48dp targets)
            var menuExpanded by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onReply,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp).testTag("reply_message_button"),
                    ) {
                        Icon(Icons.Rounded.Reply, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reply Card")
                    }
                    if (verifiedUsername != null) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://ig.me/m/$verifiedUsername")),
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp).testTag("open_instagram_dm_button"),
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("DM")
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleStar) {
                        Icon(
                            imageVector = if (message.starred) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = if (message.starred) "Remove from saved" else "Save message",
                            tint = if (message.starred) ElectricPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isUnread) {
                        IconButton(onClick = onMarkRead) {
                            Icon(Icons.Rounded.MarkEmailRead, contentDescription = "Mark as read")
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More message actions")
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Archive") },
                                leadingIcon = { Icon(Icons.Rounded.Archive, null) },
                                onClick = { menuExpanded = false; onArchive() },
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Report content") },
                                leadingIcon = { Icon(Icons.Rounded.Flag, null) },
                                onClick = { menuExpanded = false; onReport() },
                            )
                            if (!isInstagram) {
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text("Block sender token") },
                                    leadingIcon = { Icon(Icons.Rounded.Block, null) },
                                    onClick = { menuExpanded = false; onBlock() },
                                )
                            }
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menuExpanded = false; onDelete() },
                            )
                        }
                    }
                }
            }
        }
    }
}
