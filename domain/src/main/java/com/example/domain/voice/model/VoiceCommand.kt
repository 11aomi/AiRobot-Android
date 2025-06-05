package com.example.domain.voice.model

sealed class VoiceCommand {
    data class WakeWord(val word: String = "小豆") : VoiceCommand()
    data class UserCommand(val text: String) : VoiceCommand()
    data class Response(val text: String) : VoiceCommand()
    data class Error(val message: String) : VoiceCommand()
}

enum class VoiceCommandState {
    IDLE,
    AWAKENED,
    LISTENING,
    PROCESSING,
    SPEAKING,
    ERROR
}