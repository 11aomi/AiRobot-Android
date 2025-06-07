package app.web.drjackycv.domain.voice

import app.web.drjackycv.domain.voice.VoiceCommandProcessor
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
        voiceCommandProcessor.startSilenceDetection()
    }

    fun stopListening() {
        _commandState.value = VoiceCommandState.IDLE
        voiceCommandProcessor.stopListening()
        voiceCommandProcessor.stopSilenceDetection()
        voiceCommandProcessor.resetWakeWordState()
    }

    fun processVoiceInput(text: String): Flow<VoiceCommand> {
        return when {
            voiceCommandProcessor.isWakeWordDetected(text) -> {
                _commandState.value = VoiceCommandState.AWAKENED
                voiceCommandProcessor.processCommand(text)
            }
            _commandState.value == VoiceCommandState.AWAKENED ||
            _commandState.value == VoiceCommandState.LISTENING -> {
                _commandState.value = VoiceCommandState.PROCESSING
                voiceCommandProcessor.processCommand(text)
            }
            else -> {
                voiceCommandProcessor.processCommand(text)
            }
        }
    }

    suspend fun speakResponse(text: String) {
        _commandState.value = VoiceCommandState.SPEAKING
        voiceCommandProcessor.synthesizeSpeech(text)
        _commandState.value = VoiceCommandState.AWAKENED
    }
}