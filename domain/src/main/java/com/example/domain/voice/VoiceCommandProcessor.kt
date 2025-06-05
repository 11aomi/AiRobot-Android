package com.example.domain.voice

import com.example.domain.voice.model.VoiceCommand
import kotlinx.coroutines.flow.Flow

interface VoiceCommandProcessor {
    fun processCommand(command: String): Flow<VoiceCommand>
    fun isWakeWord(text: String): Boolean
    suspend fun synthesizeSpeech(text: String)
    fun startListening()
    fun stopListening()
} 