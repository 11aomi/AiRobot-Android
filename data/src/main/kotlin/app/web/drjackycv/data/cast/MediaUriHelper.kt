package app.web.drjackycv.data.cast

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 媒体URI处理工具类
 * 用于判断URI类型、转换本地URI为HTTP URL等
 */
@Singleton
class MediaUriHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaServerService: MediaServerService
) {
    
    /**
     * URI类型
     */
    enum class UriType {
        HTTP,       // 网络URL (http:// 或 https://)
        CONTENT,    // 内容URI (content://)
        FILE,       // 文件URI (file://)
        UNKNOWN     // 未知类型
    }
    
    /**
     * 判断URI类型
     */
    fun getUriType(uriString: String): UriType {
        return when {
            uriString.startsWith("http://", ignoreCase = true) ||
            uriString.startsWith("https://", ignoreCase = true) -> UriType.HTTP
            uriString.startsWith("content://", ignoreCase = true) -> UriType.CONTENT
            uriString.startsWith("file://", ignoreCase = true) -> UriType.FILE
            else -> UriType.UNKNOWN
        }
    }
    
    /**
     * 判断是否为本地URI（需要通过HTTP服务器提供）
     */
    fun isLocalUri(uriString: String): Boolean {
        val type = getUriType(uriString)
        return type == UriType.CONTENT || type == UriType.FILE
    }
    
    /**
     * 将URI转换为DLNA可访问的URL
     * - 如果是HTTP URL，直接返回
     * - 如果是本地URI，通过MediaServerService注册并返回HTTP URL
     */
    suspend fun convertToDlnaAccessibleUrl(uriString: String): String? {
        try {
            val type = getUriType(uriString)
            
            Timber.d("Converting URI to DLNA accessible URL: $uriString (type: $type)")
            
            return when (type) {
                UriType.HTTP -> {
                    // 已经是HTTP URL，直接使用
                    Timber.d("URI is already HTTP, using directly")
                    uriString
                }
                UriType.CONTENT, UriType.FILE -> {
                    // 本地URI，需要通过HTTP服务器提供
                    Timber.d("Local URI detected, registering with HTTP server")
                    val uri = Uri.parse(uriString)
                    val httpUrl = mediaServerService.registerMedia(uri)
                    
                    if (httpUrl != null) {
                        Timber.d("✓ Converted local URI to HTTP: $httpUrl")
                    } else {
                        Timber.e("✗ Failed to convert local URI to HTTP")
                    }
                    
                    httpUrl
                }
                UriType.UNKNOWN -> {
                    Timber.w("Unknown URI type: $uriString")
                    // 尝试作为本地URI处理
                    try {
                        val uri = Uri.parse(uriString)
                        mediaServerService.registerMedia(uri)
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to parse unknown URI")
                        null
                    }
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Error converting URI to DLNA accessible URL")
            return null
        }
    }
    
    /**
     * 获取URI的MIME类型
     */
    fun getMimeType(uri: Uri): String? {
        try {
            // 先尝试从ContentResolver获取
            val type = context.contentResolver.getType(uri)
            if (!type.isNullOrEmpty()) {
                return type
            }
            
            // 从文件扩展名推断
            val extension = MimeTypeMap.getFileExtensionFromUrl(uri.toString())
            return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        } catch (e: Exception) {
            Timber.e(e, "Failed to get MIME type")
            return null
        }
    }
    
    /**
     * 判断是否为图片类型
     */
    fun isImageUri(uri: Uri): Boolean {
        val mimeType = getMimeType(uri)
        return mimeType?.startsWith("image/") == true
    }
    
    /**
     * 判断是否为视频类型
     */
    fun isVideoUri(uri: Uri): Boolean {
        val mimeType = getMimeType(uri)
        return mimeType?.startsWith("video/") == true
    }
    
    /**
     * 获取文件名（如果可用）
     */
    fun getFileName(uri: Uri): String? {
        try {
            // 尝试从ContentResolver查询
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val displayNameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (displayNameIndex != -1) {
                        return cursor.getString(displayNameIndex)
                    }
                }
            }
            
            // 降级：从URI路径提取
            return uri.lastPathSegment
        } catch (e: Exception) {
            Timber.e(e, "Failed to get file name")
            return null
        }
    }
    
    /**
     * 获取文件大小（如果可用）
     */
    fun getFileSize(uri: Uri): Long? {
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (sizeIndex != -1) {
                        return cursor.getLong(sizeIndex)
                    }
                }
            }
            
            // 尝试通过AssetFileDescriptor获取
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use {
                return it.length
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to get file size")
        }
        return null
    }
    
    /**
     * 验证URI是否可访问
     */
    fun validateUri(uri: Uri): Boolean {
        try {
            context.contentResolver.openInputStream(uri)?.use {
                return true
            }
            return false
        } catch (e: Exception) {
            Timber.e(e, "URI validation failed: $uri")
            return false
        }
    }
    
    /**
     * 格式化文件大小为人类可读格式
     */
    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
            else -> "${bytes / (1024 * 1024 * 1024)} GB"
        }
    }
}

