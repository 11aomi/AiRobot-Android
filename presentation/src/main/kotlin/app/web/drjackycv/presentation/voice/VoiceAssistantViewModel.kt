package app.web.drjackycv.presentation.voice

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.domain.voice.VoiceAssistantRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class VoiceAssistantViewModel @Inject constructor(
    private val voiceAssistantRepository: VoiceAssistantRepository
) : ViewModel() {

    private val _recognitionState = MutableStateFlow<String>("")
    val recognitionState: StateFlow<String> = _recognitionState

    private val _responseText = MutableStateFlow<String>("")
    val responseText: StateFlow<String> = _responseText

    var isListening by mutableStateOf(false)
        private set

    fun initializeVoiceRecognition(context: Context) {
        viewModelScope.launch {
            try {
                // 初始化语音识别
                collectRecognitionResults()
            } catch (e: Exception) {
                _recognitionState.value = "初始化失败: ${e.message}"
            }
        }
    }

    private fun collectRecognitionResults() {
        viewModelScope.launch {
            voiceAssistantRepository.getRecognitionFlow().collect { result ->
                _recognitionState.value = result
                // 这里可以添加语音识别结果的处理逻辑
                processRecognitionResult(result)
            }
        }
    }

    private fun processRecognitionResult(result: String) {
        viewModelScope.launch {
            // 这里添加语音命令处理逻辑
            val response = when {
                result.contains("你好") -> "你好，我是语音助手"
                result.contains("天气") -> "今天天气晴朗"
                result.contains("时间") -> "现在是${java.time.LocalTime.now().toString().substring(0, 5)}"
                else -> "抱歉，我没有理解你的意思"
            }
            _responseText.value = response
            voiceAssistantRepository.synthesizeSpeech(response)
        }
    }

    fun startListening() {
        viewModelScope.launch {
            try {
                isListening = true
                voiceAssistantRepository.startVoiceRecognition()
            } catch (e: Exception) {
                _recognitionState.value = "启动语音识别失败: ${e.message}"
                isListening = false
            }
        }
    }

    fun stopListening() {
        viewModelScope.launch {
            isListening = false
            voiceAssistantRepository.stopVoiceRecognition()
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceAssistantRepository.release()
    }
} 