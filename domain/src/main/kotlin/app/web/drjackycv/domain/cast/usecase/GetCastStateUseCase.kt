package app.web.drjackycv.domain.cast.usecase

import app.web.drjackycv.domain.cast.entity.CastState
import app.web.drjackycv.domain.cast.repository.CastRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * 获取投屏状态用例
 */
class GetCastStateUseCase @Inject constructor(
    private val castRepository: CastRepository
) {
    
    /**
     * 获取投屏状态
     * @return 投屏状态的Flow
     */
    operator fun invoke(): Flow<CastState> {
        return castRepository.getCastState()
    }
}

