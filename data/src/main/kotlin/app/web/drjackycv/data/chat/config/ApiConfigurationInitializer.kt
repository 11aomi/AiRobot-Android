package app.web.drjackycv.data.chat.config

import android.util.Log
import app.web.drjackycv.domain.chat.entity.ApiType
import app.web.drjackycv.domain.chat.entity.Platform
import app.web.drjackycv.domain.chat.repository.SettingRepository
import app.web.drjackycv.data.chat.constants.ModelConstants
import app.web.drjackycv.data.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * API配置初始化器
 * 
 * 用于在应用启动时初始化各个AI提供商的API配置
 * 包括API密钥、模型、温度等参数
 */
@Singleton
class ApiConfigurationInitializer @Inject constructor(
    private val settingRepository: SettingRepository
) {
    
    private val scope = CoroutineScope(Dispatchers.IO)
    
    /**
     * 初始化所有API配置
     * 
     * 注意：在生产环境中，这些密钥应该从安全的配置文件或环境变量中读取
     * 不要将真实的API密钥硬编码在代码中
     */
    fun initializeApiConfigurations() {
        scope.launch {
            try {
                // 延迟执行，避免启动时阻塞
                delay(2000)
                
                Log.d("ApiConfigurationInitializer", "开始初始化API配置...")
                
                // 批量配置所有API，减少数据库读写次数
                configureBatchApiSettings()
                
                Log.d("ApiConfigurationInitializer", "API配置初始化完成")
                
            } catch (e: Exception) {
                Log.e("ApiConfigurationInitializer", "API配置初始化失败", e)
            }
        }
    }
    
    /**
     * 批量配置所有API设置，优化性能
     */
    private suspend fun configureBatchApiSettings() {
        // 一次性读取所有平台配置
        val platforms = settingRepository.fetchPlatforms().toMutableList()
        var hasChanges = false
        
        // 批量配置所有API
        val apiConfigurations = listOf(
            Triple(ApiType.OPENAI, getOpenAIApiKey(), "gpt-4o-mini") to ModelConstants.OPENAI_API_URL,
            Triple(ApiType.ANTHROPIC, getAnthropicApiKey(), "claude-3-5-sonnet-20240620") to ModelConstants.ANTHROPIC_API_URL,
            Triple(ApiType.GOOGLE, getGoogleApiKey(), "gemini-1.5-flash-latest") to ModelConstants.GOOGLE_API_URL,
            Triple(ApiType.GROQ, getGroqApiKey(), "llama-3.1-8b-instant") to ModelConstants.GROQ_API_URL,
            Triple(ApiType.OLLAMA, null, "llama2") to "http://localhost:11434",
            Triple(ApiType.DEEPSEEK, getDeepSeekApiKey(), "deepseek-chat") to ModelConstants.DEEPSEEK_API_URL
        )
        
        apiConfigurations.forEach { (config, apiUrl) ->
            val (apiType, token, model) = config
            val index = platforms.indexOfFirst { it.name == apiType }
            
            if (index != -1) {
                val isEnabled = when (apiType) {
                    ApiType.DEEPSEEK -> token != null // DeepSeek默认启用（如果有密钥）
                    ApiType.OPENAI -> false // OpenAI不再默认启用
                    else -> false // 其他API默认禁用
                }
                
                val systemPrompt = when (apiType) {
                    ApiType.OPENAI -> ModelConstants.OPENAI_PROMPT
                    else -> ModelConstants.DEFAULT_PROMPT
                }
                
                val updatedPlatform = platforms[index].copy(
                    enabled = isEnabled,
                    apiUrl = apiUrl,
                    token = token ?: "",
                    model = model,
                    temperature = 0.7f,
                    topP = 1.0f,
                    systemPrompt = systemPrompt
                )
                
                platforms[index] = updatedPlatform
                hasChanges = true
                
                if (BuildConfig.DEBUG) {
                    Log.d("ApiConfigurationInitializer", "${apiType}配置完成: ${updatedPlatform.copy(token = "***")}")
                }
            }
        }
        
        // 一次性写入所有更改
        if (hasChanges) {
            settingRepository.updatePlatforms(platforms)
        }
    }
    
    // =============================================================
    // API密钥获取方法
    // 在生产环境中，这些方法应该从安全的配置源读取密钥
    // =============================================================
    
    /**
     * 获取OpenAI API密钥
     * 
     * 生产环境配置方式：
     * 1. 从环境变量读取：System.getenv("OPENAI_API_KEY")
     * 2. 从配置文件读取：读取assets/config/api_keys.properties
     * 3. 从加密存储读取：Android Keystore
     * 4. 从远程配置服务读取：Firebase Remote Config等
     */
    private fun getOpenAIApiKey(): String? {
        // TODO: 在这里配置你的OpenAI API密钥
        // 示例配置方式：
        
        // 方式1：从环境变量读取（推荐用于开发环境）
        // return System.getenv("OPENAI_API_KEY")
        
        // 方式2：从BuildConfig读取（需要在build.gradle中配置）
        // return BuildConfig.OPENAI_API_KEY
        
        // 方式3：硬编码（仅用于测试，生产环境禁止）
        // return "sk-your-openai-api-key-here"
        
        // 当前返回null，需要手动配置
        Log.w("ApiConfigurationInitializer", "OpenAI API密钥未配置，请在getOpenAIApiKey()方法中配置")
        return null
    }
    
    /**
     * 获取Anthropic API密钥
     */
    private fun getAnthropicApiKey(): String? {
        // TODO: 配置Anthropic API密钥
        // return System.getenv("ANTHROPIC_API_KEY")
        Log.w("ApiConfigurationInitializer", "Anthropic API密钥未配置，请在getAnthropicApiKey()方法中配置")
        return null
    }
    
    /**
     * 获取Google API密钥
     */
    private fun getGoogleApiKey(): String? {
        // TODO: 配置Google API密钥
        // return System.getenv("GOOGLE_API_KEY")
        Log.w("ApiConfigurationInitializer", "Google API密钥未配置，请在getGoogleApiKey()方法中配置")
        return null
    }
    
    /**
     * 获取Groq API密钥
     */
    private fun getGroqApiKey(): String? {
        // TODO: 配置Groq API密钥
        // return System.getenv("GROQ_API_KEY")
        Log.w("ApiConfigurationInitializer", "Groq API密钥未配置，请在getGroqApiKey()方法中配置")
        return null
    }
    
    /**
     * 获取DeepSeek API密钥
     */
    private fun getDeepSeekApiKey(): String? {
        // TODO: 配置DeepSeek API密钥
        // 推荐配置方式：
        
        // 方式1：从环境变量读取（推荐用于开发环境）
        // return System.getenv("DEEPSEEK_API_KEY")
        
        // 方式2：从local.properties读取（推荐用于开发环境）
        // 在local.properties中添加: deepseek_api_key=sk-your-deepseek-api-key
        // return BuildConfig.DEEPSEEK_API_KEY
        
        // 方式3：硬编码（仅用于测试，生产环境禁止）
        // return "sk-your-deepseek-api-key-here" sk-e2b120a8967d46239add3fc49aa3d9f6
        return "sk-e2b120a8967d46239add3fc49aa3d9f6"
        
//        Log.w("ApiConfigurationInitializer", "DeepSeek API密钥未配置，请在getDeepSeekApiKey()方法中配置")
//        return null
    }
    
    /**
     * 检查配置状态
     */
    suspend fun checkConfigurationStatus(): ConfigurationStatus {
        val platforms = settingRepository.fetchPlatforms()
        
        val configuredProviders = platforms.filter { 
            it.enabled && !it.token.isNullOrEmpty() 
        }.map { it.name }
        
        val unconfiguredProviders = platforms.filter { 
            !it.enabled || it.token.isNullOrEmpty() 
        }.map { it.name }
        
        return ConfigurationStatus(
            configuredProviders = configuredProviders,
            unconfiguredProviders = unconfiguredProviders,
            totalProviders = platforms.size
        )
    }
    
    /**
     * 手动设置API密钥（用于运行时配置）
     */
    suspend fun setApiKey(apiType: ApiType, apiKey: String) {
        val platforms = settingRepository.fetchPlatforms().toMutableList()
        val index = platforms.indexOfFirst { it.name == apiType }
        
        if (index != -1) {
            val updatedPlatform = platforms[index].copy(
                token = apiKey,
                enabled = apiKey.isNotEmpty()
            )
            platforms[index] = updatedPlatform
            settingRepository.updatePlatforms(platforms)
            
            Log.d("ApiConfigurationInitializer", "${apiType.name} API密钥已更新")
        }
    }
}

/**
 * 配置状态数据类
 */
data class ConfigurationStatus(
    val configuredProviders: List<ApiType>,
    val unconfiguredProviders: List<ApiType>,
    val totalProviders: Int
) {
    val isFullyConfigured: Boolean
        get() = unconfiguredProviders.isEmpty()
    
    val configurationPercentage: Float
        get() = if (totalProviders == 0) 0f else configuredProviders.size.toFloat() / totalProviders
} 