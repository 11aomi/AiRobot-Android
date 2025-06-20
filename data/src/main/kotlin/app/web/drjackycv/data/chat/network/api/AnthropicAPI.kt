package app.web.drjackycv.data.chat.network.api

import app.web.drjackycv.data.chat.dto.anthropic.request.MessageRequest
import app.web.drjackycv.data.chat.dto.anthropic.response.MessageResponseChunk
import kotlinx.coroutines.flow.Flow

/**
 * Anthropic API接口
 *
 * 定义与Anthropic平台交互的方法
 * 遵循Clean Architecture的原则，作为接口提供抽象
 */
interface AnthropicAPI {
    /**
     * 设置API Token
     * @param token API访问令牌
     */
    fun setToken(token: String?)

    /**
     * 设置API URL
     * @param url API基础URL
     */
    fun setAPIUrl(url: String)

    /**
     * 流式获取聊天消息回复
     * @param messageRequest 消息请求对象
     * @return 消息响应块Flow流
     */
    fun streamChatMessage(messageRequest: MessageRequest): Flow<MessageResponseChunk>
}
