package app.web.drjackycv.domain.cast.usecase

import app.web.drjackycv.domain.cast.entity.DisplayDevice
import app.web.drjackycv.domain.cast.repository.CastRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * 扫描外部显示设备用例
 */
class ScanDisplayDevicesUseCase @Inject constructor(
    private val castRepository: CastRepository
) {
    
    /**
     * 执行设备扫描
     * @return 设备列表的Flow
     */
    operator fun invoke(): Flow<List<DisplayDevice>> {
        return castRepository.scanDevices()
    }
    
    /**
     * 停止设备扫描
     */
    fun stopScanning() {
        castRepository.stopScanning()
    }
}

