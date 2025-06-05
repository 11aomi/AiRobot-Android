package com.example.domain.voice

import com.example.domain.voice.model.VoiceCommand
import com.example.domain.voice.model.VoiceCommandState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

class VoiceAssistantUseCase @Inject constructor(
    private val voiceCommandProcessor: VoiceCommandProcessor
) {
    private val _commandState = MutableStateFlow<VoiceCommandState>(VoiceCommandState.IDLE)
    val commandState: StateFlow<VoiceCommandState> = _commandState

    fun startListening() {
        _commandState.value = VoiceCommandState.LISTENING
        voiceCommandProcessor.startListening()
    }

    fun stopListening() {
        _commandState.value = VoiceCommandState.IDLE
        voiceCommandProcessor.stopListening()
    }

    fun processVoiceInput(text: String): Flow<VoiceCommand> {
        return when {
            voiceCommandProcessor.isWakeWord(text) -> {
                _commandState.value = VoiceCommandState.AWAKENED
                voiceCommandProcessor.processCommand("你好")
            }
            _commandState.value == VoiceCommandState.AWAKENED || 
            _commandState.value == VoiceCommandState.LISTENING -> {
                _commandState.value = VoiceCommandState.PROCESSING
                voiceCommandProcessor.processCommand(text)
            }
            else -> {
                voiceCommandProcessor.processCommand("未唤醒")
            }
        }
    }

    suspend fun speakResponse(text: String) {
        _commandState.value = VoiceCommandState.SPEAKING
        voiceCommandProcessor.synthesizeSpeech(text)
        _commandState.value = VoiceCommandState.AWAKENED
    }
}