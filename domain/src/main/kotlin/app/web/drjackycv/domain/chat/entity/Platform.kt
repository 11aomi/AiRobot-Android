package app.web.drjackycv.domain.chat.entity

/**
 * 平台配置实体类
 *
 * 包含AI平台的所有设置信息
 */
data class Platform(
    val name: ApiType,
    val selected: Boolean = false,
    val enabled: Boolean = false,
    val apiUrl: String,
    val token: String? = null,
    val model: String? = null,
    val temperature: Float? = null,
    val topP: Float? = null,
    val systemPrompt: String? = null
)