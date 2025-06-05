package com.example.presentation.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.voice.VoiceAssistantUseCase
import com.example.domain.voice.model.VoiceCommand
import com.example.domain.voice.model.VoiceCommandState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class VoiceAssistantViewModel @Inject constructor(
    private val voiceAssistantUseCase: VoiceAssistantUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<VoiceAssistantUIState>(VoiceAssistantUIState.Initial)
    val uiState: StateFlow<VoiceAssistantUIState> = _uiState

    private var commandProcessingJob: Job? = null
    private var lastActivityTime = System.currentTimeMillis()
    private val commandBuffer = StringBuilder()

    init {
        observeCommandState()
        startInactivityCheck()
    }

    private fun observeCommandState() {
        viewModelScope.launch {
            voiceAssistantUseCase.commandState.collect { state ->
                when (state) {
                    VoiceCommandState.IDLE -> {
                        _uiState.value = VoiceAssistantUIState.Idle("等待唤醒...")
                    }
                    VoiceCommandState.AWAKENED -> {
                        _uiState.value = VoiceAssistantUIState.Awakened("已唤醒，请说出您的指令")
                    }
                    VoiceCommandState.LISTENING -> {
                        _uiState.value = VoiceAssistantUIState.Listening("正在聆听...")
                    }
                    VoiceCommandState.PROCESSING -> {
                        _uiState.value = VoiceAssistantUIState.Processing("正在处理...")
                    }
                    VoiceCommandState.SPEAKING -> {
                        _uiState.value = VoiceAssistantUIState.Speaking("正在回答...")
                    }
                    VoiceCommandState.ERROR -> {
                        _uiState.value = VoiceAssistantUIState.Error("发生错误")
                    }
                }
            }
        }
    }

    private fun startInactivityCheck() {
        viewModelScope.launch {
            while (true) {
                val currentState = voiceAssistantUseCase.commandState.value
                if (currentState == VoiceCommandState.AWAKENED || 
                    currentState == VoiceCommandState.LISTENING) {
                    val inactiveTime = System.currentTimeMillis() - lastActivityTime
                    if (inactiveTime > 5000) { // 5秒无活动
                        resetState()
                    }
                }
                kotlinx.coroutines.delay(1000) // 每秒检查一次
            }
        }
    }

    fun processVoiceInput(text: String) {
        updateLastActivityTime()
        
        commandProcessingJob?.cancel()
        commandProcessingJob = viewModelScope.launch {
            if (commandBuffer.isNotEmpty()) {
                commandBuffer.append(" ")
            }
            commandBuffer.append(text)

            // 等待一段时间，确保收集完整的语音输入
            kotlinx.coroutines.delay(800)

            val completeCommand = commandBuffer.toString()
            voiceAssistantUseCase.processVoiceInput(completeCommand)
                .collect { command ->
                    when (command) {
                        is VoiceCommand.Response -> {
                            _uiState.value = VoiceAssistantUIState.Success(command.text)
                            voiceAssistantUseCase.speakResponse(command.text)
                        }
                        is VoiceCommand.Error -> {
                            _uiState.value = VoiceAssistantUIState.Error(command.message)
                        }
                        else -> {
                            // 处理其他类型的命令
                        }
                    }
                }
            commandBuffer.clear()
        }
    }

    private fun updateLastActivityTime() {
        lastActivityTime = System.currentTimeMillis()
    }

    private fun resetState() {
        commandBuffer.clear()
        commandProcessingJob?.cancel()
        voiceAssistantUseCase.stopListening()
    }

    fun startListening() {
        voiceAssistantUseCase.startListening()
        updateLastActivityTime()
    }

    fun stopListening() {
        voiceAssistantUseCase.stopListening()
    }
}

sealed class VoiceAssistantUIState {
    object Initial : VoiceAssistantUIState()
    data class Idle(val message: String) : VoiceAssistantUIState()
    data class Awakened(val message: String) : VoiceAssistantUIState()
    data class Listening(val message: String) : VoiceAssistantUIState()
    data class Processing(val message: String) : VoiceAssistantUIState()
    data class Speaking(val message: String) : VoiceAssistantUIState()
    data class Success(val response: String) : VoiceAssistantUIState()
    data class Error(val message: String) : VoiceAssistantUIState()
}