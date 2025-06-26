package app.web.drjackycv.domain.voice

/**
 * 语音命令处理器接口
 */
interface CommandProcessor {
    
    /**
     * 解析语音文本为命令
     */
    fun parseCommand(text: String): VoiceCommand
    
    /**
     * 处理语音命令并生成响应
     */
    suspend fun processCommand(command: VoiceCommand): VoiceResponse
    
    /**
     * 处理文本并直接生成响应（便捷方法）
     */
    suspend fun processText(text: String): VoiceResponse {
        val command = parseCommand(text)
        return processCommand(command)
    }
} 