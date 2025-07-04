package app.web.drjackycv.presentation.controller

import android.content.Context
import android.media.AudioManager
import app.web.drjackycv.domain.command.VolumeController
import app.web.drjackycv.domain.command.AudioStreamType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Android 音量控制器实现
 */
@Singleton
class AndroidVolumeController @Inject constructor(
    @ApplicationContext private val context: Context
) : VolumeController {
    
    private val audioManager: AudioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    
    override suspend fun hasPermission(permission: String): Boolean {
        // 音量控制通常不需要特殊权限
        return true
    }
    
    override suspend fun requestPermission(permission: String): Boolean {
        // 音量控制通常不需要特殊权限
        return true
    }
    
    override suspend fun volumeUp(stream: AudioStreamType, showUI: Boolean): Int = withContext(Dispatchers.Main) {
        try {
            val flags = if (showUI) AudioManager.FLAG_SHOW_UI else 0
            audioManager.adjustStreamVolume(
                stream.toAndroidStreamType(),
                AudioManager.ADJUST_RAISE,
                flags
            )
            val currentVolume = audioManager.getStreamVolume(stream.toAndroidStreamType())
            val maxVolume = audioManager.getStreamMaxVolume(stream.toAndroidStreamType())
            val percentage = (currentVolume * 100) / maxVolume
            
            Timber.d("音量调高: ${stream.description} = $percentage% ($currentVolume/$maxVolume)")
            percentage
        } catch (e: Exception) {
            Timber.e(e, "调高音量失败: ${stream.description}")
            throw e
        }
    }
    
    override suspend fun volumeDown(stream: AudioStreamType, showUI: Boolean): Int = withContext(Dispatchers.Main) {
        try {
            val flags = if (showUI) AudioManager.FLAG_SHOW_UI else 0
            audioManager.adjustStreamVolume(
                stream.toAndroidStreamType(),
                AudioManager.ADJUST_LOWER,
                flags
            )
            val currentVolume = audioManager.getStreamVolume(stream.toAndroidStreamType())
            val maxVolume = audioManager.getStreamMaxVolume(stream.toAndroidStreamType())
            val percentage = (currentVolume * 100) / maxVolume
            
            Timber.d("音量调低: ${stream.description} = $percentage% ($currentVolume/$maxVolume)")
            percentage
        } catch (e: Exception) {
            Timber.e(e, "调低音量失败: ${stream.description}")
            throw e
        }
    }
    
    override suspend fun setVolume(volume: Int, stream: AudioStreamType, showUI: Boolean): Int = withContext(Dispatchers.Main) {
        try {
            val clampedVolume = volume.coerceIn(0, 100)
            val maxVolume = audioManager.getStreamMaxVolume(stream.toAndroidStreamType())
            val targetVolume = (clampedVolume * maxVolume) / 100
            val flags = if (showUI) AudioManager.FLAG_SHOW_UI else 0
            
            audioManager.setStreamVolume(stream.toAndroidStreamType(), targetVolume, flags)
            
            val actualVolume = audioManager.getStreamVolume(stream.toAndroidStreamType())
            val actualPercentage = (actualVolume * 100) / maxVolume
            
            Timber.d("设置音量: ${stream.description} = $actualPercentage% ($actualVolume/$maxVolume)")
            actualPercentage
        } catch (e: Exception) {
            Timber.e(e, "设置音量失败: ${stream.description}")
            throw e
        }
    }
    
    override suspend fun getCurrentVolume(stream: AudioStreamType): Int = withContext(Dispatchers.IO) {
        try {
            val currentVolume = audioManager.getStreamVolume(stream.toAndroidStreamType())
            val maxVolume = audioManager.getStreamMaxVolume(stream.toAndroidStreamType())
            val percentage = (currentVolume * 100) / maxVolume
            
            Timber.d("当前音量: ${stream.description} = $percentage% ($currentVolume/$maxVolume)")
            percentage
        } catch (e: Exception) {
            Timber.e(e, "获取音量失败: ${stream.description}")
            throw e
        }
    }
    
    override suspend fun getMaxVolume(stream: AudioStreamType): Int = withContext(Dispatchers.IO) {
        try {
            val maxVolume = audioManager.getStreamMaxVolume(stream.toAndroidStreamType())
            Timber.d("最大音量: ${stream.description} = $maxVolume")
            100 // 我们统一返回百分比，所以最大值总是100
        } catch (e: Exception) {
            Timber.e(e, "获取最大音量失败: ${stream.description}")
            throw e
        }
    }
    
    override suspend fun setMute(stream: AudioStreamType, mute: Boolean) = withContext(Dispatchers.Main) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                val direction = if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
                audioManager.adjustStreamVolume(stream.toAndroidStreamType(), direction, 0)
            } else {
                // 在旧版本Android上，通过设置音量为0来模拟静音
                if (mute) {
                    audioManager.setStreamVolume(stream.toAndroidStreamType(), 0, 0)
                } else {
                    // 恢复到50%音量（因为我们不知道之前的音量）
                    val maxVolume = audioManager.getStreamMaxVolume(stream.toAndroidStreamType())
                    audioManager.setStreamVolume(stream.toAndroidStreamType(), maxVolume / 2, 0)
                }
            }
            Timber.d("设置静音状态: ${stream.description} = $mute")
        } catch (e: Exception) {
            Timber.e(e, "设置静音状态失败: ${stream.description}")
            throw e
        }
    }
    
    override suspend fun isMuted(stream: AudioStreamType): Boolean = withContext(Dispatchers.IO) {
        try {
            val isMuted = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                audioManager.isStreamMute(stream.toAndroidStreamType())
            } else {
                // 在旧版本Android上，检查音量是否为0
                audioManager.getStreamVolume(stream.toAndroidStreamType()) == 0
            }
            Timber.d("静音状态: ${stream.description} = $isMuted")
            isMuted
        } catch (e: Exception) {
            Timber.e(e, "检查静音状态失败: ${stream.description}")
            throw e
        }
    }
    
    /**
     * 将我们的音频流类型转换为Android的音频流类型
     */
    private fun AudioStreamType.toAndroidStreamType(): Int {
        return when (this) {
            AudioStreamType.VOICE_CALL -> AudioManager.STREAM_VOICE_CALL
            AudioStreamType.SYSTEM -> AudioManager.STREAM_SYSTEM
            AudioStreamType.RING -> AudioManager.STREAM_RING
            AudioStreamType.MEDIA -> AudioManager.STREAM_MUSIC
            AudioStreamType.ALARM -> AudioManager.STREAM_ALARM
            AudioStreamType.NOTIFICATION -> AudioManager.STREAM_NOTIFICATION
            AudioStreamType.DTMF -> AudioManager.STREAM_DTMF
            AudioStreamType.ACCESSIBILITY -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                AudioManager.STREAM_ACCESSIBILITY
            } else {
                AudioManager.STREAM_MUSIC // 降级到媒体音量
            }
        }
    }
} 