package app.web.drjackycv.domain.chat.entity

/**
 * 表示一个聊天室
 */
data class ChatRoom(
    val id: Int = 0,
    val title: String,
    val enabledPlatforms: List<ApiType>,
    val createdAt: Long = System.currentTimeMillis() / 1000
) {
    /**
     * 获取可用平台的显示文本
     */
    fun getEnabledPlatformsText(): String {
        return enabledPlatforms.joinToString(", ") { it.name }
    }

    /**
     * 检查指定平台是否启用
     */
    fun isPlatformEnabled(apiType: ApiType): Boolean {
        return enabledPlatforms.contains(apiType)
    }
}