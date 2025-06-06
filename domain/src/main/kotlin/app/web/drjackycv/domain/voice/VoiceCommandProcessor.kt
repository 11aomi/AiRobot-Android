package app.web.drjackycv.domain.voice

import app.web.drjackycv.domain.voice.VoiceCommand
import kotlinx.coroutines.flow.Flow

interface VoiceCommandProcessor {
    fun processCommand(command: String): Flow<VoiceCommand>
    fun isWakeWord(text: String): Boolean
    suspend fun synthesizeSpeech(text: String)
    fun startListening()
    fun stopListening()
}