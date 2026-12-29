package com.example.ui.chat

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppPreferences
import com.example.core.AttachmentHelper
import com.example.core.AttachmentKind
import com.example.core.NetworkMonitor
import com.example.core.PendingAttachment
import com.example.core.VoiceCatalog
import com.example.core.VoiceProfile
import com.example.data.AiModelOption
import com.example.data.BotPersona
import com.example.data.BuiltInBots
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.CreditCosts
import com.example.data.CustomBot
import com.example.data.FirestoreRepository
import com.example.data.ModelCatalog
import com.example.data.NexusAiEngine
import com.example.data.UserAccount
import com.example.data.WEEKLY_CREDIT_ALLOWANCE
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

data class ChatUiState(
    val activeThreadId: String? = null,
    val activeBot: BotPersona = BuiltInBots.defaultBot,
    val selectedModel: AiModelOption = ModelCatalog.allModels.first(),
    val thinkEffortlessly: Boolean = false,
    val webFocus: Boolean = false,
    val humanTone: Boolean = true,
    val selectedLanguage: String = "Auto",
    val composerText: String = "",
    val pendingAttachments: List<PendingAttachment> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val isGenerating: Boolean = false,
    val streamingText: String = "",
    val errorMessage: String? = null,
    val infoBanner: String? = null,
    val lastFailedPrompt: String? = null,
    val voiceLastReply: String = "",
    val loadingAttachment: Boolean = false,
)

class ChatViewModel(
    private val repository: FirestoreRepository,
    private val aiEngine: NexusAiEngine,
    private val networkMonitor: NetworkMonitor,
    private val appPreferences: AppPreferences,
    private val currentUserId: String,
    private val initialDisplayName: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    val manualOfflineMode: StateFlow<Boolean> = appPreferences.manualOfflineMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val selectedVoiceId: StateFlow<String> = appPreferences.selectedVoiceId
        .stateIn(viewModelScope, SharingStarted.Eagerly, VoiceCatalog.defaultVoice.id)

    val autoReadAloud: StateFlow<Boolean> = appPreferences.autoReadAloud
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val themeAccentArgb: StateFlow<Int> = appPreferences.themeAccentArgb
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.example.ui.theme.ThemeCatalog.DEFAULT_ACCENT_ARGB)

    val deviceHasNetwork: StateFlow<Boolean> = networkMonitor.onlineState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), networkMonitor.isCurrentlyOnline())

    val isOnline: StateFlow<Boolean> = combine(
        networkMonitor.onlineState,
        appPreferences.manualOfflineMode,
    ) { hasNet, manualOff -> hasNet && !manualOff }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), networkMonitor.isCurrentlyOnline())

    private val _account = MutableStateFlow<UserAccount?>(null)
    val account: StateFlow<UserAccount?> = _account.asStateFlow()

    private val _threads = MutableStateFlow<List<ChatThread>>(emptyList())
    val threads: StateFlow<List<ChatThread>> = _threads.asStateFlow()

    private val _customBots = MutableStateFlow<List<CustomBot>>(emptyList())
    val customBots: StateFlow<List<CustomBot>> = _customBots.asStateFlow()

    private var messagesJob: Job? = null
    private var generationJob: Job? = null

    init {
        viewModelScope.launch {
            val savedOffline = appPreferences.manualOfflineMode.first()
            repository.setNetworkEnabled(!savedOffline)
        }

        viewModelScope.launch {
            repository.ensureAccountInitialized(currentUserId, initialDisplayName)
                .onSuccess { acct ->
                    _account.value = acct
                    _uiState.update {
                        it.copy(
                            selectedModel = ModelCatalog.byId(acct.defaultModelId),
                            selectedLanguage = acct.defaultLanguage.ifBlank { "Auto" },
                            humanTone = acct.humanToneEnabled,
                        )
                    }
                }
        }

        viewModelScope.launch {
            repository.observeAccount(currentUserId)
                .catch { error ->
                    val fsError = unwrapFsError(error)
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Account stream error", fsError ?: error)
                }
                .collect { acct ->
                    if (acct != null) {
                        _account.value = acct
                        _uiState.update {
                            it.copy(
                                selectedLanguage = acct.defaultLanguage.ifBlank { "Auto" },
                                humanTone = acct.humanToneEnabled,
                            )
                        }
                    }
                }
        }

        viewModelScope.launch {
            repository.observeThreads(currentUserId)
                .catch { error ->
                    val fsError = unwrapFsError(error)
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Threads stream error", fsError ?: error)
                }
                .collect { list ->
                    _threads.value = list
                }
        }

        viewModelScope.launch {
            repository.observeCustomBots(currentUserId)
                .catch { error ->
                    val fsError = unwrapFsError(error)
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Bots stream error", fsError ?: error)
                }
                .collect { list ->
                    _customBots.value = list
                }
        }
    }

    fun onComposerChanged(text: String) {
        _uiState.update { it.copy(composerText = text) }
    }

    fun appendComposerText(spoken: String) {
        val clean = spoken.trim()
        if (clean.isEmpty()) return
        _uiState.update { state ->
            val next = if (state.composerText.isBlank()) clean
            else "${state.composerText.trimEnd()} $clean"
            state.copy(composerText = next)
        }
    }

    fun toggleThinkEffortlessly() {
        _uiState.update { it.copy(thinkEffortlessly = !it.thinkEffortlessly) }
    }

    fun toggleWebFocus() {
        _uiState.update { it.copy(webFocus = !it.webFocus) }
    }

    fun selectModel(model: AiModelOption) {
        _uiState.update { it.copy(selectedModel = model, errorMessage = null) }
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, defaultModelId = model.id)
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, darkModeEnabled = enabled)
        }
    }

    fun setOfflineMode(enabled: Boolean) {
        if (enabled) {
            generationJob?.cancel()
            _uiState.update {
                it.copy(
                    isGenerating = false,
                    streamingText = "",
                    infoBanner = "Offline Mode ON — chats & bots stay available locally and sync when you return Online.",
                    errorMessage = null,
                )
            }
        } else {
            val hasNet = networkMonitor.isCurrentlyOnline()
            _uiState.update {
                it.copy(
                    infoBanner = if (hasNet) {
                        "Online Mode ON — syncing local changes and enabling cloud AI."
                    } else {
                        "Online Mode ON — waiting for internet connection to sync and run cloud AI."
                    },
                    errorMessage = null,
                )
            }
        }
        viewModelScope.launch {
            appPreferences.setManualOfflineMode(enabled)
            repository.setNetworkEnabled(!enabled)
        }
    }

    fun toggleHumanTone(enabled: Boolean) {
        _uiState.update { it.copy(humanTone = enabled) }
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, humanToneEnabled = enabled)
        }
    }

    fun selectLanguage(language: String) {
        _uiState.update { it.copy(selectedLanguage = language) }
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, defaultLanguage = language)
        }
    }

    fun selectVoice(voice: VoiceProfile) {
        _uiState.update {
            it.copy(
                infoBanner = "Voice set to ${voice.name} (${voice.gender.label} · ${voice.styleTag}).",
                errorMessage = null,
            )
        }
        viewModelScope.launch {
            appPreferences.setSelectedVoiceId(voice.id)
        }
    }

    fun setAutoReadAloud(enabled: Boolean) {
        val voice = VoiceCatalog.byId(selectedVoiceId.value)
        _uiState.update {
            it.copy(
                infoBanner = if (enabled) {
                    "Auto Read Aloud ON — new replies will speak immediately as ${voice.name}."
                } else {
                    "Auto Read Aloud OFF — tap Read Aloud on any reply whenever you want audio."
                },
                errorMessage = null,
            )
        }
        viewModelScope.launch {
            appPreferences.setAutoReadAloud(enabled)
        }
    }

    fun setThemeAccentArgb(argb: Int) {
        viewModelScope.launch {
            appPreferences.setThemeAccentArgb(argb)
        }
    }

    fun showNotice(message: String) {
        _uiState.update { it.copy(infoBanner = message, errorMessage = null) }
    }

    fun startNewChat(bot: BotPersona = _uiState.value.activeBot) {
        generationJob?.cancel()
        messagesJob?.cancel()
        _uiState.update {
            it.copy(
                activeThreadId = null,
                activeBot = bot,
                selectedModel = ModelCatalog.byId(bot.defaultModelId),
                messages = emptyList(),
                streamingText = "",
                isGenerating = false,
                errorMessage = null,
                infoBanner = null,
                pendingAttachments = emptyList(),
            )
        }
    }

    fun openThread(thread: ChatThread) {
        generationJob?.cancel()
        val bot = BuiltInBots.resolve(thread.botId, _customBots.value)
        _uiState.update {
            it.copy(
                activeThreadId = thread.id,
                activeBot = bot,
                selectedModel = ModelCatalog.byId(thread.modelId),
                streamingText = "",
                isGenerating = false,
                errorMessage = null,
            )
        }
        listenToMessages(thread.id)
    }

    fun deleteThread(threadId: String) {
        viewModelScope.launch {
            repository.deleteThread(currentUserId, threadId)
            if (_uiState.value.activeThreadId == threadId) {
                startNewChat()
            }
        }
    }

    private fun listenToMessages(threadId: String) {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            repository.observeMessages(currentUserId, threadId)
                .catch { error ->
                    val fsError = unwrapFsError(error)
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Messages stream error", fsError ?: error)
                    _uiState.update {
                        it.copy(errorMessage = fsError?.message ?: "Could not load conversation history.")
                    }
                }
                .collect { msgs ->
                    _uiState.update { it.copy(messages = msgs) }
                }
        }
    }

    fun attachUri(context: Context, uri: Uri, forcedKind: AttachmentKind? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(loadingAttachment = true, errorMessage = null) }
            AttachmentHelper.loadAttachment(context, uri, forcedKind)
                .onSuccess { attachment ->
                    _uiState.update {
                        it.copy(
                            loadingAttachment = false,
                            pendingAttachments = (it.pendingAttachments + attachment).take(4),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            loadingAttachment = false,
                            errorMessage = err.localizedMessage ?: "Could not load selected file.",
                        )
                    }
                }
        }
    }

    fun removeAttachment(uri: Uri) {
        _uiState.update { state ->
            state.copy(pendingAttachments = state.pendingAttachments.filterNot { it.uri == uri })
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, infoBanner = null) }
    }

    fun stopGenerating() {
        generationJob?.cancel()
        _uiState.update { it.copy(isGenerating = false, streamingText = "") }
    }

    fun sendVoicePrompt(spokenText: String, onReplyComplete: (String, String?) -> Unit) {
        if (spokenText.isBlank()) return
        sendMessage(overridePrompt = spokenText, onReplyComplete = onReplyComplete)
    }

    fun retryLastMessage() {
        val last = _uiState.value.lastFailedPrompt ?: return
        _uiState.update { it.copy(errorMessage = null) }
        sendMessage(overridePrompt = last)
    }

    fun sendMessage(
        overridePrompt: String? = null,
        onReplyComplete: ((String, String?) -> Unit)? = null,
    ) {
        val state = _uiState.value
        if (state.isGenerating) return
        val promptText = (overridePrompt ?: state.composerText).trim()
        val attachments = if (overridePrompt != null) emptyList() else state.pendingAttachments
        if (promptText.isEmpty() && attachments.isEmpty()) return

        if (manualOfflineMode.value || !networkMonitor.isCurrentlyOnline()) {
            // Save note locally to Firestore offline cache (syncs automatically when back Online)
            val savedPrompt = promptText.ifEmpty { "Offline note (${attachments.first().displayName})" }
            val attachmentSummary = attachments.takeIf { it.isNotEmpty() }
                ?.joinToString(", ") { it.displayName }
            _uiState.update {
                it.copy(
                    composerText = if (overridePrompt == null) "" else it.composerText,
                    pendingAttachments = if (overridePrompt == null) emptyList() else it.pendingAttachments,
                    errorMessage = null,
                    infoBanner = if (manualOfflineMode.value) {
                        "Saved locally in Offline Mode — switch to Online Mode for AI replies."
                    } else {
                        "No connection — saved locally. Reconnect for AI replies."
                    },
                    lastFailedPrompt = savedPrompt,
                )
            }
            viewModelScope.launch {
                var threadId = state.activeThreadId
                if (threadId == null) {
                    val created = repository.createThread(
                        uid = currentUserId,
                        title = savedPrompt.take(48).ifEmpty { "Offline Note" },
                        bot = state.activeBot,
                        modelId = state.selectedModel.id,
                    ).getOrNull() ?: return@launch
                    threadId = created
                    _uiState.update { it.copy(activeThreadId = created) }
                    listenToMessages(created)
                }
                repository.addMessage(
                    uid = currentUserId,
                    threadId = threadId,
                    role = "user",
                    text = savedPrompt,
                    modelLabel = "${state.activeBot.name} (Offline Note)",
                    attachmentSummary = attachmentSummary,
                    creditsCost = 0,
                )
                repository.updateThreadSummary(
                    uid = currentUserId,
                    threadId = threadId,
                    modelId = state.selectedModel.id,
                    lastPreview = savedPrompt,
                    incrementCount = 1L,
                )
            }
            return
        }

        val creditCost = state.selectedModel.creditCost +
            (if (state.thinkEffortlessly && state.selectedModel.id != "nexus_reason") CreditCosts.DEEP_THINK_SURCHARGE else 0) +
            (if (attachments.isNotEmpty()) CreditCosts.ATTACHMENT_SURCHARGE else 0)

        val remaining = _account.value?.weeklyCreditsRemaining ?: WEEKLY_CREDIT_ALLOWANCE.toLong()
        if (remaining < creditCost) {
            _uiState.update {
                it.copy(
                    errorMessage = "Insufficient weekly credits ($remaining left; needs $creditCost). Your 10,000 credits reset weekly.",
                )
            }
            return
        }

        val attachmentSummary = attachments.takeIf { it.isNotEmpty() }
            ?.joinToString(", ") { it.displayName }

        val historySnapshot = state.messages
        val displayPrompt = promptText.ifEmpty { "Analyze attached ${attachments.first().kind.name.lowercase()}" }

        _uiState.update {
            it.copy(
                composerText = if (overridePrompt == null) "" else it.composerText,
                pendingAttachments = if (overridePrompt == null) emptyList() else it.pendingAttachments,
                isGenerating = true,
                streamingText = "",
                errorMessage = null,
                lastFailedPrompt = promptText,
            )
        }

        generationJob = viewModelScope.launch {
            try {
                var threadId = state.activeThreadId
                if (threadId == null) {
                    val title = displayPrompt.take(48).ifEmpty { "New Chat" }
                    val created = repository.createThread(
                        uid = currentUserId,
                        title = title,
                        bot = state.activeBot,
                        modelId = state.selectedModel.id,
                    ).getOrElse { throw it }
                    threadId = created
                    _uiState.update { it.copy(activeThreadId = created) }
                    listenToMessages(created)
                }

                // Persist user message immediately (Firestore caches locally too)
                repository.addMessage(
                    uid = currentUserId,
                    threadId = threadId,
                    role = "user",
                    text = displayPrompt,
                    modelLabel = state.activeBot.name,
                    attachmentSummary = attachmentSummary,
                    creditsCost = 0,
                )
                repository.updateThreadSummary(
                    uid = currentUserId,
                    threadId = threadId,
                    modelId = state.selectedModel.id,
                    lastPreview = displayPrompt,
                    incrementCount = 1L,
                )

                // Stream reply from Firebase AI Logic
                val reply = aiEngine.streamChatReply(
                    history = historySnapshot,
                    userText = promptText,
                    attachments = attachments,
                    bot = state.activeBot,
                    modelOption = state.selectedModel,
                    language = state.selectedLanguage,
                    humanTone = state.humanTone,
                    webFocus = state.webFocus,
                    deepThink = state.thinkEffortlessly,
                    onPartialText = { partial ->
                        _uiState.update { it.copy(streamingText = partial) }
                    },
                )

                val label = buildString {
                    append(state.selectedModel.name)
                    if (state.thinkEffortlessly) append(" · Deep")
                }

                val assistantMsgId = repository.addMessage(
                    uid = currentUserId,
                    threadId = threadId,
                    role = "assistant",
                    text = reply,
                    modelLabel = label,
                    thoughtSummary = if (state.thinkEffortlessly) "Extended reasoning enabled" else null,
                    creditsCost = creditCost,
                ).getOrNull()
                repository.updateThreadSummary(
                    uid = currentUserId,
                    threadId = threadId,
                    modelId = state.selectedModel.id,
                    lastPreview = reply,
                    incrementCount = 1L,
                )
                repository.spendCredits(currentUserId, remaining, creditCost)

                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingText = "",
                        voiceLastReply = reply,
                        lastFailedPrompt = null,
                    )
                }
                onReplyComplete?.invoke(reply, assistantMsgId)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingText = "",
                        errorMessage = "Response timed out. Please retry — or switch to Kairo Spark for instant answers.",
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGenerating = false, streamingText = "") }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingText = "",
                        errorMessage = e.localizedMessage ?: "Generation failed. Please try again.",
                    )
                }
            }
        }
    }

    private fun unwrapFsError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
