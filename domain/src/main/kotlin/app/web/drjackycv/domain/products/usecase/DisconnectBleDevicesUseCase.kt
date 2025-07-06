package app.web.drjackycv.domain.products.usecase

import app.web.drjackycv.domain.products.repository.BleRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 断开所有蓝牙设备连接的用例
 */
@Singleton
class DisconnectBleDevicesUseCase @Inject constructor(
    private val repository: BleRepository
) {
    suspend operator fun invoke() {
        repository.disconnectAll()
    }
} 