package app.web.drjackycv.domain.chat.repository

import app.web.drjackycv.domain.chat.entity.ApiState
import app.web.drjackycv.domain.chat.entity.ChatRoom
import app.web.drjackycv.domain.chat.entity.Message
import kotlinx.coroutines.flow.Flow

/**
 * 聊天仓库接口
 * 定义与AI聊天相关的所有操作
 */
interface ChatRepository {
    /**
     * 使用OpenAI完成聊天请求
     * @param question 用户提问消息
     * @param history 聊天历史
     * @return 包含聊天响应状态的Flow
     */
    suspend fun completeOpenAIChat(question: Message, history: List<Message>): Flow<ApiState>

    /**
     * 使用Anthropic完成聊天请求
     * @param question 用户提问消息
     * @param history 聊天历史
     * @return 包含聊天响应状态的Flow
     */
    suspend fun completeAnthropicChat(question: Message, history: List<Message>): Flow<ApiState>

    /**
     * 使用Google完成聊天请求
     * @param question 用户提问消息
     * @param history 聊天历史
     * @return 包含聊天响应状态的Flow
     */
    suspend fun completeGoogleChat(question: Message, history: List<Message>): Flow<ApiState>

    /**
     * 使用Groq完成聊天请求
     * @param question 用户提问消息
     * @param history 聊天历史
     * @return 包含聊天响应状态的Flow
     */
    suspend fun completeGroqChat(question: Message, history: List<Message>): Flow<ApiState>

    /**
     * 使用Ollama完成聊天请求
     * @param question 用户提问消息
     * @param history 聊天历史
     * @return 包含聊天响应状态的Flow
     */
    suspend fun completeOllamaChat(question: Message, history: List<Message>): Flow<ApiState>

    /**
     * 使用DeepSeek完成聊天请求
     * @param question 用户提问消息
     * @param history 聊天历史
     * @return 包含聊天响应状态的Flow
     */
    suspend fun completeDeepSeekChat(question: Message, history: List<Message>): Flow<ApiState>

    /**
     * 获取聊天室列表
     * @return 聊天室列表
     */
    suspend fun fetchChatList(): List<ChatRoom>

    /**
     * 获取指定聊天室的消息
     * @param chatId 聊天室ID
     * @return 消息列表
     */
    suspend fun fetchMessages(chatId: Int): List<Message>

    /**
     * 根据消息生成默认聊天标题
     * @param messages 消息列表
     * @return 生成的标题
     */
    fun generateDefaultChatTitle(messages: List<Message>): String?

    /**
     * 更新聊天室标题
     * @param chatRoom 聊天室
     * @param title 新标题
     */
    suspend fun updateChatTitle(chatRoom: ChatRoom, title: String)

    /**
     * 保存聊天记录
     * @param chatRoom 聊天室
     * @param messages 消息列表
     * @return 保存后的聊天室
     */
    suspend fun saveChat(chatRoom: ChatRoom, messages: List<Message>): ChatRoom

    /**
     * 删除聊天室
     * @param chatRooms 要删除的聊天室列表
     */
    suspend fun deleteChats(chatRooms: List<ChatRoom>)
}