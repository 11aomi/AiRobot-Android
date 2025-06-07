data class VoiceAssistantUiState(
    val isListening: Boolean = false,
    val isAwakened: Boolean = false,
    val hasRecorderError: Boolean = false,
    val hasRecognizerError: Boolean = false,
    val hasTtsError: Boolean = false,
    val recognitionResults: List<String> = emptyList(),
    val recognizedText: String = "",
    val response: String = "",
    val error: String = "",
    val isRecognizerInitialized: Boolean = false,
    val isSynthesizerInitialized: Boolean = false,
    val hasRecordPermission: Boolean = false,
    val shouldShowPermissionRationale: Boolean = false
)