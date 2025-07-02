package app.web.drjackycv.domain.usecase.volume

import app.web.drjackycv.domain.command.VolumeController
import app.web.drjackycv.domain.command.VolumeResult
import app.web.drjackycv.domain.command.AudioStreamType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 音量调高用例
 */
@Singleton
class VolumeUpUseCase @Inject constructor(
    private val volumeController: VolumeController
) {
    suspend operator fun invoke(
        stream: AudioStreamType = AudioStreamType.MEDIA,
        showUI: Boolean = true
    ): VolumeResult {
        return try {
            val newVolume = volumeController.volumeUp(stream, showUI)
            val maxVolume = volumeController.getMaxVolume(stream)
            VolumeResult(
                success = true,
                currentVolume = newVolume,
                maxVolume = maxVolume,
                stream = stream
            )
        } catch (e: Exception) {
            VolumeResult(
                success = false,
                currentVolume = 0,
                maxVolume = 0,
                stream = stream,
                errorMessage = e.message
            )
        }
    }
}

/**
 * 音量调低用例
 */
@Singleton
class VolumeDownUseCase @Inject constructor(
    private val volumeController: VolumeController
) {
    suspend operator fun invoke(
        stream: AudioStreamType = AudioStreamType.MEDIA,
        showUI: Boolean = true
    ): VolumeResult {
        return try {
            val newVolume = volumeController.volumeDown(stream, showUI)
            val maxVolume = volumeController.getMaxVolume(stream)
            VolumeResult(
                success = true,
                currentVolume = newVolume,
                maxVolume = maxVolume,
                stream = stream
            )
        } catch (e: Exception) {
            VolumeResult(
                success = false,
                currentVolume = 0,
                maxVolume = 0,
                stream = stream,
                errorMessage = e.message
            )
        }
    }
}

/**
 * 设置音量用例
 */
@Singleton
class SetVolumeUseCase @Inject constructor(
    private val volumeController: VolumeController
) {
    suspend operator fun invoke(
        volume: Int,
        stream: AudioStreamType = AudioStreamType.MEDIA,
        showUI: Boolean = true
    ): VolumeResult {
        return try {
            val actualVolume = volumeController.setVolume(volume, stream, showUI)
            val maxVolume = volumeController.getMaxVolume(stream)
            VolumeResult(
                success = true,
                currentVolume = actualVolume,
                maxVolume = maxVolume,
                stream = stream
            )
        } catch (e: Exception) {
            VolumeResult(
                success = false,
                currentVolume = 0,
                maxVolume = 0,
                stream = stream,
                errorMessage = e.message
            )
        }
    }
}

/**
 * 获取当前音量用例
 */
@Singleton
class GetVolumeUseCase @Inject constructor(
    private val volumeController: VolumeController
) {
    suspend operator fun invoke(
        stream: AudioStreamType = AudioStreamType.MEDIA
    ): VolumeResult {
        return try {
            val currentVolume = volumeController.getCurrentVolume(stream)
            val maxVolume = volumeController.getMaxVolume(stream)
            VolumeResult(
                success = true,
                currentVolume = currentVolume,
                maxVolume = maxVolume,
                stream = stream
            )
        } catch (e: Exception) {
            VolumeResult(
                success = false,
                currentVolume = 0,
                maxVolume = 0,
                stream = stream,
                errorMessage = e.message
            )
        }
    }
}

/**
 * 静音/取消静音用例
 */
@Singleton
class MuteToggleUseCase @Inject constructor(
    private val volumeController: VolumeController
) {
    suspend operator fun invoke(
        mute: Boolean? = null, // null表示切换当前状态
        stream: AudioStreamType = AudioStreamType.MEDIA
    ): VolumeResult {
        return try {
            val shouldMute = mute ?: !volumeController.isMuted(stream)
            volumeController.setMute(stream, shouldMute)
            
            val currentVolume = volumeController.getCurrentVolume(stream)
            val maxVolume = volumeController.getMaxVolume(stream)
            
            VolumeResult(
                success = true,
                currentVolume = currentVolume,
                maxVolume = maxVolume,
                stream = stream
            )
        } catch (e: Exception) {
            VolumeResult(
                success = false,
                currentVolume = 0,
                maxVolume = 0,
                stream = stream,
                errorMessage = e.message
            )
        }
    }
} 