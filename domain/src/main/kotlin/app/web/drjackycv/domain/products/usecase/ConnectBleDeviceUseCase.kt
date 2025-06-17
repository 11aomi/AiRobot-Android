package app.web.drjackycv.domain.products.usecase

import app.web.drjackycv.domain.base.ConnectionState
import app.web.drjackycv.domain.products.entity.BleDevice
import app.web.drjackycv.domain.products.repository.BleRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConnectBleDeviceUseCase @Inject constructor(
    private val repository: BleRepository
) {
    operator fun invoke(device: BleDevice): Flow<ConnectionState> = 
        repository.connectToDevice(device)
} 