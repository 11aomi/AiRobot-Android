package app.web.drjackycv.data.cast

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.webkit.MimeTypeMap
import dagger.hilt.android.qualifiers.ApplicationContext
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 本地媒体HTTP服务器
 * 用于将本地文件通过HTTP提供给DLNA设备访问
 */
@Singleton
class MediaServerService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val SERVER_PORT = 8080
        private const val MEDIA_PATH_PREFIX = "/media/"
    }
    
    private var httpServer: MediaHttpServer? = null
    private val mediaRegistry = ConcurrentHashMap<String, Uri>()
    
    /**
     * 启动HTTP服务器
     */
    suspend fun startServer(): Boolean = withContext(Dispatchers.IO) {
        try {
            if (httpServer?.isAlive == true) {
                Timber.d("HTTP server already running")
                return@withContext true
            }
            
            httpServer = MediaHttpServer(SERVER_PORT)
            httpServer?.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
            
            Timber.d("✓ HTTP server started on port $SERVER_PORT")
            Timber.d("Server URL: http://${getLocalIpAddress()}:$SERVER_PORT")
            true
        } catch (e: IOException) {
            Timber.e(e, "Failed to start HTTP server")
            false
        }
    }
    
    /**
     * 停止HTTP服务器
     */
    suspend fun stopServer() = withContext(Dispatchers.IO) {
        try {
            httpServer?.stop()
            httpServer = null
            mediaRegistry.clear()
            Timber.d("HTTP server stopped")
        } catch (e: Exception) {
            Timber.e(e, "Error stopping HTTP server")
        }
    }
    
    /**
     * 注册本地媒体文件，返回HTTP URL
     * @param contentUri 本地内容URI (content:// or file://)
     * @return HTTP URL 供DLNA设备访问
     */
    suspend fun registerMedia(contentUri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            // 确保服务器已启动
            if (httpServer?.isAlive != true) {
                if (!startServer()) {
                    Timber.e("Failed to start server for media registration")
                    return@withContext null
                }
            }
            
            // 生成唯一的媒体ID
            val mediaId = UUID.randomUUID().toString()
            
            // 注册URI
            mediaRegistry[mediaId] = contentUri
            
            // 构建HTTP URL
            val localIp = getLocalIpAddress()
            if (localIp.isNullOrEmpty()) {
                Timber.e("Failed to get local IP address")
                return@withContext null
            }
            
            val httpUrl = "http://$localIp:$SERVER_PORT$MEDIA_PATH_PREFIX$mediaId"
            
            Timber.d("========== Media Registration ==========")
            Timber.d("Content URI: $contentUri")
            Timber.d("Generated HTTP URL: $httpUrl")
            Timber.d("Local IP: $localIp")
            Timber.d("Media ID: $mediaId")
            Timber.d("========================================")
            return@withContext httpUrl
        } catch (e: Exception) {
            Timber.e(e, "Failed to register media")
            return@withContext null
        }
    }
    
    /**
     * 注销媒体文件
     */
    fun unregisterMedia(mediaId: String) {
        mediaRegistry.remove(mediaId)
        Timber.d("Unregistered media: $mediaId")
    }
    
    /**
     * 清空所有注册的媒体
     */
    fun clearAllMedia() {
        mediaRegistry.clear()
        Timber.d("Cleared all registered media")
    }
    
    /**
     * 获取本地WiFi IP地址
     */
    private fun getLocalIpAddress(): String? {
        try {
            val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val wifiInfo = wifiManager?.connectionInfo
            val ipInt = wifiInfo?.ipAddress ?: return null
            
            return String.format(
                "%d.%d.%d.%d",
                ipInt and 0xff,
                ipInt shr 8 and 0xff,
                ipInt shr 16 and 0xff,
                ipInt shr 24 and 0xff
            )
        } catch (e: Exception) {
            Timber.e(e, "Failed to get local IP address")
            return null
        }
    }
    
    /**
     * 获取MIME类型
     */
    private fun getMimeType(uri: Uri): String {
        // 先尝试从ContentResolver获取
        try {
            val type = context.contentResolver.getType(uri)
            if (!type.isNullOrEmpty()) {
                return type
            }
        } catch (e: Exception) {
            Timber.w(e, "Failed to get MIME type from ContentResolver")
        }
        
        // 从文件扩展名推断
        val extension = MimeTypeMap.getFileExtensionFromUrl(uri.toString())
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) 
            ?: "application/octet-stream"
    }
    
    /**
     * HTTP服务器实现
     */
    private inner class MediaHttpServer(port: Int) : NanoHTTPD(port) {
        
        override fun serve(session: IHTTPSession): Response {
            val uri = session.uri
            
            Timber.d("========== HTTP Server Request ==========")
            Timber.d("Method: ${session.method}")
            Timber.d("URI: $uri")
            Timber.d("Remote IP: ${session.remoteIpAddress}")
            Timber.d("Headers: ${session.headers}")
            Timber.d("=========================================")
            
            // 检查是否是媒体请求
            if (!uri.startsWith(MEDIA_PATH_PREFIX)) {
                Timber.w("Invalid request path: $uri")
                return newFixedLengthResponse(
                    Response.Status.NOT_FOUND,
                    "text/plain",
                    "Not found"
                )
            }
            
            // 提取媒体ID
            val mediaId = uri.removePrefix(MEDIA_PATH_PREFIX)
            val contentUri = mediaRegistry[mediaId]
            
            if (contentUri == null) {
                Timber.w("Media not found: $mediaId")
                return newFixedLengthResponse(
                    Response.Status.NOT_FOUND,
                    "text/plain",
                    "Media not found"
                )
            }
            
            return try {
                serveMedia(contentUri, session)
            } catch (e: Exception) {
                Timber.e(e, "Error serving media: $contentUri")
                newFixedLengthResponse(
                    Response.Status.INTERNAL_ERROR,
                    "text/plain",
                    "Internal server error: ${e.message}"
                )
            }
        }
        
        /**
         * 提供媒体文件
         */
        private fun serveMedia(contentUri: Uri, session: IHTTPSession): Response {
            val inputStream: InputStream
            val mimeType: String
            val fileSize: Long
            
            try {
                // 打开输入流
                inputStream = context.contentResolver.openInputStream(contentUri)
                    ?: throw IOException("Failed to open input stream for $contentUri")
                
                // 获取MIME类型
                mimeType = getMimeType(contentUri)
                
                // 获取文件大小
                fileSize = try {
                    context.contentResolver.openAssetFileDescriptor(contentUri, "r")?.use {
                        it.length
                    } ?: -1L
                } catch (e: Exception) {
                    -1L
                }
                
                Timber.d("Serving media: $contentUri")
                Timber.d("MIME type: $mimeType, Size: $fileSize bytes")
                
                // 处理Range请求（视频播放需要）
                val rangeHeader = session.headers["range"]
                
                return if (rangeHeader != null && fileSize > 0) {
                    // 支持分段下载（视频播放常用）
                    serveRangeRequest(inputStream, fileSize, mimeType, rangeHeader)
                } else {
                    // 完整文件传输
                    if (fileSize > 0) {
                        newFixedLengthResponse(
                            Response.Status.OK,
                            mimeType,
                            inputStream,
                            fileSize
                        )
                    } else {
                        newChunkedResponse(
                            Response.Status.OK,
                            mimeType,
                            inputStream
                        )
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to serve media: $contentUri")
                return newFixedLengthResponse(
                    Response.Status.INTERNAL_ERROR,
                    "text/plain",
                    "Failed to serve media: ${e.message}"
                )
            }
        }
        
        /**
         * 处理Range请求（支持视频seek）
         */
        private fun serveRangeRequest(
            inputStream: InputStream,
            fileSize: Long,
            mimeType: String,
            rangeHeader: String
        ): Response {
            try {
                // 解析Range头: "bytes=start-end"
                val rangeValue = rangeHeader.removePrefix("bytes=")
                val parts = rangeValue.split("-")
                val start = parts[0].toLongOrNull() ?: 0L
                val end = if (parts.size > 1 && parts[1].isNotEmpty()) {
                    parts[1].toLongOrNull() ?: (fileSize - 1)
                } else {
                    fileSize - 1
                }
                
                val contentLength = end - start + 1
                
                Timber.d("Range request: bytes=$start-$end/$fileSize (length=$contentLength)")
                
                // 跳过前面的字节
                inputStream.skip(start)
                
                val response = newFixedLengthResponse(
                    Response.Status.PARTIAL_CONTENT,
                    mimeType,
                    inputStream,
                    contentLength
                )
                
                response.addHeader("Content-Range", "bytes $start-$end/$fileSize")
                response.addHeader("Accept-Ranges", "bytes")
                response.addHeader("Content-Length", contentLength.toString())
                
                return response
            } catch (e: Exception) {
                Timber.e(e, "Failed to handle range request")
                // 降级为完整传输
                return newFixedLengthResponse(
                    Response.Status.OK,
                    mimeType,
                    inputStream,
                    fileSize
                )
            }
        }
    }
}

