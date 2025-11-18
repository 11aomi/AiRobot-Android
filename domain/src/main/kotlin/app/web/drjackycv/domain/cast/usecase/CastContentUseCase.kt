package app.web.drjackycv.domain.cast.usecase

import app.web.drjackycv.domain.cast.entity.CastContent
import app.web.drjackycv.domain.cast.entity.DisplayDevice
import app.web.drjackycv.domain.cast.repository.CastRepository
import javax.inject.Inject

/**
 * 投屏内容用例
 */
class CastContentUseCase @Inject constructor(
    private val castRepository: CastRepository
) {
    
    /**
     * 执行投屏操作
     * @param device 目标设备
     * @param content 投屏内容
     * @return 操作结果
     */
    suspend operator fun invoke(device: DisplayDevice, content: CastContent): Result<Unit> {
        return castRepository.castContent(device, content)
    }
}

