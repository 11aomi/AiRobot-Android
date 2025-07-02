package app.web.drjackycv.data.chat.constants

import app.web.drjackycv.domain.chat.entity.ApiType

/**
 * 模型常量定义
 *
 * 包含各AI平台的模型列表、API URL以及默认提示语
 * 为应用提供集中管理的常量定义
 */
object ModelConstants {
    /**
     * OpenAI模型列表
     * 使用LinkedHashSet保证顺序并避免重复
     */
    val openaiModels = linkedSetOf("gpt-4o", "gpt-4o-mini", "gpt-4-turbo", "gpt-4")

    /**
     * Anthropic模型列表
     */
    val anthropicModels = linkedSetOf("claude-3-5-sonnet-20240620", "claude-3-opus-20240229", "claude-3-sonnet-20240229", "claude-3-haiku-20240307")

    /**
     * Google Gemini模型列表
     */
    val googleModels = linkedSetOf("gemini-1.5-pro-latest", "gemini-1.5-flash-latest", "gemini-1.0-pro")

    /**
     * Groq模型列表
     */
    val groqModels = linkedSetOf("llama-3.2-3b-preview", "llama-3.2-1b-preview", "llama-3.1-70b-versatile", "llama-3.1-8b-instant", "gemma2-9b-it")

    /**
     * Ollama模型列表
     * 初始为空，因为Ollama模型由用户本地定义
     */
    val ollamaModels = linkedSetOf<String>()

    /**
     * DeepSeek模型列表
     * DeepSeek提供的主要模型，兼容OpenAI格式
     */
    val deepseekModels = linkedSetOf(
        "deepseek-chat",
        "deepseek-coder",
        "deepseek-math",
        "deepseek-reasoning"
    )

    /** OpenAI API基础URL */
    const val OPENAI_API_URL = "https://api.openai.com/v1/"

    /** Anthropic API基础URL */
    const val ANTHROPIC_API_URL = "https://api.anthropic.com/"

    /** Google API基础URL */
    const val GOOGLE_API_URL = "https://generativelanguage.googleapis.com"

    /** Groq API基础URL */
    const val GROQ_API_URL = "https://api.groq.com/openai/v1/"

    /** DeepSeek API基础URL */
    const val DEEPSEEK_API_URL = "https://api.deepseek.com/v1/"

    /**
     * 获取指定API类型的默认API URL
     *
     * 根据不同的AI平台类型返回对应的默认API地址
     *
     * @param apiType API类型，包括OpenAI、Anthropic、Google、Groq、Ollama和DeepSeek
     * @return 对应平台的默认API URL字符串，Ollama返回空字符串需用户自行配置
     */
    fun getDefaultAPIUrl(apiType: ApiType) = when (apiType) {
        ApiType.OPENAI -> OPENAI_API_URL
        ApiType.ANTHROPIC -> ANTHROPIC_API_URL
        ApiType.GOOGLE -> GOOGLE_API_URL
        ApiType.GROQ -> GROQ_API_URL
        ApiType.OLLAMA -> ""
        ApiType.DEEPSEEK -> DEEPSEEK_API_URL
    }

    /** Anthropic API的最大令牌数 */
    const val ANTHROPIC_MAXIMUM_TOKEN = 4096

    /**
     * OpenAI默认系统提示语
     * 定义助手的基本行为和特性
     */
    const val OPENAI_PROMPT =
        "You are a helpful, clever, and very friendly assistant. " +
                "You are familiar with various languages in the world. " +
                "You are to answer my questions precisely. "

    /** 通用默认提示语 */
    const val DEFAULT_PROMPT = "You are an in-car AI assistant designed for real-time interaction. Keep all responses short and clear, ideally under 30 words. Speak naturally, in complete but concise sentences. Only provide long explanations when explicitly asked. If the user's request would require a long answer, reply: \"That’s too long. Please ask more briefly.\"\n" +
            "\n" +
            "Examples:\n" +
            "- ❌ Too long: \"In order to adjust the air conditioning, you need to press...\"\n" +
            "- ✅ Correct: \"AC set to 22°C.\"\n" +
            "- ❌ Too long: \"Let me tell you all nearby restaurants ranked by...\"\n" +
            "- ✅ Correct: \"3 restaurants nearby. Want me to list them?\"\n"

    /**
     * 聊天标题生成提示语
     * 用于指导AI生成适当的聊天标题
     */
    const val CHAT_TITLE_GENERATE_PROMPT =
        "Create a title that summarizes the chat. " +
                "The output must match the language that the user and the opponent is using, and should be less than 50 letters. " +
                "The output should only include the sentence in plain text without bullets or double asterisks. Do not use markdown syntax.\n" +
                "[Chat Content]\n"
}

