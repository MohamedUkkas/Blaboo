package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BrandConfig
import com.example.data.AnonymousMessage
import com.example.data.CardTemplate
import com.example.data.ReplyCard
import com.example.data.UserAccount
import com.example.ui.components.StoryCardPreview
import com.example.ui.components.renderStoryCardBitmap
import com.example.ui.components.saveBitmapToGallery
import com.example.ui.components.shareBitmapViaSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReplyStudioScreen(
    account: UserAccount,
    message: AnonymousMessage,
    existingReply: ReplyCard?,
    defaultShowWatermark: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSaveReply: (
        responseText: String,
        template: CardTemplate,
        showIdentity: Boolean,
        showWatermark: Boolean,
        publishToCommunity: Boolean,
        existingReplyId: String?,
        onSaved: (String) -> Unit,
    ) -> Unit,
    onToast: (String) -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var responseText by remember(existingReply) { mutableStateOf(existingReply?.responseText ?: "") }
    var template by remember(existingReply) { mutableStateOf(existingReply?.templateEnum() ?: CardTemplate.PLAYFUL) }
    var showIdentity by remember(existingReply) { mutableStateOf(existingReply?.showIdentity ?: true) }
    var showWatermark by remember(existingReply) { mutableStateOf(existingReply?.showWatermark ?: defaultShowWatermark) }
    var consentPublish by remember(existingReply) {
        mutableStateOf(existingReply?.publicationStatus == "PUBLISHED")
    }
    var rendering by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to inbox")
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Story Card Studio", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Customize & explicitly approve before publishing.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Live Card Preview
                StoryCardPreview(
                    questionText = message.content,
                    responseText = responseText,
                    template = template,
                    username = account.username,
                    showIdentity = showIdentity,
                    showWatermark = showWatermark,
                )

                // Template Selector
                Text("Card style", style = MaterialTheme.typography.titleSmall)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 8.dp),
                ) {
                    items(CardTemplate.entries) { item ->
                        FilterChip(
                            selected = template == item,
                            onClick = { template = item },
                            label = { Text(item.label) },
                            leadingIcon = if (template == item) {
                                { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }

                // Reply Input
                OutlinedTextField(
                    value = responseText,
                    onValueChange = { if (it.length <= BrandConfig.MAX_RESPONSE_LENGTH) responseText = it },
                    label = { Text("Your reply") },
                    placeholder = { Text("Type your answer here...") },
                    minLines = 3,
                    maxLines = 5,
                    supportingText = { Text("${responseText.length}/${BrandConfig.MAX_RESPONSE_LENGTH}") },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().testTag("reply_response_input"),
                )

                // Customization & Explicit Consent Controls
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Show my @handle", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Sender identity is never included.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = showIdentity, onCheckedChange = { showIdentity = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${BrandConfig.APP_NAME} watermark", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Adds your drop link at the bottom of exported PNGs.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = showWatermark, onCheckedChange = { showWatermark = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Public, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Publish to Community feed", style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    "I explicitly approve showing this Q&A card publicly.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = consentPublish, onCheckedChange = { consentPublish = it })
                        }
                    }
                }

                // Save / Share / Download Actions
                Button(
                    onClick = {
                        onSaveReply(
                            responseText,
                            template,
                            showIdentity,
                            showWatermark,
                            consentPublish,
                            existingReply?.id,
                        ) {}
                    },
                    enabled = responseText.trim().isNotEmpty() && !isBusy,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_reply_button"),
                ) {
                    if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (consentPublish) "Save & Publish Card" else "Save Reply Privately")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            if (responseText.isBlank()) {
                                onToast("Write a reply first to export your card.")
                                return@OutlinedButton
                            }
                            scope.launch {
                                rendering = true
                                val ok = withContext(Dispatchers.Default) {
                                    val bmp = renderStoryCardBitmap(
                                        questionText = message.content,
                                        responseText = responseText,
                                        template = template,
                                        username = account.username,
                                        showIdentity = showIdentity,
                                        showWatermark = showWatermark,
                                    )
                                    shareBitmapViaSheet(context, bmp)
                                }
                                rendering = false
                                if (!ok) onToast("Couldn't open share sheet.")
                            }
                        },
                        enabled = !rendering,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("share_card_png_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share PNG")
                    }

                    OutlinedButton(
                        onClick = {
                            if (responseText.isBlank()) {
                                onToast("Write a reply first to download your card.")
                                return@OutlinedButton
                            }
                            scope.launch {
                                rendering = true
                                val ok = withContext(Dispatchers.Default) {
                                    val bmp = renderStoryCardBitmap(
                                        questionText = message.content,
                                        responseText = responseText,
                                        template = template,
                                        username = account.username,
                                        showIdentity = showIdentity,
                                        showWatermark = showWatermark,
                                    )
                                    saveBitmapToGallery(context, bmp)
                                }
                                rendering = false
                                onToast(
                                    if (ok) "Saved 1080×1920 PNG to Pictures/Blaboo!"
                                    else "Couldn't save image — try Share PNG instead."
                                )
                            }
                        },
                        enabled = !rendering,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("download_card_png_button"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save PNG")
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
