package app.web.drjackycv.domain.products.usecase

import app.web.drjackycv.domain.products.entity.BleDevice
import app.web.drjackycv.domain.products.repository.BleRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScanBleDevicesUseCase @Inject constructor(
    private val repository: BleRepository
) {
    operator fun invoke(): Flow<List<BleDevice>> = repository.scanDevices()
} 