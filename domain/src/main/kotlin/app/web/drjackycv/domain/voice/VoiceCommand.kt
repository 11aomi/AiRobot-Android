package app.web.drjackycv.domain.voice

sealed class VoiceCommand {
    data class Response(val text: String) : VoiceCommand()
    data class Error(val message: String) : VoiceCommand()
    data class WakeWordDetected(val text: String) : VoiceCommand()
    data class SilenceDetected(val duration: Long) : VoiceCommand()
    object Reset : VoiceCommand()
}

/**
 * 语音助手的状态枚举
 */
enum class VoiceCommandState {
    IDLE,           // 初始状态或停止状态
    LISTENING,      // 正在监听，等待唤醒词
    AWAKENED,       // 已检测到唤醒词，等待用户命令
    PROCESSING,     // 正在处理用户命令
    SPEAKING,       // 正在播放语音回答
    ERROR           // 发生错误
}