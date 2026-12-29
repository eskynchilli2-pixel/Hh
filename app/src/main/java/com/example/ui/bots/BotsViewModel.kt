package com.example.ui.bots

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BotTone
import com.example.data.CustomBot
import com.example.data.FirestoreRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class BotsUiState(
    val customBots: List<CustomBot> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

class BotsViewModel(
    private val repository: FirestoreRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BotsUiState())
    val uiState: StateFlow<BotsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeCustomBots(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w("BotsViewModel", "Error observing bots", fsError ?: error)
                    _uiState.value = _uiState.value.copy(
                        errorMessage = fsError?.message ?: "Could not load custom bots."
                    )
                }
                .collect { bots ->
                    _uiState.value = _uiState.value.copy(customBots = bots)
                }
        }
    }

    fun saveBot(
        botId: String?,
        name: String,
        tagline: String,
        systemPrompt: String,
        defaultModelId: String,
        tone: BotTone,
        accentKey: String,
        iconKey: String,
        onSaved: () -> Unit,
    ) {
        if (name.trim().isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Give your bot a name.")
            return
        }
        if (systemPrompt.trim().isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Add personality instructions for your bot.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            repository.saveCustomBot(
                uid = currentUserId,
                botId = botId,
                name = name,
                tagline = tagline,
                systemPrompt = systemPrompt,
                defaultModelId = defaultModelId,
                tone = tone,
                accentKey = accentKey,
                iconKey = iconKey,
            ).onSuccess {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    statusMessage = if (botId == null) "Created \"$name\"" else "Updated \"$name\"",
                )
                onSaved()
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = err.localizedMessage ?: "Could not save bot.",
                )
            }
        }
    }

    fun deleteBot(botId: String) {
        viewModelScope.launch {
            repository.deleteCustomBot(currentUserId, botId)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(statusMessage = "Bot removed")
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        errorMessage = err.localizedMessage ?: "Could not delete bot.",
                    )
                }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, statusMessage = null)
    }
}
