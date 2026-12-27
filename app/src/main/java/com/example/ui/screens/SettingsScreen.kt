package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BrandConfig
import com.example.data.AVATAR_PRESETS
import com.example.data.AbuseReport
import com.example.data.AccentTheme
import com.example.data.BlockedSource
import com.example.data.InstagramConnection
import com.example.data.ThemeMode
import com.example.data.UserAccount
import com.example.data.UserSettings
import com.example.data.safeEnum
import com.example.ui.components.AvatarBadge
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.shareJsonExport
import com.example.ui.theme.MintFresh
import com.example.ui.theme.SunshineYellow

@Composable
fun SettingsScreen(
    account: UserAccount,
    settings: UserSettings,
    reports: List<AbuseReport>,
    blocks: List<BlockedSource>,
    instagramConnection: InstagramConnection = InstagramConnection(),
    isBusy: Boolean = false,
    buildExportJson: () -> String,
    onBack: () -> Unit,
    onUpdateProfile: (displayName: String, bio: String, avatarPreset: String, promptText: String) -> Unit,
    onChangeUsername: (String) -> Unit,
    onUpdateSettings: (UserSettings) -> Unit,
    onConnectInstagram: () -> Unit = {},
    onDisconnectInstagram: (deleteMessages: Boolean) -> Unit = {},
    onAppealReport: (reportId: String, note: String) -> Unit,
    onRemoveBlock: (blockId: String) -> Unit,
    onOpenCrisisResources: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onToast: (String) -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var displayName by remember(account.displayName) { mutableStateOf(account.displayName) }
    var bio by remember(account.bio) { mutableStateOf(account.bio) }
    var avatarPreset by remember(account.avatarPreset) { mutableStateOf(account.avatarPreset) }
    var newUsername by remember(account.username) { mutableStateOf(account.username) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDisconnectIgConfirm by remember { mutableStateOf(false) }
    var deleteIgHistory by remember { mutableStateOf(false) }
    var appealTarget by remember { mutableStateOf<AbuseReport?>(null) }
    var appealNote by remember { mutableStateOf("") }

    if (showDisconnectIgConfirm) {
        AlertDialog(
            onDismissRequest = { showDisconnectIgConfirm = false },
            title = { Text("Disconnect Instagram?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Blaboo will stop receiving incoming Instagram DMs and remove your stored access token immediately.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { deleteIgHistory = !deleteIgHistory },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = deleteIgHistory,
                            onCheckedChange = { deleteIgHistory = it },
                        )
                        Text(
                            "Also delete imported Instagram DMs from my inbox",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val removeMsgs = deleteIgHistory
                        showDisconnectIgConfirm = false
                        deleteIgHistory = false
                        onDisconnectInstagram(removeMsgs)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Disconnect")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectIgConfirm = false }) { Text("Cancel") }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete account & all data?") },
            text = {
                Text(
                    "This permanently deletes your @${account.username} link, inbox messages, replies, published cards, reports, and settings. This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; onDeleteAccount() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }

    if (appealTarget != null) {
        AlertDialog(
            onDismissRequest = { appealTarget = null },
            title = { Text("Appeal report decision") },
            text = {
                OutlinedTextField(
                    value = appealNote,
                    onValueChange = { if (it.length <= 300) appealNote = it },
                    label = { Text("Why should this be re-reviewed?") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAppealReport(appealTarget!!.id, appealNote)
                    appealNote = ""
                    appealTarget = null
                }) {
                    Text("Submit Appeal")
                }
            },
            dismissButton = {
                TextButton(onClick = { appealTarget = null }) { Text("Cancel") }
            },
        )
    }

    val currentThemeMode = safeEnum(settings.themeMode, ThemeMode.SYSTEM)
    val currentAccent = safeEnum(settings.accentTheme, AccentTheme.ELECTRIC)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Profile & Safety", style = MaterialTheme.typography.titleLarge)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Profile Editor
                SectionCard(icon = Icons.Rounded.Person, title = "Public Profile") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(AVATAR_PRESETS) { preset ->
                            val selected = avatarPreset == preset.id
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (selected) 3.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .padding(3.dp)
                                    .clickable { avatarPreset = preset.id },
                                contentAlignment = Alignment.Center,
                            ) {
                                AvatarBadge(presetId = preset.id, size = 40.dp)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= BrandConfig.MAX_DISPLAY_NAME_LENGTH) displayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { if (it.length <= BrandConfig.MAX_BIO_LENGTH) bio = it },
                        label = { Text("Biography") },
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onUpdateProfile(displayName, bio, avatarPreset, "") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Save Profile")
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newUsername,
                            onValueChange = { newUsername = it.replace(" ", "").removePrefix("@") },
                            label = { Text("Change @handle") },
                            prefix = { Text("@") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = { onChangeUsername(newUsername) },
                            enabled = newUsername.isNotBlank() && !newUsername.equals(account.username, ignoreCase = false),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(50.dp),
                        ) {
                            Text("Update")
                        }
                    }
                }

                // Connect Instagram
                SectionCard(icon = Icons.Rounded.Forum, title = "Connect Instagram") {
                    val isConnected = instagramConnection.isConnected
                    val statusUpper = instagramConnection.status.uppercase()
                    val statusBg = when (statusUpper) {
                        "CONNECTED" -> MintFresh.copy(alpha = 0.2f)
                        "EXPIRED", "ERROR" -> SunshineYellow.copy(alpha = 0.4f)
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (instagramConnection.igUsername.isNotBlank()) {
                                    "@${instagramConnection.igUsername}"
                                } else {
                                    "No Instagram account connected"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (isConnected) {
                                    "Receiving DMs via Meta Graph API webhook"
                                } else {
                                    "Optional — lets visitors message you via Instagram DM"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(shape = RoundedCornerShape(50), color = statusBg) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (isConnected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp), tint = MintFresh)
                                } else if (statusUpper == "EXPIRED" || statusUpper == "ERROR") {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                                Text(
                                    text = statusUpper,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Permissions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(instagramConnection.permissionStatus.ifBlank { "MISSING" }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Webhook", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(instagramConnection.webhookStatus.ifBlank { "PENDING" }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Last sync", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = instagramConnection.lastSyncedAt?.let { formatRelativeTime(it) } ?: "Never",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    if (instagramConnection.lastError.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = instagramConnection.lastError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onConnectInstagram,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("connect_instagram_button"),
                        ) {
                            Text(if (isConnected || statusUpper == "EXPIRED" || statusUpper == "ERROR") "Reconnect" else "Connect Instagram")
                        }
                        if (isConnected || statusUpper == "EXPIRED" || statusUpper == "ERROR") {
                            OutlinedButton(
                                onClick = { showDisconnectIgConfirm = true },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("disconnect_instagram_button"),
                            ) {
                                Text("Disconnect")
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Setup requirements: an Instagram Professional (Business or Creator) account, a configured Meta Developer App with instagram_business_basic and instagram_business_manage_messages approved in App Review, and webhook subscription active on your backend. Anonymous drops continue working without Instagram.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // Appearance
                SectionCard(icon = Icons.Rounded.Palette, title = "Appearance") {
                    Text("Theme mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = currentThemeMode == mode,
                                onClick = { onUpdateSettings(settings.copy(themeMode = mode.name)) },
                                label = { Text(mode.label) },
                                modifier = Modifier.weight(1f).height(48.dp),
                            )
                        }
                    }
                    Text("Accent vibe", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AccentTheme.entries) { accent ->
                            FilterChip(
                                selected = currentAccent == accent,
                                onClick = { onUpdateSettings(settings.copy(accentTheme = accent.name)) },
                                label = { Text(accent.label) },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                    }
                }

                // Privacy & Moderation
                SectionCard(icon = Icons.Rounded.Shield, title = "Privacy & Safety Filters") {
                    ToggleRow(
                        title = "Accept anonymous drops",
                        subtitle = "Pause to temporarily close your drop box.",
                        checked = settings.acceptingMessages,
                        onCheckedChange = { onUpdateSettings(settings.copy(acceptingMessages = it)) },
                    )
                    ToggleRow(
                        title = "Filter sensitive tone",
                        subtitle = "Route potentially harsh notes to Filtered tab.",
                        checked = settings.filterSensitive,
                        onCheckedChange = { onUpdateSettings(settings.copy(filterSensitive = it)) },
                    )
                    ToggleRow(
                        title = "Block links in drops",
                        subtitle = "Prevents phishing & spam URLs in your inbox.",
                        checked = settings.blockLinksInMessages,
                        onCheckedChange = { onUpdateSettings(settings.copy(blockLinksInMessages = it)) },
                    )
                    ToggleRow(
                        title = "Default card watermark",
                        subtitle = "Include your link on exported story cards.",
                        checked = settings.showWatermarkOnCards,
                        onCheckedChange = { onUpdateSettings(settings.copy(showWatermarkOnCards = it)) },
                    )
                    OutlinedButton(
                        onClick = onOpenCrisisResources,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Safety & Crisis Resources")
                    }
                }

                // Notifications
                SectionCard(icon = Icons.Rounded.Notifications, title = "Notifications") {
                    ToggleRow(
                        title = "New drop alerts",
                        subtitle = "Get notified when a note lands.",
                        checked = settings.notifyNewMessages,
                        onCheckedChange = { onUpdateSettings(settings.copy(notifyNewMessages = it)) },
                    )
                    ToggleRow(
                        title = "Moderation alerts",
                        subtitle = "Important safety & review events.",
                        checked = settings.notifyModeration,
                        onCheckedChange = { onUpdateSettings(settings.copy(notifyModeration = it)) },
                    )
                    ToggleRow(
                        title = "Hide content on lock screen",
                        subtitle = "Never preview raw anonymous text in alerts.",
                        checked = settings.lockScreenPrivacy,
                        onCheckedChange = { onUpdateSettings(settings.copy(lockScreenPrivacy = it)) },
                    )
                }

                // Blocklist
                SectionCard(icon = Icons.Rounded.Block, title = "Blocked Source Tokens (${blocks.size})") {
                    if (blocks.isEmpty()) {
                        Text(
                            "No blocked source tokens yet. Block from any inbox message to add one.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        blocks.forEach { blk ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(blk.sourceToken, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        blk.reason.ifBlank { "Blocked" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { onRemoveBlock(blk.id) }) { Text("Unblock") }
                            }
                        }
                    }
                }

                // Reports & Appeals
                SectionCard(icon = Icons.Rounded.Flag, title = "Reports & Appeals (${reports.size})") {
                    if (reports.isEmpty()) {
                        Text(
                            "No submitted reports.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        reports.forEach { rep ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rep.reason, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Status: ${rep.status}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (rep.status != "CLOSED" && rep.status != "APPEALED") {
                                    TextButton(onClick = { appealTarget = rep }) { Text("Appeal") }
                                }
                            }
                        }
                    }
                }

                // Data, Privacy & Account Actions
                SectionCard(icon = Icons.Rounded.Lock, title = "Data & Account") {
                    Text(
                        "Account email (private): ${account.email.ifBlank { "Hidden" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            val ok = shareJsonExport(context, buildExportJson())
                            if (!ok) onToast("Couldn't export data.")
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_data_button"),
                    ) {
                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Account Data (JSON)")
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                    Button(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("delete_account_button"),
                    ) {
                        Icon(Icons.Rounded.DeleteForever, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Delete Account & Data")
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
