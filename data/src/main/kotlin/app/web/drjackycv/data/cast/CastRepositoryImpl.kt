package app.web.drjackycv.data.cast

import app.web.drjackycv.domain.cast.entity.CastContent
import app.web.drjackycv.domain.cast.entity.CastState
import app.web.drjackycv.domain.cast.entity.DisplayDevice
import app.web.drjackycv.domain.cast.repository.CastRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 投屏仓库实现
 */
@Singleton
class CastRepositoryImpl @Inject constructor(
    private val miracastService: MiracastService
) : CastRepository {
    
    override fun scanDevices(): Flow<List<DisplayDevice>> {
        // 使用新的扫描所有设备方法（DisplayManager + WiFi P2P）
        return miracastService.scanAllDevices()
    }
    
    override fun getCastState(): Flow<CastState> {
        return miracastService.castState
    }
    
    override suspend fun castContent(device: DisplayDevice, content: CastContent): Result<Unit> {
        return miracastService.castContent(device, content)
    }
    
    override suspend fun disconnect(): Result<Unit> {
        return miracastService.disconnect()
    }
    
    override fun stopScanning() {
        // 停止扫描会在 Flow 取消时自动处理
    }
}

