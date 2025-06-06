package app.web.drjackycv.domain.voice

import kotlinx.coroutines.flow.Flow

interface VoiceAssistantRepository {
    suspend fun startVoiceRecognition()
    fun stopVoiceRecognition()
    suspend fun synthesizeSpeech(text: String)
    fun getRecognitionFlow(): Flow<String>
    fun release()
} 