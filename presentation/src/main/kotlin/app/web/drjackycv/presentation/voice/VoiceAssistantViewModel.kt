package app.web.drjackycv.presentation.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.domain.voice.VoiceAssistantUseCase
import app.web.drjackycv.domain.voice.VoiceCommand
import app.web.drjackycv.domain.voice.VoiceCommandState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VoiceMessage(
    val content: String,
    val isUser: Boolean
)

data class VoiceAssistantUiState(
    val isListening: Boolean = false,
    val isAwake: Boolean = false,
    val messages: List<VoiceMessage> = emptyList(),
    val error: String = ""
)

@HiltViewModel
class VoiceAssistantViewModel @Inject constructor(
    private val voiceAssistantUseCase: VoiceAssistantUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoiceAssistantUiState())
    val uiState: StateFlow<VoiceAssistantUiState> = _uiState

    init {
        // 监听命令状态
        viewModelScope.launch {
            voiceAssistantUseCase.commandState.collect { state ->
                _uiState.update { it.copy(
                    isListening = state == VoiceCommandState.LISTENING,
                    isAwake = state == VoiceCommandState.AWAKENED || state == VoiceCommandState.LISTENING
                ) }
            }
        }
    }

    fun startListening() {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(error = "") }
                voiceAssistantUseCase.startListening()
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "启动语音识别失败：${e.message}") }
            }
        }
    }

    fun processVoiceInput(text: String) {
        viewModelScope.launch {
            try {
                voiceAssistantUseCase.processVoiceInput(text)
                    .collect { command ->
                        when (command) {
                            is VoiceCommand.WakeWord -> {
                                _uiState.update { state ->
                                    state.copy(
                                        messages = state.messages + VoiceMessage(
                                            content = command.word,
                                            isUser = true
                                        )
                                    )
                                }
                            }
                            is VoiceCommand.UserCommand -> {
                                _uiState.update { state ->
                                    state.copy(
                                        messages = state.messages + VoiceMessage(
                                            content = command.text,
                                            isUser = true
                                        )
                                    )
                                }
                            }
                            is VoiceCommand.Response -> {
                                _uiState.update { state ->
                                    state.copy(
                                        messages = state.messages + VoiceMessage(
                                            content = command.text,
                                            isUser = false
                                        )
                                    )
                                }
                                // 播放语音响应
                                voiceAssistantUseCase.speakResponse(command.text)
                            }
                            is VoiceCommand.Error -> {
                                _uiState.update { it.copy(error = command.message) }
                            }
                        }
                    }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "处理语音输入失败：${e.message}") }
            }
        }
    }

    fun stopListening() {
        viewModelScope.launch {
            try {
                voiceAssistantUseCase.stopListening()
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "停止语音识别失败：${e.message}") }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopListening()
    }
} 