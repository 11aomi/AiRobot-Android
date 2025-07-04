package app.web.drjackycv.domain.command

/**
 * 系统控制器接口
 * 定义与Android系统交互的抽象接口
 */
interface SystemController {
    
    /**
     * 检查是否有相应的系统权限
     */
    suspend fun hasPermission(permission: String): Boolean
    
    /**
     * 请求系统权限
     */
    suspend fun requestPermission(permission: String): Boolean
}

/**
 * 音量控制器接口
 */
interface VolumeController : SystemController {
    
    /**
     * 调高音量
     * @param stream 音频流类型，默认为媒体音量
     * @param showUI 是否显示系统音量UI
     * @return 调节后的音量值 (0-100)
     */
    suspend fun volumeUp(stream: AudioStreamType = AudioStreamType.MEDIA, showUI: Boolean = true): Int
    
    /**
     * 调低音量
     * @param stream 音频流类型，默认为媒体音量
     * @param showUI 是否显示系统音量UI
     * @return 调节后的音量值 (0-100)
     */
    suspend fun volumeDown(stream: AudioStreamType = AudioStreamType.MEDIA, showUI: Boolean = true): Int
    
    /**
     * 设置音量到指定值
     * @param volume 音量值 (0-100)
     * @param stream 音频流类型
     * @param showUI 是否显示系统音量UI
     * @return 实际设置的音量值
     */
    suspend fun setVolume(volume: Int, stream: AudioStreamType = AudioStreamType.MEDIA, showUI: Boolean = true): Int
    
    /**
     * 获取当前音量
     * @param stream 音频流类型
     * @return 当前音量值 (0-100)
     */
    suspend fun getCurrentVolume(stream: AudioStreamType = AudioStreamType.MEDIA): Int
    
    /**
     * 获取最大音量值
     * @param stream 音频流类型
     * @return 最大音量值
     */
    suspend fun getMaxVolume(stream: AudioStreamType = AudioStreamType.MEDIA): Int
    
    /**
     * 静音/取消静音
     * @param stream 音频流类型
     * @param mute 是否静音
     */
    suspend fun setMute(stream: AudioStreamType = AudioStreamType.MEDIA, mute: Boolean)
    
    /**
     * 检查是否已静音
     * @param stream 音频流类型
     * @return 是否已静音
     */
    suspend fun isMuted(stream: AudioStreamType = AudioStreamType.MEDIA): Boolean
}

/**
 * 音频流类型枚举
 */
enum class AudioStreamType(val value: Int, val description: String) {
    VOICE_CALL(0, "通话音量"),
    SYSTEM(1, "系统音量"),
    RING(2, "铃声音量"),
    MEDIA(3, "媒体音量"),
    ALARM(4, "闹钟音量"),
    NOTIFICATION(5, "通知音量"),
    DTMF(8, "按键音量"),
    ACCESSIBILITY(10, "无障碍音量")
}

/**
 * 音量控制结果
 */
data class VolumeResult(
    val success: Boolean,
    val currentVolume: Int,
    val maxVolume: Int,
    val stream: AudioStreamType,
    val errorMessage: String? = null
) 