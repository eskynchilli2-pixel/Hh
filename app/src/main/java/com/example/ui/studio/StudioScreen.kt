package com.example.ui.studio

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.MediaSaveHelper
import com.example.core.SpeechManager
import com.example.core.VoiceCatalog
import com.example.core.VoiceProfile
import com.example.data.CreditCosts
import com.example.data.StudioCreation
import com.example.ui.components.MarkdownText

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    speechManager: SpeechManager,
    selectedVoice: VoiceProfile = VoiceCatalog.defaultVoice,
    onGoOnline: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isEffectiveOnline by viewModel.isEffectiveOnline.collectAsStateWithLifecycle()
    val isManualOffline by viewModel.isManualOffline.collectAsStateWithLifecycle()
    val isListening by speechManager.listeningState.collectAsStateWithLifecycle()
    val isSpeaking by speechManager.speakingState.collectAsStateWithLifecycle()

    val refImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> uri?.let { viewModel.loadReferenceImage(context, it) } }

    val audioFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.loadAudioFile(context, it) } }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            speechManager.startListening { text ->
                viewModel.polishSpokenTranscript(text)
            }
        }
    }

    val aspectRatios = listOf("1:1", "2:3", "3:2", "3:4", "4:3", "9:16", "16:9", "21:9")
    val resolutions = listOf("1K", "2K", "4K")
    val styles = listOf("Cinematic", "Photorealistic", "Minimalist 3D", "Anime", "Cyberpunk", "Editorial")
    val genres = listOf("Lo-fi Electronic", "Synthwave", "Indie Pop", "Orchestral", "Acoustic Folk", "Hip-Hop")
    val moods = listOf("Dreamy & Uplifting", "Dark & Moody", "Energetic", "Calm & Focus", "Nostalgic")

    val previewBanner = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_studio_banner_1798515387976)
    } else null

    LazyColumn(
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
            ) {
                AsyncImage(
                    model = R.drawable.img_studio_banner_1798515387976,
                    contentDescription = "Creative Studio backdrop",
                    placeholder = previewBanner,
                    error = previewBanner,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.background,
                                )
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.studio_title),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.studio_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Offline notice banner
        if (!isEffectiveOnline) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Offline — saved history & voice read-aloud work locally. Switch Online to generate images, storyboards, or music plans.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        if (isManualOffline && onGoOnline != null) {
                            TextButton(
                                onClick = onGoOnline,
                                modifier = Modifier.testTag("studio_go_online_button"),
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
        }

        // Mode Tabs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StudioTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        StudioTab.IMAGE -> Icons.Rounded.Image
                        StudioTab.VIDEO_PLAN -> Icons.Rounded.Movie
                        StudioTab.MUSIC_SHEET -> Icons.Rounded.MusicNote
                        StudioTab.AUDIO -> Icons.Rounded.GraphicEq
                    }
                    FilterChip(
                        selected = uiState.activeTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        label = { Text(tab.label) },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("studio_tab_${tab.name.lowercase()}"),
                    )
                }
            }
        }

        // Active Tool Controls
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (uiState.activeTab) {
                    StudioTab.IMAGE -> {
                        OutlinedTextField(
                            value = uiState.prompt,
                            onValueChange = viewModel::onPromptChanged,
                            label = { Text("Image Prompt") },
                            placeholder = { Text("A luminous glass pavilion overlooking misty alpine peaks at dusk…") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("studio_image_prompt"),
                        )

                        Text("Resolution", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            resolutions.forEach { res ->
                                FilterChip(
                                    selected = uiState.selectedResolution == res,
                                    onClick = { viewModel.selectResolution(res) },
                                    label = { Text("$res · ${CreditCosts.imageCost(res)} cr") },
                                    modifier = Modifier.testTag("res_chip_$res"),
                                )
                            }
                        }

                        Text("Aspect Ratio", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            aspectRatios.forEach { ratio ->
                                FilterChip(
                                    selected = uiState.selectedAspectRatio == ratio,
                                    onClick = { viewModel.selectAspectRatio(ratio) },
                                    label = { Text(ratio) },
                                )
                            }
                        }

                        Text("Style", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            styles.forEach { style ->
                                FilterChip(
                                    selected = uiState.selectedStyle == style,
                                    onClick = { viewModel.selectStyle(style) },
                                    label = { Text(style) },
                                )
                            }
                        }

                        ReferenceImageRow(
                            attached = uiState.referenceImage?.displayName,
                            onPick = {
                                refImagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onClear = viewModel::clearReferenceImage,
                        )

                        Button(
                            onClick = { viewModel.generateImage(context) },
                            enabled = uiState.resultState !is StudioResultState.Loading,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("generate_image_button"),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = "Generate ${uiState.selectedResolution} Image",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }

                    StudioTab.VIDEO_PLAN -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Storyboard & Director's Prompt Lab — generates shot-by-shot camera direction and lighting scripts. Direct MP4 rendering requires a server-side Video API.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }

                        OutlinedTextField(
                            value = uiState.prompt,
                            onValueChange = viewModel::onPromptChanged,
                            label = { Text("Video Scene Concept") },
                            placeholder = { Text("Animate a futuristic neon street after midnight rain…") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("16:9", "9:16").forEach { ratio ->
                                FilterChip(
                                    selected = (if (uiState.selectedAspectRatio == "9:16") "9:16" else "16:9") == ratio,
                                    onClick = { viewModel.selectAspectRatio(ratio) },
                                    label = { Text(if (ratio == "16:9") "16:9 Landscape" else "9:16 Portrait") },
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("10 seconds", "15 seconds", "30 seconds").forEach { dur ->
                                FilterChip(
                                    selected = uiState.videoDuration == dur,
                                    onClick = { viewModel.selectVideoDuration(dur) },
                                    label = { Text(dur) },
                                )
                            }
                        }

                        ReferenceImageRow(
                            attached = uiState.referenceImage?.displayName,
                            onPick = {
                                refImagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onClear = viewModel::clearReferenceImage,
                        )

                        Button(
                            onClick = viewModel::generateVideoPlan,
                            enabled = uiState.resultState !is StudioResultState.Loading,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("generate_video_plan_button"),
                        ) {
                            Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Create Storyboard · ${CreditCosts.VIDEO_PLAN} cr")
                        }
                    }

                    StudioTab.MUSIC_SHEET -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Songwriting & Arrangement Lab — crafts BPM, chord progressions, instrumentation & original lyrics. Direct WAV synthesis requires a server-side Music API.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }

                        OutlinedTextField(
                            value = uiState.prompt,
                            onValueChange = viewModel::onPromptChanged,
                            label = { Text("Song Theme or Story") },
                            placeholder = { Text("A late-night coastal drive chasing sunrise after a hard week…") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Text("Genre", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            genres.forEach { g ->
                                FilterChip(
                                    selected = uiState.musicGenre == g,
                                    onClick = { viewModel.selectMusicGenre(g) },
                                    label = { Text(g) },
                                )
                            }
                        }

                        Text("Mood", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            moods.forEach { m ->
                                FilterChip(
                                    selected = uiState.musicMood == m,
                                    onClick = { viewModel.selectMusicMood(m) },
                                    label = { Text(m) },
                                )
                            }
                        }

                        Button(
                            onClick = viewModel::generateMusicSheet,
                            enabled = uiState.resultState !is StudioResultState.Loading,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("generate_music_sheet_button"),
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Compose Song Blueprint · ${CreditCosts.MUSIC_SHEET} cr")
                        }
                    }

                    StudioTab.AUDIO -> {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Transcribe Audio or Voice Note",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = { audioFilePicker.launch(arrayOf("audio/*")) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("Pick Audio")
                                    }
                                    Button(
                                        onClick = {
                                            if (isListening) {
                                                speechManager.stopListening()
                                            } else {
                                                val ok = ContextCompat.checkSelfPermission(
                                                    context, Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (ok) {
                                                    speechManager.startListening { raw ->
                                                        viewModel.polishSpokenTranscript(raw)
                                                    }
                                                } else {
                                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text(if (isListening) "Stop" else "Dictate")
                                    }
                                }
                                uiState.audioAttachment?.let { att ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = att.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(onClick = viewModel::clearAudioFile) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove audio")
                                        }
                                    }
                                    Button(
                                        onClick = viewModel::transcribeSelectedAudio,
                                        enabled = uiState.resultState !is StudioResultState.Loading,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Transcribe Audio · ${CreditCosts.AUDIO_TRANSCRIBE} cr")
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Studio Text-to-Speech · ${selectedVoice.name} (${selectedVoice.gender.label})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                OutlinedTextField(
                                    value = uiState.ttsText,
                                    onValueChange = viewModel::onTtsTextChanged,
                                    placeholder = { Text("Paste any text to narrate in ${selectedVoice.name}'s voice…") },
                                    minLines = 3,
                                    maxLines = 5,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Speed ${String.format("%.1fx", uiState.ttsRate)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Slider(
                                        value = uiState.ttsRate,
                                        onValueChange = viewModel::onTtsRateChanged,
                                        valueRange = 0.7f..1.6f,
                                        modifier = Modifier.widthIn(max = 200.dp),
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (isSpeaking) {
                                            speechManager.stopSpeaking()
                                        } else {
                                            speechManager.speak(
                                                text = uiState.ttsText,
                                                voice = selectedVoice,
                                                speechRate = uiState.ttsRate,
                                                itemId = "studio_tts",
                                            )
                                        }
                                    },
                                    enabled = uiState.ttsText.isNotBlank() || isSpeaking,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(if (isSpeaking) "Stop Narration" else "Speak as ${selectedVoice.name}")
                                }
                            }
                        }
                    }
                }

                // Status snack banner
                AnimatedVisibility(visible = uiState.statusMessage != null) {
                    uiState.statusMessage?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                IconButton(onClick = viewModel::clearStatus) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // Result Card
                when (val result = uiState.resultState) {
                    is StudioResultState.Idle -> Unit
                    is StudioResultState.Loading -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = result.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    is StudioResultState.ImageSuccess -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Image(
                                    bitmap = result.bitmap.asImageBitmap(),
                                    contentDescription = result.prompt,
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp)),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = { viewModel.saveCurrentImageToGallery(context, result.bitmap) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("Save")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            MediaSaveHelper.shareText(context, "Kairo Creation", result.prompt)
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("Share Prompt")
                                    }
                                }
                            }
                        }
                    }
                    is StudioResultState.TextSuccess -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = result.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    IconButton(
                                        onClick = { MediaSaveHelper.shareText(context, result.title, result.markdown) },
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Share result")
                                    }
                                }
                                MarkdownText(markdown = result.markdown)
                            }
                        }
                    }
                    is StudioResultState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = result.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }
        }

        // Recent Creations History
        if (uiState.creations.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Creations",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            items(uiState.creations.take(12), key = { it.id }) { item ->
                CreationHistoryRow(
                    creation = item,
                    onDelete = { viewModel.deleteCreation(item.id) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun ReferenceImageRow(
    attached: String?,
    onPick: () -> Unit,
    onClear: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(onClick = onPick, shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text(attached?.take(22) ?: "Add Reference Image")
        }
        if (attached != null) {
            IconButton(onClick = onClear) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove reference image")
            }
        }
    }
}

@Composable
private fun CreationHistoryRow(
    creation: StudioCreation,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when (creation.kind) {
        "image" -> "Image ${creation.resolution.orEmpty()} ${creation.aspectRatio.orEmpty()}".trim()
        "video_plan" -> "Video Storyboard"
        "music_sheet" -> "Music Blueprint"
        else -> "Transcript"
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$label · ${creation.creditsCost} cr",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = creation.prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete creation",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
