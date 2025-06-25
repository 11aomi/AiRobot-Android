package app.web.drjackycv.data.chat.repository

import android.content.Context
import com.aallam.openai.api.chat.ChatCompletionChunk
import com.aallam.openai.api.chat.ChatCompletionRequest
import com.aallam.openai.api.chat.ChatMessage
import com.aallam.openai.api.chat.ChatRole
import com.aallam.openai.api.model.ModelId
import com.aallam.openai.client.OpenAI
import com.aallam.openai.client.OpenAIHost
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.BlockThreshold
import com.google.ai.client.generativeai.type.Content
import com.google.ai.client.generativeai.type.GenerateContentResponse
import com.google.ai.client.generativeai.type.HarmCategory
import com.google.ai.client.generativeai.type.SafetySetting
import com.google.ai.client.generativeai.type.content
import com.google.ai.client.generativeai.type.generationConfig
import app.web.drjackycv.data.chat.constants.ModelConstants
import app.web.drjackycv.data.chat.database.dao.ChatRoomDao
import app.web.drjackycv.data.chat.database.dao.MessageDao
import app.web.drjackycv.data.chat.dto.anthropic.common.MessageRole
import app.web.drjackycv.data.chat.dto.anthropic.common.TextContent
import app.web.drjackycv.data.chat.dto.anthropic.request.InputMessage
import app.web.drjackycv.data.chat.dto.anthropic.request.MessageRequest
import app.web.drjackycv.data.chat.dto.anthropic.response.ContentDeltaResponseChunk
import app.web.drjackycv.data.chat.dto.anthropic.response.ErrorResponseChunk
import app.web.drjackycv.data.chat.dto.anthropic.response.MessageResponseChunk
import app.web.drjackycv.data.chat.mapper.ChatRoomMapper
import app.web.drjackycv.data.chat.mapper.MessageMapper
import app.web.drjackycv.data.chat.network.api.AnthropicAPI
import app.web.drjackycv.domain.chat.entity.ApiState
import app.web.drjackycv.domain.chat.entity.ApiType
import app.web.drjackycv.domain.chat.entity.ChatRoom
import app.web.drjackycv.domain.chat.entity.Message
import app.web.drjackycv.domain.chat.repository.ChatRepository
import app.web.drjackycv.domain.chat.repository.SettingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart

/**
 * 聊天仓库实现类
 *
 * 该类是应用的核心组件，实现了与各种AI平台的通信逻辑
 * 负责处理聊天消息的发送、接收和存储
 * 支持OpenAI、Anthropic、Google、Groq和Ollama多种AI服务
 */
class ChatRepositoryImpl @Inject constructor(
    private val appContext: Context,
    private val chatRoomDao: ChatRoomDao,
    private val messageDao: MessageDao,
    private val settingRepository: SettingRepository,
    private val anthropicAPI: AnthropicAPI,
    private val chatRoomMapper: ChatRoomMapper,
    private val messageMapper: MessageMapper
) : ChatRepository {

    // 不同平台的API客户端，按需延迟初始化
    private lateinit var openAI: OpenAI
    private lateinit var google: GenerativeModel
    private lateinit var ollama: OpenAI
    private lateinit var groq: OpenAI
    private lateinit var deepseek: OpenAI

    /**
     * 完成OpenAI聊天请求
     *
     * 使用OpenAI API发送聊天请求并接收流式响应
     *
     * @param question 用户问题消息
     * @param history 聊天历史记录
     * @return 包含API响应状态的Flow，发送Success(文本片段)、Loading、Error或Done状态
     */
    override suspend fun completeOpenAIChat(question: Message, history: List<Message>): Flow<ApiState> {
        val platform = checkNotNull(settingRepository.fetchPlatforms().firstOrNull { it.name == ApiType.OPENAI })
        openAI = OpenAI(platform.token ?: "", host = OpenAIHost(baseUrl = platform.apiUrl))

        val generatedMessages = messageToOpenAICompatibleMessage(ApiType.OPENAI, history + listOf(question))
        val generatedMessageWithPrompt = listOf(
            ChatMessage(role = ChatRole.System, content = platform.systemPrompt ?: ModelConstants.OPENAI_PROMPT)
        ) + generatedMessages
        val chatCompletionRequest = ChatCompletionRequest(
            model = ModelId(platform.model ?: ""),
            messages = generatedMessageWithPrompt,
            temperature = platform.temperature?.toDouble(),
            topP = platform.topP?.toDouble()
        )

        return openAI.chatCompletions(chatCompletionRequest)
            .map<ChatCompletionChunk, ApiState> { chunk -> ApiState.Success(chunk.choices.getOrNull(0)?.delta?.content ?: "") }
            .catch { throwable -> emit(ApiState.Error(throwable.message ?: "Unknown error")) }
            .onStart { emit(ApiState.Loading) }
            .onCompletion { emit(ApiState.Done) }
    }

    /**
     * 完成Anthropic聊天请求
     *
     * 使用Anthropic API发送聊天请求并接收流式响应
     *
     * @param question 用户问题消息
     * @param history 聊天历史记录
     * @return 包含API响应状态的Flow，发送Success(文本片段)、Loading、Error或Done状态
     */
    override suspend fun completeAnthropicChat(question: Message, history: List<Message>): Flow<ApiState> {
        val platform = checkNotNull(settingRepository.fetchPlatforms().firstOrNull { it.name == ApiType.ANTHROPIC })
        anthropicAPI.setToken(platform.token)
        anthropicAPI.setAPIUrl(platform.apiUrl)

        val generatedMessages = messageToAnthropicMessage(history + listOf(question))
        val messageRequest = MessageRequest(
            model = platform.model ?: "",
            messages = generatedMessages,
            maxTokens = ModelConstants.ANTHROPIC_MAXIMUM_TOKEN,
            systemPrompt = platform.systemPrompt ?: ModelConstants.DEFAULT_PROMPT,
            stream = true,
            temperature = platform.temperature,
            topP = platform.topP
        )

        return anthropicAPI.streamChatMessage(messageRequest)
            .map<MessageResponseChunk, ApiState> { chunk ->
                when (chunk) {
                    is ContentDeltaResponseChunk -> ApiState.Success(chunk.delta.text)
                    is ErrorResponseChunk -> throw Error(chunk.error.message)
                    else -> ApiState.Success("")
                }
            }
            .catch { throwable -> emit(ApiState.Error(throwable.message ?: "Unknown error")) }
            .onStart { emit(ApiState.Loading) }
            .onCompletion { emit(ApiState.Done) }
    }

    /**
     * 完成Google聊天请求
     *
     * 使用Google Gemini API发送聊天请求并接收流式响应
     *
     * @param question 用户问题消息
     * @param history 聊天历史记录
     * @return 包含API响应状态的Flow，发送Success(文本片段)、Loading、Error或Done状态
     */
    override suspend fun completeGoogleChat(question: Message, history: List<Message>): Flow<ApiState> {
        val platform = checkNotNull(settingRepository.fetchPlatforms().firstOrNull { it.name == ApiType.GOOGLE })
        val config = generationConfig {
            temperature = platform.temperature
            topP = platform.topP
        }
        google = GenerativeModel(
            modelName = platform.model ?: "",
            apiKey = platform.token ?: "",
            systemInstruction = content { text(platform.systemPrompt ?: ModelConstants.DEFAULT_PROMPT) },
            generationConfig = config,
            safetySettings = listOf(
                SafetySetting(HarmCategory.DANGEROUS_CONTENT, BlockThreshold.ONLY_HIGH),
                SafetySetting(HarmCategory.SEXUALLY_EXPLICIT, BlockThreshold.NONE)
            )
        )

        val inputContent = messageToGoogleMessage(history)
        val chat = google.startChat(history = inputContent)

        return chat.sendMessageStream(question.content)
            .map<GenerateContentResponse, ApiState> { response -> ApiState.Success(response.text ?: "") }
            .catch { throwable -> emit(ApiState.Error(throwable.message ?: "Unknown error")) }
            .onStart { emit(ApiState.Loading) }
            .onCompletion { emit(ApiState.Done) }
    }

    /**
     * 完成Groq聊天请求
     *
     * 使用Groq API发送聊天请求并接收流式响应
     * Groq使用与OpenAI兼容的API格式
     *
     * @param question 用户问题消息
     * @param history 聊天历史记录
     * @return 包含API响应状态的Flow，发送Success(文本片段)、Loading、Error或Done状态
     */
    override suspend fun completeGroqChat(question: Message, history: List<Message>): Flow<ApiState> {
        val platform = checkNotNull(settingRepository.fetchPlatforms().firstOrNull { it.name == ApiType.GROQ })
        groq = OpenAI(platform.token ?: "", host = OpenAIHost(baseUrl = platform.apiUrl))

        val generatedMessages = messageToOpenAICompatibleMessage(ApiType.GROQ, history + listOf(question))
        val generatedMessageWithPrompt = listOf(
            ChatMessage(role = ChatRole.System, content = platform.systemPrompt ?: ModelConstants.DEFAULT_PROMPT)
        ) + generatedMessages
        val chatCompletionRequest = ChatCompletionRequest(
            model = ModelId(platform.model ?: ""),
            messages = generatedMessageWithPrompt,
            temperature = platform.temperature?.toDouble(),
            topP = platform.topP?.toDouble()
        )

        return groq.chatCompletions(chatCompletionRequest)
            .map<ChatCompletionChunk, ApiState> { chunk -> ApiState.Success(chunk.choices.getOrNull(0)?.delta?.content ?: "") }
            .catch { throwable -> emit(ApiState.Error(throwable.message ?: "Unknown error")) }
            .onStart { emit(ApiState.Loading) }
            .onCompletion { emit(ApiState.Done) }
    }

    /**
     * 完成Ollama聊天请求
     *
     * 使用Ollama API发送聊天请求并接收流式响应
     * Ollama使用与OpenAI兼容的API格式
     *
     * @param question 用户问题消息
     * @param history 聊天历史记录
     * @return 包含API响应状态的Flow，发送Success(文本片段)、Loading、Error或Done状态
     */
    override suspend fun completeOllamaChat(question: Message, history: List<Message>): Flow<ApiState> {
        val platform = checkNotNull(settingRepository.fetchPlatforms().firstOrNull { it.name == ApiType.OLLAMA })
        ollama = OpenAI(platform.token ?: "", host = OpenAIHost(baseUrl = "${platform.apiUrl}v1/"))

        val generatedMessages = messageToOpenAICompatibleMessage(ApiType.OLLAMA, history + listOf(question))
        val generatedMessageWithPrompt = listOf(
            ChatMessage(role = ChatRole.System, content = platform.systemPrompt ?: ModelConstants.DEFAULT_PROMPT)
        ) + generatedMessages
        val chatCompletionRequest = ChatCompletionRequest(
            model = ModelId(platform.model ?: ""),
            messages = generatedMessageWithPrompt,
            temperature = platform.temperature?.toDouble(),
            topP = platform.topP?.toDouble()
        )

        return ollama.chatCompletions(chatCompletionRequest)
            .map<ChatCompletionChunk, ApiState> { chunk -> ApiState.Success(chunk.choices.getOrNull(0)?.delta?.content ?: "") }
            .catch { throwable -> emit(ApiState.Error(throwable.message ?: "Unknown error")) }
            .onStart { emit(ApiState.Loading) }
            .onCompletion { emit(ApiState.Done) }
    }

    /**
     * 完成DeepSeek聊天请求
     *
     * 使用DeepSeek API发送聊天请求并接收流式响应
     * DeepSeek使用与OpenAI兼容的API格式
     *
     * @param question 用户问题消息
     * @param history 聊天历史记录
     * @return 包含API响应状态的Flow，发送Success(文本片段)、Loading、Error或Done状态
     */
    override suspend fun completeDeepSeekChat(question: Message, history: List<Message>): Flow<ApiState> {
        val platform = checkNotNull(settingRepository.fetchPlatforms().firstOrNull { it.name == ApiType.DEEPSEEK })
        deepseek = OpenAI(platform.token ?: "", host = OpenAIHost(baseUrl = platform.apiUrl))

        val generatedMessages = messageToOpenAICompatibleMessage(ApiType.DEEPSEEK, history + listOf(question))
        val generatedMessageWithPrompt = listOf(
            ChatMessage(role = ChatRole.System, content = platform.systemPrompt ?: ModelConstants.DEFAULT_PROMPT)
        ) + generatedMessages
        val chatCompletionRequest = ChatCompletionRequest(
            model = ModelId(platform.model ?: ""),
            messages = generatedMessageWithPrompt,
            temperature = platform.temperature?.toDouble(),
            topP = platform.topP?.toDouble()
        )

        return deepseek.chatCompletions(chatCompletionRequest)
            .map<ChatCompletionChunk, ApiState> { chunk -> ApiState.Success(chunk.choices.getOrNull(0)?.delta?.content ?: "") }
            .catch { throwable -> emit(ApiState.Error(throwable.message ?: "Unknown error")) }
            .onStart { emit(ApiState.Loading) }
            .onCompletion { emit(ApiState.Done) }
    }

    /**
     * 获取聊天室列表
     *
     * @return 所有聊天室的列表，按照数据库中的顺序排序
     */
    override suspend fun fetchChatList(): List<ChatRoom> {
        return chatRoomDao.getChatRooms().map { chatRoomMapper.mapToDomain(it) }
    }

    /**
     * 获取特定聊天室的消息
     *
     * @param chatId 聊天室ID
     * @return 该聊天室的所有消息列表
     */
    override suspend fun fetchMessages(chatId: Int): List<Message> {
        return messageDao.loadMessages(chatId).map { messageMapper.mapToDomain(it) }
    }

    /**
     * 生成默认聊天标题
     *
     * 使用聊天中的第一个用户消息作为默认标题
     *
     * @param messages 消息列表
     * @return 生成的默认标题，长度最多50个字符，如果没有用户消息则返回null
     */
    override fun generateDefaultChatTitle(messages: List<Message>): String? =
        messages.sortedBy { it.createdAt }.firstOrNull { it.platformType == null }?.content?.replace('\n', ' ')?.take(50)

    /**
     * 更新聊天室标题
     *
     * @param chatRoom 要更新的聊天室
     * @param title 新标题，会被处理为不超过50个字符且没有换行符
     */
    override suspend fun updateChatTitle(chatRoom: ChatRoom, title: String) {
        val dataEntity = chatRoomMapper.mapToEntity(chatRoom.copy(title = title.replace('\n', ' ').take(50)))
        chatRoomDao.editChatRoom(dataEntity)
    }

    /**
     * 保存聊天记录
     *
     * 如果是新聊天，则创建新的聊天室和消息
     * 如果是已有聊天，则更新现有记录
     *
     * @param chatRoom 聊天室对象
     * @param messages 消息列表
     * @return 保存后的聊天室对象，如果是新聊天则包含新生成的ID和标题
     */
    override suspend fun saveChat(chatRoom: ChatRoom, messages: List<Message>): ChatRoom {
        if (chatRoom.id == 0) {
            // 新聊天
            val chatRoomEntity = chatRoomMapper.mapToEntity(chatRoom)
            val chatId = chatRoomDao.addChatRoom(chatRoomEntity).toInt()
            val updatedMessages = messages.map { messageMapper.mapToEntity(it.copy(chatId = chatId)) }
            messageDao.addMessages(*updatedMessages.toTypedArray())

            val savedChatRoom = chatRoom.copy(id = chatId)
            val title = messages.firstOrNull()?.content?.replace('\n', ' ')?.take(50) ?: ""
            updateChatTitle(savedChatRoom, title)

            return savedChatRoom.copy(title = title)
        }

        // 已有聊天更新
        val savedMessages = fetchMessages(chatRoom.id)
        val updatedMessages = messages.map { message ->
            messageMapper.mapToEntity(message.copy(chatId = chatRoom.id))
        }

        val shouldBeDeleted = savedMessages.filter { existing ->
            messages.none { it.id == existing.id }
        }

        val shouldBeUpdated = messages.filter { new ->
            savedMessages.any { existing -> existing.id == new.id && existing != new }
        }

        val shouldBeAdded = messages.filter { new ->
            savedMessages.none { existing -> existing.id == new.id }
        }

        chatRoomDao.editChatRoom(chatRoomMapper.mapToEntity(chatRoom))

        if (shouldBeDeleted.isNotEmpty()) {
            messageDao.deleteMessages(*shouldBeDeleted.map { messageMapper.mapToEntity(it) }.toTypedArray())
        }

        if (shouldBeUpdated.isNotEmpty()) {
            messageDao.editMessages(*shouldBeUpdated.map { messageMapper.mapToEntity(it) }.toTypedArray())
        }

        if (shouldBeAdded.isNotEmpty()) {
            messageDao.addMessages(*shouldBeAdded.map { messageMapper.mapToEntity(it) }.toTypedArray())
        }

        return chatRoom
    }

    /**
     * 删除多个聊天室及其消息
     *
     * @param chatRooms 要删除的聊天室列表
     */
    override suspend fun deleteChats(chatRooms: List<ChatRoom>) {
        chatRooms.forEach { chatRoom ->
            val chatId = chatRoom.id
            val messages = messageDao.loadMessages(chatId)
            if (messages.isNotEmpty()) {
                messageDao.deleteMessages(*messages.toTypedArray())
            }
            chatRoomDao.deleteChatRooms(chatRoomMapper.mapToEntity(chatRoom))
        }
    }

    /**
     * 将应用内消息格式转换为OpenAI兼容格式
     *
     * @param apiType 目标API类型，用于筛选相关回复
     * @param messages 需要转换的消息列表
     * @return 转换后的OpenAI格式消息列表，只包含用户消息和指定API类型的回复
     */
    private fun messageToOpenAICompatibleMessage(apiType: ApiType, messages: List<Message>): List<ChatMessage> {
        val result = mutableListOf<ChatMessage>()

        messages.forEach { message ->
            when {
                message.platformType == null -> {
                    result.add(
                        ChatMessage(
                            role = ChatRole.User,
                            content = message.content
                        )
                    )
                }
                message.platformType == apiType -> {
                    result.add(
                        ChatMessage(
                            role = ChatRole.Assistant,
                            content = message.content
                        )
                    )
                }
            }
        }

        return result
    }

    /**
     * 将应用内消息格式转换为Anthropic兼容格式
     *
     * @param messages 需要转换的消息列表
     * @return 转换后的Anthropic格式消息列表，只包含用户消息和Anthropic的回复
     */
    private fun messageToAnthropicMessage(messages: List<Message>): List<InputMessage> {
        val result = mutableListOf<InputMessage>()

        messages.forEach { message ->
            when {
                message.platformType == null -> result.add(
                    InputMessage(role = MessageRole.USER, content = listOf(TextContent(text = message.content)))
                )
                message.platformType == ApiType.ANTHROPIC -> result.add(
                    InputMessage(role = MessageRole.ASSISTANT, content = listOf(TextContent(text = message.content)))
                )
            }
        }

        return result
    }

    /**
     * 将应用内消息格式转换为Google兼容格式
     *
     * @param messages 需要转换的消息列表
     * @return 转换后的Google格式消息列表，只包含用户消息和Google的回复
     */
    private fun messageToGoogleMessage(messages: List<Message>): List<Content> {
        val result = mutableListOf<Content>()

        messages.forEach { message ->
            when {
                message.platformType == null -> result.add(content(role = "user") { text(message.content) })
                message.platformType == ApiType.GOOGLE -> result.add(content(role = "model") { text(message.content) })
            }
        }

        return result
    }
}