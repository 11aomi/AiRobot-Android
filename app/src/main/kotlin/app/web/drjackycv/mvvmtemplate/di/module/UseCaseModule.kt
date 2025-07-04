package app.web.drjackycv.mvvmtemplate.di.module

import app.web.drjackycv.domain.products.repository.BleRepository
import app.web.drjackycv.domain.products.repository.ProductsListRepository
import app.web.drjackycv.domain.products.usecase.ConnectBleDeviceUseCase
import app.web.drjackycv.domain.products.usecase.GetBeerByCoroutineUseCase
import app.web.drjackycv.domain.products.usecase.GetBeerUseCase
import app.web.drjackycv.domain.products.usecase.GetBeersListByCoroutineUseCase
import app.web.drjackycv.domain.products.usecase.GetBeersListUseCase
import app.web.drjackycv.domain.products.usecase.ReceiveBleDataUseCase
import app.web.drjackycv.domain.products.usecase.ScanBleDevicesUseCase
import app.web.drjackycv.domain.products.usecase.SendBleDataUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.scopes.ViewModelScoped
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
class UseCaseModule {

    @Provides
    @Singleton
    fun scanBleDevicesUseCase(
        bleRepository: BleRepository
    ): ScanBleDevicesUseCase = ScanBleDevicesUseCase(bleRepository)

    @Provides
    @Singleton
    fun connectBleDeviceUseCase(
        bleRepository: BleRepository
    ): ConnectBleDeviceUseCase = ConnectBleDeviceUseCase(bleRepository)

    @Provides
    @Singleton
    fun sendBleDataUseCase(
        bleRepository: BleRepository
    ): SendBleDataUseCase = SendBleDataUseCase(bleRepository)

    @Provides
    @Singleton
    fun receiveBleDataUseCase(
        bleRepository: BleRepository
    ): ReceiveBleDataUseCase = ReceiveBleDataUseCase(bleRepository)
}

@Module
@InstallIn(ViewModelComponent::class)
class ViewModelUseCaseModule {

    @Provides
    @ViewModelScoped
    fun getBeersListByCoroutineUseCase(
        productsListRepository: ProductsListRepository,
    ): GetBeersListByCoroutineUseCase =
        GetBeersListByCoroutineUseCase(productsListRepository::getBeersListByCoroutine)

    @Provides
    @ViewModelScoped
    fun getBeerByCoroutineUseCase(
        productsListRepository: ProductsListRepository,
    ): GetBeerByCoroutineUseCase =
        GetBeerByCoroutineUseCase(productsListRepository::getBeerByCoroutine)

    @Provides
    @ViewModelScoped
    fun getBeersListUseCase(
        productsListRepository: ProductsListRepository,
    ): GetBeersListUseCase =
        GetBeersListUseCase(productsListRepository::getBeersList)

    @Provides
    @ViewModelScoped
    fun getBeerUseCase(
        productsListRepository: ProductsListRepository,
    ): GetBeerUseCase =
        GetBeerUseCase(productsListRepository::getBeer)
}