package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BrandConfig
import com.example.data.AVATAR_PRESETS
import com.example.data.AccentTheme
import com.example.data.ModerationEngine
import com.example.data.UsernameCheckResult
import com.example.ui.components.AvatarBadge
import com.example.ui.theme.CoralPink
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MintFresh
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SunsetOrange
import com.example.ui.viewmodel.AskDropViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    viewModel: AskDropViewModel,
    initialDisplayName: String,
) {
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var step by remember { mutableIntStateOf(0) }
    var username by remember { mutableStateOf("") }
    var usernameAvailable by remember { mutableStateOf<Boolean?>(null) }
    var usernameHint by remember { mutableStateOf<String?>(null) }
    var checkingUsername by remember { mutableStateOf(false) }
    var suggestionSeed by remember { mutableIntStateOf(0) }
    val suggestedHandles = remember(initialDisplayName, suggestionSeed) {
        ModerationEngine.suggestUsernames(displayName = initialDisplayName, seed = suggestionSeed)
    }

    var displayName by remember { mutableStateOf(initialDisplayName.take(BrandConfig.MAX_DISPLAY_NAME_LENGTH)) }
    var bio by remember { mutableStateOf("Ask me anything — keep it fun & honest!") }
    var avatarPreset by remember { mutableStateOf("electric") }
    var accentTheme by remember { mutableStateOf(AccentTheme.ELECTRIC) }
    var promptText by remember { mutableStateOf("Drop your wildest hot take or a song rec!") }
    var acceptingMessages by remember { mutableStateOf(true) }
    var filterSensitive by remember { mutableStateOf(true) }

    // Live debounced handle validation & availability check
    LaunchedEffect(username) {
        usernameAvailable = null
        if (username.isBlank()) {
            usernameHint = null
            checkingUsername = false
            return@LaunchedEffect
        }
        when (val check = ModerationEngine.validateUsername(username)) {
            is UsernameCheckResult.Invalid -> {
                usernameHint = check.message
                usernameAvailable = false
                checkingUsername = false
            }
            is UsernameCheckResult.Valid -> {
                checkingUsername = true
                usernameHint = "Checking availability..."
                delay(420)
                val res = viewModel.checkUsernameAvailability(check.normalized)
                checkingUsername = false
                res.onSuccess { available ->
                    usernameAvailable = available
                    usernameHint = if (available) "@${check.normalized} is yours!" else "That handle is already taken."
                }.onFailure {
                    usernameAvailable = null
                    usernameHint = "Couldn't verify right now — we'll check on save."
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (step > 0) {
                    IconButton(onClick = { step-- }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous step")
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
                Text(
                    text = "Step ${step + 1} of 3",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.size(48.dp))
            }

            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (step + 1) / 3f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
            )

            Spacer(Modifier.height(22.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                AnimatedContent(targetState = step, label = "onboarding_step") { currentStep ->
                    when (currentStep) {
                        0 -> {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("Claim your drop link", style = MaterialTheme.typography.displayMedium)
                                Text(
                                    "Pick a unique @handle friends can tap to send you anonymous notes.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedTextField(
                                    value = username,
                                    onValueChange = { input ->
                                        val cleaned = input.replace(" ", "").removePrefix("@")
                                        if (cleaned.length <= BrandConfig.USERNAME_MAX_LENGTH) username = cleaned
                                    },
                                    label = { Text("Username") },
                                    prefix = { Text("@") },
                                    singleLine = true,
                                    trailingIcon = {
                                        when {
                                            checkingUsername -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                            usernameAvailable == true -> Icon(Icons.Rounded.CheckCircle, null, tint = SuccessGreen)
                                            usernameAvailable == false -> Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                                        }
                                    },
                                    supportingText = {
                                        if (usernameHint != null) {
                                            Text(
                                                usernameHint ?: "",
                                                color = when (usernameAvailable) {
                                                    true -> SuccessGreen
                                                    false -> MaterialTheme.colorScheme.error
                                                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        } else {
                                            Text("3–20 characters: letters, numbers, underscores.")
                                        }
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("onboarding_username_input"),
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Recommended names",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(
                                        onClick = { suggestionSeed++ },
                                        modifier = Modifier.testTag("shuffle_username_suggestions_button"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Shuffle")
                                    }
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    suggestedHandles.forEach { handle ->
                                        SuggestionChip(
                                            onClick = { username = handle },
                                            label = { Text("@$handle") },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("suggested_handle_$handle"),
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text("Your link preview", style = MaterialTheme.typography.labelSmall)
                                            Text(
                                                text = BrandConfig.buildShareUrl(username.ifBlank { "yourname" }),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text("Build your vibe", style = MaterialTheme.typography.displayMedium)
                                Text(
                                    "Customize how your profile card looks when people open your link.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    AvatarBadge(presetId = avatarPreset, displayName = displayName, size = 64.dp)
                                    Column {
                                        Text(
                                            displayName.ifBlank { "Your Name" },
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                        Text(
                                            "@${username.ifBlank { "handle" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(AVATAR_PRESETS) { preset ->
                                        val selected = avatarPreset == preset.id
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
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
                                            AvatarBadge(presetId = preset.id, size = 44.dp)
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = displayName,
                                    onValueChange = { if (it.length <= BrandConfig.MAX_DISPLAY_NAME_LENGTH) displayName = it },
                                    label = { Text("Display Name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("onboarding_display_name"),
                                )
                                OutlinedTextField(
                                    value = bio,
                                    onValueChange = { if (it.length <= BrandConfig.MAX_BIO_LENGTH) bio = it },
                                    label = { Text("Short Bio (optional)") },
                                    maxLines = 3,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = promptText,
                                    onValueChange = { if (it.length <= BrandConfig.MAX_PROMPT_LENGTH) promptText = it },
                                    label = { Text("Pinned Prompt above your drop box") },
                                    maxLines = 2,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Text("Pick an accent vibe", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AccentTheme.entries.forEach { accent ->
                                        val color = when (accent) {
                                            AccentTheme.ELECTRIC -> ElectricPurple
                                            AccentTheme.CORAL -> CoralPink
                                            AccentTheme.MINT -> MintFresh
                                            AccentTheme.SUNSET -> SunsetOrange
                                        }
                                        val selected = accentTheme == accent
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) color else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clickable { accentTheme = accent },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    accent.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("Safety & launch", style = MaterialTheme.typography.displayMedium)
                                Text(
                                    "You stay in control of who can reach your inbox and how notes are filtered.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Accept anonymous drops", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "Turn off anytime to pause incoming notes.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Switch(checked = acceptingMessages, onCheckedChange = { acceptingMessages = it })
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Sensitive tone filter", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "Auto-flags harsh words into a separate review filter.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Switch(checked = filterSensitive, onCheckedChange = { filterSensitive = it })
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(Brush.linearGradient(listOf(ElectricPurple, CoralPink)))
                                        .padding(20.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        AvatarBadge(presetId = avatarPreset, displayName = displayName, size = 54.dp)
                                        Spacer(Modifier.width(14.dp))
                                        Column {
                                            Text(
                                                displayName.ifBlank { username },
                                                style = MaterialTheme.typography.titleLarge,
                                                color = Color.White,
                                            )
                                            Text(
                                                BrandConfig.buildShareUrl(username.ifBlank { "handle" }),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.88f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            val canAdvance = when (step) {
                0 -> usernameAvailable == true && !checkingUsername
                1 -> displayName.trim().isNotEmpty()
                else -> !isBusy
            }

            Button(
                onClick = {
                    if (step < 2) {
                        step++
                    } else {
                        viewModel.completeOnboarding(
                            username = username,
                            displayName = displayName,
                            bio = bio,
                            avatarPreset = avatarPreset,
                            acceptingMessages = acceptingMessages,
                            filterSensitive = filterSensitive,
                            accentTheme = accentTheme,
                            promptText = promptText,
                        )
                    }
                },
                enabled = canAdvance,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_next_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                } else {
                    Text(if (step < 2) "Continue" else "Launch My Drop Link")
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
