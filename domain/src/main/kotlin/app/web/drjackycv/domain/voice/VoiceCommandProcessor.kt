package app.web.drjackycv.domain.voice

import app.web.drjackycv.domain.voice.VoiceCommand
import kotlinx.coroutines.flow.Flow

interface VoiceCommandProcessor {
    fun startListening()
    fun stopListening()
    fun getRecognitionResults(): Flow<String>
    fun processCommand(text: String): Flow<VoiceCommand>
    suspend fun synthesizeSpeech(text: String)
    fun isWakeWordDetected(text: String): Boolean
    fun resetWakeWordState()
    fun startSilenceDetection()
    fun stopSilenceDetection()
}