package app.web.drjackycv.domain.cast.entity

/**
 * 投屏内容实体
 */
sealed class CastContent {
    /**
     * 图片内容
     * @property imageUrl 图片URL或本地路径
     * @property title 标题
     */
    data class Image(
        val imageUrl: String,
        val title: String = "Image"
    ) : CastContent()
    
    /**
     * 视频内容
     * @property videoUrl 视频URL或本地路径
     * @property title 标题
     */
    data class Video(
        val videoUrl: String,
        val title: String = "Video"
    ) : CastContent()
    
    /**
     * 自定义Compose UI内容
     * @property contentId 内容标识符
     * @property title 标题
     */
    data class CustomUI(
        val contentId: String,
        val title: String = "Custom Content"
    ) : CastContent()
}

