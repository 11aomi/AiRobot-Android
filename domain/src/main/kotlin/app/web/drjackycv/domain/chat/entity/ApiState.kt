package app.web.drjackycv.domain.chat.entity

/**
 * API状态密封类
 * 表示与AI服务交互的各种状态
 */
sealed class ApiState {
    /**
     * 加载中状态
     */
    data object Loading : ApiState()

    /**
     * 成功状态，包含文本块
     */
    data class Success(val textChunk: String) : ApiState()

    /**
     * 错误状态，包含错误消息
     */
    data class Error(val message: String) : ApiState()

    /**
     * 完成状态
     */
    data object Done : ApiState()
}