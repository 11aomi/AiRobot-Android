package app.web.drjackycv.domain.voice

import kotlinx.coroutines.flow.Flow

interface VoiceAssistantRepository {
    fun startVoiceRecognition(): Flow<String>
    fun stopVoiceRecognition()
    suspend fun synthesizeSpeech(text: String)
    fun isSpeaking(): Boolean
    fun isListening(): Boolean
    fun hasRecordPermission(): Boolean
    fun setRecordPermission(hasPermission: Boolean)
    fun release()
} 