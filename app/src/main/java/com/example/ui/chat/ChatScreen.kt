package com.example.ui.chat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.AttachmentKind
import com.example.core.MediaSaveHelper
import com.example.core.PendingAttachment
import com.example.core.SpeechManager
import com.example.core.VoiceCatalog
import com.example.data.ChatMessage
import com.example.data.SupportedLanguages
import com.example.ui.components.AmbientAuroraBackdrop
import com.example.ui.components.BotAvatar
import com.example.ui.components.CreditsBadge
import com.example.ui.components.KairoBrandMark
import com.example.ui.components.MarkdownText
import com.example.ui.components.SpeakingWaveBars
import com.example.ui.components.accentColorFor
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldOnline
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    speechManager: SpeechManager,
    userDisplayName: String,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenBots: () -> Unit,
    onOpenVoicePicker: () -> Unit,
    onOpenThemePicker: () -> Unit,
    voiceRequestToken: Int = 0,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val manualOfflineMode by viewModel.manualOfflineMode.collectAsStateWithLifecycle()
    val deviceHasNetwork by viewModel.deviceHasNetwork.collectAsStateWithLifecycle()
    val selectedVoiceId by viewModel.selectedVoiceId.collectAsStateWithLifecycle()
    val autoReadAloud by viewModel.autoReadAloud.collectAsStateWithLifecycle()
    val selectedVoice = remember(selectedVoiceId) { VoiceCatalog.byId(selectedVoiceId) }
    val latestVoice by rememberUpdatedState(selectedVoice)
    val latestAutoRead by rememberUpdatedState(autoReadAloud)
    val latestLanguage by rememberUpdatedState(uiState.selectedLanguage)
    val account by viewModel.account.collectAsStateWithLifecycle()

    val isListening by speechManager.listeningState.collectAsStateWithLifecycle()
    val partialTranscript by speechManager.partialTranscript.collectAsStateWithLifecycle()
    val audioRms by speechManager.audioRms.collectAsStateWithLifecycle()
    val isSpeaking by speechManager.speakingState.collectAsStateWithLifecycle()
    val isLoadingVoice by speechManager.loadingVoiceState.collectAsStateWithLifecycle()
    val activeSpeakingId by speechManager.activeSpeakingId.collectAsStateWithLifecycle()
    val speechError by speechManager.speechError.collectAsStateWithLifecycle()

    var showModelSheet by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var pendingVoiceAction by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(voiceRequestToken) {
        if (voiceRequestToken > 0) {
            speechManager.clearError()
            showVoiceSheet = true
        }
    }

    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> uri?.let { viewModel.attachUri(context, it, AttachmentKind.IMAGE) } }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> uri?.let { viewModel.attachUri(context, it, AttachmentKind.VIDEO) } }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.attachUri(context, it, null) } }

    fun sendWithAutoRead(overridePrompt: String? = null) {
        viewModel.sendMessage(
            overridePrompt = overridePrompt,
            onReplyComplete = { reply, msgId ->
                if (latestAutoRead) {
                    val langTag = SupportedLanguages.localeTagFor(latestLanguage)
                    speechManager.speak(
                        text = reply,
                        voice = latestVoice,
                        languageTag = langTag,
                        itemId = msgId ?: "auto_latest",
                    )
                }
            },
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val langTag = SupportedLanguages.localeTagFor(latestLanguage)
            if (pendingVoiceAction == "live") {
                speechManager.startListening(langTag) { finalText ->
                    viewModel.sendVoicePrompt(finalText) { reply, _ ->
                        speechManager.speak(
                            text = reply,
                            voice = latestVoice,
                            languageTag = langTag,
                            itemId = "voice_live",
                        )
                    }
                }
            } else if (pendingVoiceAction == "dictate") {
                speechManager.startListening(langTag) { finalText ->
                    viewModel.appendComposerText(finalText)
                }
            }
        } else {
            viewModel.showNotice("Microphone permission is needed to talk to Kairo.")
        }
        pendingVoiceAction = null
    }

    fun triggerVoice(mode: String) {
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val langTag = SupportedLanguages.localeTagFor(latestLanguage)
        if (hasMic) {
            if (mode == "live") {
                speechManager.startListening(langTag) { finalText ->
                    viewModel.sendVoicePrompt(finalText) { reply, _ ->
                        speechManager.speak(
                            text = reply,
                            voice = latestVoice,
                            languageTag = langTag,
                            itemId = "voice_live",
                        )
                    }
                }
            } else {
                speechManager.startListening(langTag) { finalText ->
                    viewModel.appendComposerText(finalText)
                }
            }
        } else {
            pendingVoiceAction = mode
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose { speechManager.stopListening() }
    }

    LaunchedEffect(uiState.messages.size, uiState.streamingText.length) {
        val count = uiState.messages.size + if (uiState.isGenerating) 1 else 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        // Gemini-style Clean Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("open_history_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "Open menu",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }

                // Gemini-style Model Switcher Pill
                Surface(
                    onClick = { showModelSheet = true },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.testTag("model_switcher_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        KairoBrandMark(size = 20.dp)
                        Text(
                            text = if (uiState.activeBot.id != "nexus_default") {
                                "${uiState.activeBot.name} · ${uiState.selectedModel.name.removePrefix("Kairo ")}"
                            } else {
                                uiState.selectedModel.name
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Switch model",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = onOpenThemePicker,
                    modifier = Modifier.testTag("chat_theme_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Change UI theme color",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp),
                    )
                }
                CreditsBadge(
                    remaining = account?.weeklyCreditsRemaining ?: 10_000L,
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("credits_badge"),
                )
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("profile_avatar_button"),
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary,
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = userDisplayName.trim().take(1).uppercase().ifEmpty { "K" },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.background)
                                .padding(1.5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isOnline) EmeraldOnline else MaterialTheme.colorScheme.tertiary
                                ),
                        )
                    }
                }
            }
        }

        // Offline banner
        AnimatedVisibility(visible = !isOnline) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (manualOfflineMode) {
                            stringResource(R.string.offline_banner)
                        } else {
                            "No internet connection — saved chats, bots, notes & voice read-aloud stay available locally."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    if (manualOfflineMode && deviceHasNetwork) {
                        TextButton(
                            onClick = { viewModel.setOfflineMode(false) },
                            modifier = Modifier.testTag("banner_go_online_button"),
                        ) {
                            Text(
                                text = "Go Online",
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }
        }

        // Main Chat Area with silky ambient aurora backdrop
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            AmbientAuroraBackdrop(
                intensity = if (uiState.messages.isEmpty()) 0.24f else 0.08f,
                modifier = Modifier.fillMaxSize(),
            )
            if (uiState.messages.isEmpty() && !uiState.isGenerating) {
                EmptyChatWelcome(
                    userDisplayName = userDisplayName,
                    botName = uiState.activeBot.name,
                    botTagline = uiState.activeBot.tagline,
                    botId = uiState.activeBot.id,
                    iconKey = uiState.activeBot.iconKey,
                    accentKey = uiState.activeBot.accentKey,
                    voiceLabel = "${selectedVoice.name} · ${selectedVoice.gender.label}",
                    isOnline = isOnline,
                    onPickStarter = { prompt ->
                        viewModel.onComposerChanged(prompt)
                        sendWithAutoRead(overridePrompt = prompt)
                    },
                    onOpenStudio = onOpenStudio,
                    onOpenBots = onOpenBots,
                    onOpenVoiceMode = {
                        speechManager.clearError()
                        showVoiceSheet = true
                    },
                    onOpenVoicePicker = onOpenVoicePicker,
                    onOpenAttach = { showAttachSheet = true },
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize(),
                )
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize(),
                ) {
                    items(uiState.messages, key = { it.id }) { message ->
                        val thisSpeaking = isSpeaking && activeSpeakingId == message.id
                        val thisLoading = isLoadingVoice && activeSpeakingId == message.id
                        MessageBubble(
                            message = message,
                            botId = uiState.activeBot.id,
                            iconKey = uiState.activeBot.iconKey,
                            accentKey = uiState.activeBot.accentKey,
                            voiceName = selectedVoice.name,
                            autoReadAloud = autoReadAloud,
                            isSpeakingThis = thisSpeaking,
                            isLoadingVoiceThis = thisLoading,
                            onToggleAutoReadAloud = { viewModel.setAutoReadAloud(!autoReadAloud) },
                            onSpeak = {
                                val langTag = SupportedLanguages.localeTagFor(uiState.selectedLanguage)
                                if (thisSpeaking || thisLoading) {
                                    speechManager.stopSpeaking()
                                } else {
                                    speechManager.speak(
                                        text = message.text,
                                        voice = selectedVoice,
                                        languageTag = langTag,
                                        itemId = message.id,
                                    )
                                }
                            },
                            onOpenVoicePicker = onOpenVoicePicker,
                            onShare = {
                                MediaSaveHelper.shareText(
                                    context,
                                    message.modelLabel.ifBlank { "Kairo" },
                                    message.text,
                                )
                            },
                            onDownload = {
                                scope.launch {
                                    MediaSaveHelper.saveTextToDownloads(
                                        context,
                                        message.modelLabel.ifBlank { "Kairo" },
                                        message.text,
                                    ).onSuccess { msg ->
                                        viewModel.showNotice(msg)
                                    }.onFailure { err ->
                                        viewModel.showNotice(err.localizedMessage ?: "Could not save file.")
                                    }
                                }
                            },
                            onCopied = { viewModel.showNotice("Reply copied to clipboard.") },
                            modifier = Modifier.animateItem(),
                        )
                    }

                    if (uiState.isGenerating) {
                        item(key = "streaming_bubble") {
                            StreamingAssistantBubble(
                                botId = uiState.activeBot.id,
                                iconKey = uiState.activeBot.iconKey,
                                accentKey = uiState.activeBot.accentKey,
                                text = uiState.streamingText,
                                modelLabel = uiState.selectedModel.name,
                                deepThink = uiState.thinkEffortlessly,
                            )
                        }
                    }
                }
            }
        }

        // Error Banner with Retry
        AnimatedVisibility(visible = uiState.errorMessage != null) {
            uiState.errorMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        if (uiState.lastFailedPrompt != null) {
                            TextButton(onClick = { viewModel.retryLastMessage() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Retry")
                            }
                        }
                        IconButton(onClick = { viewModel.clearError() }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Info Banner (mode changes & offline notes saved)
        AnimatedVisibility(visible = uiState.infoBanner != null) {
            uiState.infoBanner?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { viewModel.clearError() }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Dismiss notice",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Bottom Controls & Composer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Mode Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = uiState.thinkEffortlessly,
                    onClick = { viewModel.toggleThinkEffortlessly() },
                    label = { Text(stringResource(R.string.think_effortlessly)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.tertiary,
                    ),
                    modifier = Modifier.testTag("think_effortlessly_chip"),
                )
                FilterChip(
                    selected = uiState.webFocus,
                    onClick = { viewModel.toggleWebFocus() },
                    label = { Text(stringResource(R.string.web_search_label)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("web_focus_chip"),
                )
                FilterChip(
                    selected = manualOfflineMode,
                    onClick = { viewModel.setOfflineMode(!manualOfflineMode) },
                    label = {
                        Text(
                            text = stringResource(
                                if (manualOfflineMode) R.string.offline_mode_label
                                else R.string.online_mode_label
                            )
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (manualOfflineMode) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                            contentDescription = if (manualOfflineMode) "Offline Mode enabled" else "Online Mode enabled",
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ),
                    modifier = Modifier.testTag("offline_mode_toggle_chip"),
                )
                if (uiState.selectedLanguage != "Auto") {
                    FilterChip(
                        selected = true,
                        onClick = onOpenSettings,
                        label = { Text(uiState.selectedLanguage) },
                    )
                }
            }

            // Attachment preview row
            if (uiState.loadingAttachment) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50)),
                )
            }
            if (uiState.pendingAttachments.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.pendingAttachments.forEach { att ->
                        AttachmentPreviewChip(
                            attachment = att,
                            onRemove = { viewModel.removeAttachment(att.uri) },
                        )
                    }
                }
            }

            // Live Dictation Banner (visible while talking into the composer microphone)
            AnimatedVisibility(visible = isListening && !showVoiceSheet) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_dictation_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SpeakingWaveBars(color = MaterialTheme.colorScheme.primary, barCount = 4)
                        Text(
                            text = if (partialTranscript.isBlank()) "Listening… speak naturally"
                            else partialTranscript,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Tap mic to stop",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Gemini-style Floating Pill Composer with ALWAYS-VISIBLE pulsing Microphone button
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = if (isListening || uiState.isGenerating) 1.5.dp else 1.dp,
                    color = when {
                        isListening -> MaterialTheme.colorScheme.primary
                        uiState.isGenerating -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    IconButton(
                        onClick = { showAttachSheet = true },
                        modifier = Modifier.testTag("composer_plus_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Attach media or file",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    OutlinedTextField(
                        value = uiState.composerText,
                        onValueChange = viewModel::onComposerChanged,
                        placeholder = {
                            Text(
                                text = if (isListening) "Listening…" else stringResource(R.string.composer_hint),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendWithAutoRead() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("composer_input"),
                    )

                    // Always-visible Microphone button for hands-free talking anytime
                    if (!uiState.isGenerating) {
                        val micScale = if (isListening && !showVoiceSheet) {
                            1f + (audioRms.coerceIn(0f, 1f) * 0.16f)
                        } else 1f
                        IconButton(
                            onClick = {
                                if (isListening) speechManager.stopListening() else triggerVoice("dictate")
                            },
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = micScale
                                    scaleY = micScale
                                }
                                .testTag("composer_mic_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isListening && !showVoiceSheet) MaterialTheme.colorScheme.errorContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isListening && !showVoiceSheet) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = if (isListening) "Stop dictation" else "Talk with microphone",
                                    tint = if (isListening && !showVoiceSheet) MaterialTheme.colorScheme.onErrorContainer
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }

                    if (uiState.isGenerating) {
                        IconButton(
                            onClick = { viewModel.stopGenerating() },
                            modifier = Modifier.testTag("stop_generation_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.errorContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop generating",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else if (uiState.composerText.isBlank() && uiState.pendingAttachments.isEmpty()) {
                        IconButton(
                            onClick = {
                                speechManager.clearError()
                                showVoiceSheet = true
                            },
                            modifier = Modifier.testTag("open_voice_mode_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f),
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = "Live Voice Mode",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    } else {
                        IconButton(
                            onClick = { sendWithAutoRead() },
                            modifier = Modifier.testTag("send_message_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showModelSheet) {
        ModelSwitcherSheet(
            selectedModelId = uiState.selectedModel.id,
            onSelect = viewModel::selectModel,
            onDismiss = { showModelSheet = false },
        )
    }
    if (showAttachSheet) {
        AttachmentPickerSheet(
            onPickPhoto = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickVideo = {
                videoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            onPickDocument = {
                documentPicker.launch(arrayOf("*/*"))
            },
            onDismiss = { showAttachSheet = false },
        )
    }
    if (showVoiceSheet) {
        VoiceAssistantSheet(
            botName = uiState.activeBot.name,
            selectedVoiceName = selectedVoice.name,
            isListening = isListening,
            isThinking = uiState.isGenerating,
            isLoadingVoice = isLoadingVoice && activeSpeakingId == "voice_live",
            isSpeaking = isSpeaking && activeSpeakingId == "voice_live",
            audioRms = audioRms,
            transcript = partialTranscript,
            lastReply = uiState.voiceLastReply,
            errorMessage = speechError,
            onStartSpeak = { triggerVoice("live") },
            onStopAll = {
                speechManager.stopListening()
                speechManager.stopSpeaking()
            },
            onOpenVoicePicker = onOpenVoicePicker,
            onDismiss = { showVoiceSheet = false },
        )
    }
}

@Composable
private fun EmptyChatWelcome(
    userDisplayName: String,
    botName: String,
    botTagline: String,
    botId: String,
    iconKey: String,
    accentKey: String,
    voiceLabel: String,
    isOnline: Boolean,
    onPickStarter: (String) -> Unit,
    onOpenStudio: () -> Unit,
    onOpenBots: () -> Unit,
    onOpenVoiceMode: () -> Unit,
    onOpenVoicePicker: () -> Unit,
    onOpenAttach: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstName = remember(userDisplayName) {
        userDisplayName.trim().substringBefore(" ").ifBlank { "there" }
    }
    val quickPrompts = remember(botId) {
        when (botId) {
            "atlas_engineer" -> listOf(
                "Design an offline-first caching layer on Android",
                "Review my Kotlin coroutine architecture for edge cases",
                "Show clean state management patterns for Compose",
            )
            "muse_writer" -> listOf(
                "Write a cinematic opening scene in a rainy neon city",
                "Brainstorm 5 bold podcast concepts with catchy titles",
                "Turn a rough memory into a vivid short story",
            )
            "nova_tutor" -> listOf(
                "Explain quantum entanglement with zero jargon",
                "Walk me through solving a differential equation",
                "Give me a fast 5-question quiz about space",
            )
            else -> listOf(
                "Plan a focused, energizing week that actually sticks",
                "Think deeply about the biggest tech shifts ahead",
                "Explain how neural networks learn using simple analogies",
            )
        }
    }

    val isDefault = botId == "nexus_default"
    val greetingBrush = Brush.linearGradient(
        colors = listOf(CoralPrimary, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
    )

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Brand emblem + warm human greeting
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BotAvatar(botId = botId, iconKey = iconKey, accentKey = accentKey, size = 46.dp)
                Column {
                    Text(
                        text = if (isDefault) "Kairo" else botName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isDefault) CoralPrimary else accentColorFor(accentKey),
                    )
                    Text(
                        text = if (isOnline) "Ready · Online & synced" else "Offline · Local mode ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isDefault) "Hey $firstName," else "Talk with $botName",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.Bold,
                    brush = greetingBrush,
                ),
            )
            Text(
                text = if (isDefault) "What should we create or think through today?" else botTagline,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Active Voice Quick Switcher Pill
        Surface(
            onClick = onOpenVoicePicker,
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.35f)),
            modifier = Modifier.testTag("welcome_voice_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = "Choose voice",
                    tint = CoralPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Voice: $voiceLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "· 10 voices",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        // Rich 2x2 Bento Action Grid (fills empty space meaningfully)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BentoActionTile(
                    icon = Icons.Rounded.Image,
                    title = "Create Art",
                    subtitle = "1K–4K images",
                    accent = CoralPrimary,
                    onClick = onOpenStudio,
                    modifier = Modifier.weight(1f),
                )
                BentoActionTile(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Live Voice",
                    subtitle = "Talk hands-free",
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = onOpenVoiceMode,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BentoActionTile(
                    icon = Icons.Rounded.SmartToy,
                    title = "AI Personas",
                    subtitle = "Custom bots",
                    accent = MaterialTheme.colorScheme.secondary,
                    onClick = onOpenBots,
                    modifier = Modifier.weight(1f),
                )
                BentoActionTile(
                    icon = Icons.Rounded.AttachFile,
                    title = "Analyze File",
                    subtitle = "Photo, video, PDF",
                    accent = accentColorFor("amber"),
                    onClick = onOpenAttach,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Quick Prompts Section
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Try asking",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp),
            )
            quickPrompts.forEach { prompt ->
                Surface(
                    onClick = { onPickStarter(prompt) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = CoralPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(accent.copy(alpha = 0.14f), Color.Transparent),
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    botId: String,
    iconKey: String,
    accentKey: String,
    voiceName: String,
    autoReadAloud: Boolean,
    isSpeakingThis: Boolean,
    isLoadingVoiceThis: Boolean,
    onToggleAutoReadAloud: () -> Unit,
    onSpeak: () -> Unit,
    onOpenVoicePicker: () -> Unit,
    onShare: () -> Unit,
    onDownload: () -> Unit,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val isUser = message.role == "user"

    if (isUser) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.widthIn(max = 310.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    message.attachmentSummary?.let { att ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = att,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            BotAvatar(botId = botId, iconKey = iconKey, accentKey = accentKey, size = 32.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = message.modelLabel.ifBlank { "Kairo" },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (botId == "nexus_default") MaterialTheme.colorScheme.primary else accentColorFor(accentKey),
                    )
                    if (message.creditsCost > 0) {
                        Text(
                            text = "· ${message.creditsCost} cr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                MarkdownText(markdown = message.text)

                // Full action row: Auto Read Aloud (bottom-left) + Read Aloud + Voice pill + Copy + Share + Download
                Row(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // Bottom-left Auto Read Aloud toggle pill
                    Surface(
                        onClick = onToggleAutoReadAloud,
                        shape = RoundedCornerShape(50),
                        color = if (autoReadAloud) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (autoReadAloud) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.testTag("auto_read_aloud_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (autoReadAloud) "Disable Auto Read Aloud" else "Enable Auto Read Aloud",
                                tint = if (autoReadAloud) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (autoReadAloud) "Auto ON" else "Auto",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (autoReadAloud) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    IconButton(
                        onClick = onSpeak,
                        modifier = Modifier.testTag("reply_speak_button"),
                    ) {
                        when {
                            isLoadingVoiceThis -> CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            isSpeakingThis -> SpeakingWaveBars(color = MaterialTheme.colorScheme.primary, barCount = 3)
                            else -> Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Read aloud with $voiceName",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenVoicePicker,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("reply_voice_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = "Switch voice",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = voiceName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(message.text))
                            onCopied()
                        },
                        modifier = Modifier.testTag("reply_copy_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy reply",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp),
                        )
                    }

                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("reply_share_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share to Facebook or other apps",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    IconButton(
                        onClick = onDownload,
                        modifier = Modifier.testTag("reply_download_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download reply",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(
    botId: String,
    iconKey: String,
    accentKey: String,
    text: String,
    modelLabel: String,
    deepThink: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        BotAvatar(botId = botId, iconKey = iconKey, accentKey = accentKey, size = 32.dp)
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (deepThink) "$modelLabel · Thinking deeply" else modelLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColorFor(accentKey),
                )
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.8.dp,
                    color = accentColorFor(accentKey),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            if (text.isBlank()) {
                Text(
                    text = if (deepThink) "Reasoning through every angle…" else "Thinking…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                MarkdownText(markdown = text)
            }
        }
    }
}

@Composable
private fun AttachmentPreviewChip(
    attachment: PendingAttachment,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            attachment.previewBitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = attachment.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
            } ?: Icon(
                imageVector = Icons.Rounded.AttachFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = attachment.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 120.dp),
            )
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove attachment",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
