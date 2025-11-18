package app.web.drjackycv.domain.cast.usecase

import app.web.drjackycv.domain.cast.repository.CastRepository
import javax.inject.Inject

/**
 * 断开投屏连接用例
 */
class DisconnectCastUseCase @Inject constructor(
    private val castRepository: CastRepository
) {
    
    /**
     * 断开当前投屏连接
     * @return 操作结果
     */
    suspend operator fun invoke(): Result<Unit> {
        return castRepository.disconnect()
    }
}

