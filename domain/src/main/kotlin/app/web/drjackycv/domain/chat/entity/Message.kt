package app.web.drjackycv.domain.chat.entity

/**
 * 表示聊天中的一条消息
 */
data class Message(
    val id: Int = 0,
    val chatId: Int,
    val content: String,
    val imageData: String? = null,
    val linkedMessageId: Int = 0,
    val platformType: ApiType?,
    val createdAt: Long = System.currentTimeMillis() / 1000
) {
    /**
     * 判断是否是用户消息
     */
    val isUserMessage: Boolean
        get() = platformType == null

    /**
     * 获取消息的简短预览
     */
    fun getPreview(maxLength: Int = 50): String {
        return if (content.length <= maxLength) content
        else "${content.take(maxLength)}..."
    }
}