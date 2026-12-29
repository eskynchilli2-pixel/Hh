package com.example.ui.studio

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppPreferences
import com.example.core.AttachmentHelper
import com.example.core.AttachmentKind
import com.example.core.MediaSaveHelper
import com.example.core.NetworkMonitor
import com.example.core.PendingAttachment
import com.example.data.CreditCosts
import com.example.data.FirestoreRepository
import com.example.data.NexusAiEngine
import com.example.data.StudioCreation
import com.example.data.WEEKLY_CREDIT_ALLOWANCE
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StudioTab(val label: String) {
    IMAGE("Images"),
    VIDEO_PLAN("Video Plan"),
    MUSIC_SHEET("Music Lab"),
    AUDIO("Audio & TTS"),
}

sealed interface StudioResultState {
    data object Idle : StudioResultState
    data class Loading(val label: String) : StudioResultState
    data class ImageSuccess(val bitmap: Bitmap, val prompt: String, val cachedPath: String?) : StudioResultState
    data class TextSuccess(val title: String, val markdown: String) : StudioResultState
    data class Error(val message: String) : StudioResultState
}

data class StudioUiState(
    val activeTab: StudioTab = StudioTab.IMAGE,
    val prompt: String = "",
    val selectedAspectRatio: String = "1:1",
    val selectedResolution: String = "1K",
    val selectedStyle: String = "Cinematic",
    val videoDuration: String = "15 seconds",
    val musicGenre: String = "Lo-fi Electronic",
    val musicMood: String = "Dreamy & Uplifting",
    val referenceImage: PendingAttachment? = null,
    val audioAttachment: PendingAttachment? = null,
    val ttsText: String = "",
    val ttsRate: Float = 1.0f,
    val resultState: StudioResultState = StudioResultState.Idle,
    val statusMessage: String? = null,
    val creations: List<StudioCreation> = emptyList(),
)

class StudioViewModel(
    private val repository: FirestoreRepository,
    private val aiEngine: NexusAiEngine,
    private val networkMonitor: NetworkMonitor,
    private val appPreferences: AppPreferences,
    private val currentUserId: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val isManualOffline: StateFlow<Boolean> = appPreferences.manualOfflineMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val isEffectiveOnline: StateFlow<Boolean> = combine(
        networkMonitor.onlineState,
        appPreferences.manualOfflineMode,
    ) { hasNetwork, manualOffline -> hasNetwork && !manualOffline }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), networkMonitor.isCurrentlyOnline())

    private fun canUseCloud(): Boolean =
        networkMonitor.isCurrentlyOnline() && !isManualOffline.value

    private var currentCredits: Long = WEEKLY_CREDIT_ALLOWANCE.toLong()

    init {
        viewModelScope.launch {
            repository.observeAccount(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                }
                .collect { acct ->
                    if (acct != null) currentCredits = acct.weeklyCreditsRemaining
                }
        }
        viewModelScope.launch {
            repository.observeCreations(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w("StudioViewModel", "Error loading creations", fsError ?: error)
                }
                .collect { list ->
                    _uiState.update { it.copy(creations = list) }
                }
        }
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab, statusMessage = null) }
    }

    fun onPromptChanged(text: String) {
        _uiState.update { it.copy(prompt = text) }
    }

    fun selectAspectRatio(ratio: String) {
        _uiState.update { it.copy(selectedAspectRatio = ratio) }
    }

    fun selectResolution(res: String) {
        _uiState.update { it.copy(selectedResolution = res) }
    }

    fun selectStyle(style: String) {
        _uiState.update { it.copy(selectedStyle = style) }
    }

    fun selectVideoDuration(duration: String) {
        _uiState.update { it.copy(videoDuration = duration) }
    }

    fun selectMusicGenre(genre: String) {
        _uiState.update { it.copy(musicGenre = genre) }
    }

    fun selectMusicMood(mood: String) {
        _uiState.update { it.copy(musicMood = mood) }
    }

    fun onTtsTextChanged(text: String) {
        _uiState.update { it.copy(ttsText = text) }
    }

    fun onTtsRateChanged(rate: Float) {
        _uiState.update { it.copy(ttsRate = rate) }
    }

    fun loadReferenceImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            AttachmentHelper.loadAttachment(context, uri, AttachmentKind.IMAGE)
                .onSuccess { att ->
                    _uiState.update { it.copy(referenceImage = att, statusMessage = "Reference image attached") }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(resultState = StudioResultState.Error(err.localizedMessage ?: "Failed to load image."))
                    }
                }
        }
    }

    fun clearReferenceImage() {
        _uiState.update { it.copy(referenceImage = null) }
    }

    fun loadAudioFile(context: Context, uri: Uri) {
        viewModelScope.launch {
            AttachmentHelper.loadAttachment(context, uri, AttachmentKind.AUDIO)
                .onSuccess { att ->
                    _uiState.update { it.copy(audioAttachment = att, statusMessage = "Loaded ${att.displayName}") }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(resultState = StudioResultState.Error(err.localizedMessage ?: "Failed to load audio."))
                    }
                }
        }
    }

    fun clearAudioFile() {
        _uiState.update { it.copy(audioAttachment = null) }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun generateImage(context: Context) {
        val state = _uiState.value
        val prompt = state.prompt.trim()
        if (prompt.isEmpty()) {
            _uiState.update { it.copy(resultState = StudioResultState.Error("Enter an image prompt first.")) }
            return
        }
        if (!canUseCloud()) {
            val msg = if (isManualOffline.value) "Offline Mode is ON — switch to Online Mode to generate images."
            else "No internet connection — reconnect to generate images."
            _uiState.update { it.copy(resultState = StudioResultState.Error(msg)) }
            return
        }
        val cost = CreditCosts.imageCost(state.selectedResolution)
        if (currentCredits < cost) {
            _uiState.update {
                it.copy(resultState = StudioResultState.Error("Need $cost credits for ${state.selectedResolution} image ($currentCredits left)."))
            }
            return
        }

        val styledPrompt = "$prompt, ${state.selectedStyle} style, high detail, crisp lighting"
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    resultState = StudioResultState.Loading(
                        "Synthesizing ${state.selectedResolution} (${state.selectedAspectRatio}) image — may take 30–60s…"
                    ),
                    statusMessage = null,
                )
            }
            try {
                val bitmap = aiEngine.generateImage(
                    prompt = styledPrompt,
                    aspectRatioLabel = state.selectedAspectRatio,
                    resolutionLabel = state.selectedResolution,
                    referenceBitmap = state.referenceImage?.previewBitmap,
                )
                val cachedPath = runCatching {
                    MediaSaveHelper.saveToAppCache(context, bitmap, "nexus_studio")
                }.getOrNull()

                repository.addCreation(
                    uid = currentUserId,
                    kind = "image",
                    prompt = prompt,
                    resultSummary = "Generated ${state.selectedResolution} ${state.selectedAspectRatio} (${state.selectedStyle})",
                    aspectRatio = state.selectedAspectRatio,
                    resolution = state.selectedResolution,
                    localFilePath = cachedPath,
                    creditsCost = cost,
                )
                repository.spendCredits(currentUserId, currentCredits, cost)

                _uiState.update {
                    it.copy(resultState = StudioResultState.ImageSuccess(bitmap, prompt, cachedPath))
                }
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(resultState = StudioResultState.Error("Image generation timed out after 60 seconds. Try 1K or a simpler prompt."))
                }
            } catch (e: QuotaExceededException) {
                _uiState.update {
                    it.copy(resultState = StudioResultState.Error("Rate limit or quota reached. Please try again later."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("StudioViewModel", "Image generation failed", e)
                _uiState.update {
                    it.copy(resultState = StudioResultState.Error(e.localizedMessage ?: "Image generation failed."))
                }
            }
        }
    }

    fun saveCurrentImageToGallery(context: Context, bitmap: Bitmap) {
        viewModelScope.launch {
            MediaSaveHelper.saveToGallery(context, bitmap, "Kairo")
                .onSuccess { msg -> _uiState.update { it.copy(statusMessage = msg) } }
                .onFailure { err ->
                    _uiState.update { it.copy(statusMessage = err.localizedMessage ?: "Could not save image.") }
                }
        }
    }

    fun generateVideoPlan() {
        val state = _uiState.value
        val concept = state.prompt.trim()
        if (concept.isEmpty()) {
            _uiState.update { it.copy(resultState = StudioResultState.Error("Describe your video concept first.")) }
            return
        }
        if (!canUseCloud()) {
            val msg = if (isManualOffline.value) "Offline Mode is ON — switch to Online Mode to create storyboards."
            else "No internet connection — reconnect to create storyboards."
            _uiState.update { it.copy(resultState = StudioResultState.Error(msg)) }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(resultState = StudioResultState.Loading("Directing ${state.selectedAspectRatio} storyboard…"))
            }
            try {
                val ratio = if (state.selectedAspectRatio == "9:16") "9:16" else "16:9"
                val markdown = aiEngine.generateVideoStoryboard(
                    concept = concept,
                    aspectRatio = ratio,
                    durationLabel = state.videoDuration,
                    referenceBitmap = state.referenceImage?.previewBitmap,
                )
                repository.addCreation(
                    uid = currentUserId,
                    kind = "video_plan",
                    prompt = concept,
                    resultSummary = markdown,
                    aspectRatio = ratio,
                    creditsCost = CreditCosts.VIDEO_PLAN,
                )
                repository.spendCredits(currentUserId, currentCredits, CreditCosts.VIDEO_PLAN)
                _uiState.update {
                    it.copy(resultState = StudioResultState.TextSuccess("Video Storyboard ($ratio)", markdown))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(resultState = StudioResultState.Error(e.localizedMessage ?: "Storyboard generation failed."))
                }
            }
        }
    }

    fun generateMusicSheet() {
        val state = _uiState.value
        val concept = state.prompt.trim()
        if (concept.isEmpty()) {
            _uiState.update { it.copy(resultState = StudioResultState.Error("Describe your song idea or theme first.")) }
            return
        }
        if (!canUseCloud()) {
            val msg = if (isManualOffline.value) "Offline Mode is ON — switch to Online Mode to compose song blueprints."
            else "No internet connection — reconnect to compose song blueprints."
            _uiState.update { it.copy(resultState = StudioResultState.Error(msg)) }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(resultState = StudioResultState.Loading("Composing ${state.musicGenre} song blueprint…"))
            }
            try {
                val markdown = aiEngine.generateMusicSheet(
                    concept = concept,
                    genre = state.musicGenre,
                    mood = state.musicMood,
                )
                repository.addCreation(
                    uid = currentUserId,
                    kind = "music_sheet",
                    prompt = concept,
                    resultSummary = markdown,
                    creditsCost = CreditCosts.MUSIC_SHEET,
                )
                repository.spendCredits(currentUserId, currentCredits, CreditCosts.MUSIC_SHEET)
                _uiState.update {
                    it.copy(resultState = StudioResultState.TextSuccess("Song Blueprint (${state.musicGenre})", markdown))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(resultState = StudioResultState.Error(e.localizedMessage ?: "Music blueprint failed."))
                }
            }
        }
    }

    fun transcribeSelectedAudio() {
        val att = _uiState.value.audioAttachment
        if (att == null) {
            _uiState.update { it.copy(resultState = StudioResultState.Error("Pick an audio file to transcribe first.")) }
            return
        }
        if (!canUseCloud()) {
            val msg = if (isManualOffline.value) "Offline Mode is ON — switch to Online Mode to transcribe audio files. Use Dictate or Speak Aloud offline."
            else "No internet connection — reconnect to transcribe audio files."
            _uiState.update { it.copy(resultState = StudioResultState.Error(msg)) }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(resultState = StudioResultState.Loading("Transcribing ${att.displayName}…"))
            }
            try {
                val markdown = aiEngine.transcribeAudio(att)
                repository.addCreation(
                    uid = currentUserId,
                    kind = "transcript",
                    prompt = att.displayName,
                    resultSummary = markdown,
                    creditsCost = CreditCosts.AUDIO_TRANSCRIBE,
                )
                repository.spendCredits(currentUserId, currentCredits, CreditCosts.AUDIO_TRANSCRIBE)
                _uiState.update {
                    it.copy(
                        resultState = StudioResultState.TextSuccess("Audio Transcript", markdown),
                        ttsText = markdown.take(1200),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(resultState = StudioResultState.Error(e.localizedMessage ?: "Transcription failed."))
                }
            }
        }
    }

    fun polishSpokenTranscript(raw: String) {
        if (raw.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(resultState = StudioResultState.Loading("Polishing voice transcript…")) }
            try {
                val polished = aiEngine.summarizeTranscript(raw)
                _uiState.update {
                    it.copy(
                        resultState = StudioResultState.TextSuccess("Voice Note Transcript", polished),
                        ttsText = raw,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(resultState = StudioResultState.TextSuccess("Voice Note Transcript", raw))
                }
            }
        }
    }

    fun deleteCreation(creationId: String) {
        viewModelScope.launch {
            repository.deleteCreation(currentUserId, creationId)
        }
    }
}
