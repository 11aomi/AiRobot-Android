package app.web.drjackycv.domain.voice

/**
 * 语音助手的状态
 */
sealed class VoiceState {
    object Idle : VoiceState()
    object Listening : VoiceState()
    object WakeWordDetected : VoiceState()
    object Processing : VoiceState()
    object Speaking : VoiceState()
    data class Error(val error: VoiceError) : VoiceState()
}

/**
 * 语音相关的错误类型
 */
sealed class VoiceError {
    object NoPermission : VoiceError()
    object NoMicrophone : VoiceError()
    object ModelNotFound : VoiceError()
    object InitializationFailed : VoiceError()
    object RecognitionFailed : VoiceError()
    object SynthesisFailed : VoiceError()
    data class Unknown(val message: String) : VoiceError()
}

/**
 * 语音识别结果
 */
data class RecognitionResult(
    val text: String,
    val confidence: Float = 0f,
    val isFinal: Boolean = false
)

/**
 * 语音命令
 */
sealed class VoiceCommand {
    data class SimpleQuery(val text: String) : VoiceCommand()
    data class TimeQuery(val text: String) : VoiceCommand()
    data class WeatherQuery(val text: String) : VoiceCommand()
    data class VehicleControl(val text: String) : VoiceCommand()
    data class Unknown(val text: String) : VoiceCommand()
}

/**
 * 语音响应
 */
data class VoiceResponse(
    val text: String,
    val shouldSpeak: Boolean = true
) {
    companion object {
        // 表示需要转发到LLM的特殊标记
        const val FORWARD_TO_LLM = "FORWARD_TO_LLM"
    }
} 