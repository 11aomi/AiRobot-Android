package app.web.drjackycv.presentation.voice

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.domain.voice.VoiceCommand
import app.web.drjackycv.domain.voice.VoiceCommandProcessor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VoiceAssistantUiState(
    val isRecognizerInitialized: Boolean = false,
    val isSynthesizerInitialized: Boolean = false,
    val isListening: Boolean = false,
    val recognizedText: String = "",
    val response: String = "",
    val error: String = ""
)

@HiltViewModel
class VoiceAssistantViewModel @Inject constructor(
    private val voiceCommandProcessor: VoiceCommandProcessor
) : ViewModel() {

    var uiState by mutableStateOf(VoiceAssistantUiState())
        private set

    init {
        checkInitializationStatus()
    }

    private fun checkInitializationStatus() {
        viewModelScope.launch {
            try {
                // 这里我们简单地设置为true，因为实际的初始化状态检查已经移到了Repository层
                uiState = uiState.copy(
                    isRecognizerInitialized = true,
                    isSynthesizerInitialized = true
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    error = "初始化检查失败: ${e.message}"
                )
            }
        }
    }

    fun startListening() {
        viewModelScope.launch {
            try {
                uiState = uiState.copy(
                    isListening = true,
                    error = ""
                )
                voiceCommandProcessor.startListening()
            } catch (e: Exception) {
                uiState = uiState.copy(
                    isListening = false,
                    error = "启动语音识别失败: ${e.message}"
                )
            }
        }
    }

    fun stopListening() {
        viewModelScope.launch {
            try {
                voiceCommandProcessor.stopListening()
                uiState = uiState.copy(
                    isListening = false,
                    error = ""
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    error = "停止语音识别失败: ${e.message}"
                )
            }
        }
    }

    fun processVoiceCommand(command: String) {
        viewModelScope.launch {
            voiceCommandProcessor.processCommand(command)
                .catch { e ->
                    uiState = uiState.copy(
                        error = "处理命令失败: ${e.message}"
                    )
                }
                .collect { voiceCommand ->
                    when (voiceCommand) {
                        is VoiceCommand.Response -> {
                            uiState = uiState.copy(
                                response = voiceCommand.text,
                                recognizedText = command
                            )
                            voiceCommandProcessor.synthesizeSpeech(voiceCommand.text)
                        }
                        is VoiceCommand.Error -> {
                            uiState = uiState.copy(
                                error = voiceCommand.message
                            )
                        }
                        else -> {
                            // 处理其他类型的命令
                        }
                    }
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopListening()
    }
} 