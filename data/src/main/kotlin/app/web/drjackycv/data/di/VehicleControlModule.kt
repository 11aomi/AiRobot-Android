package app.web.drjackycv.data.di

import app.web.drjackycv.data.control.VehicleControlManager
import app.web.drjackycv.domain.products.repository.BleRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * 车辆控制模块的 Hilt 依赖注入配置
 * 
 * 提供车辆控制相关的单例对象和协程作用域配置。
 */
@Module
@InstallIn(SingletonComponent::class)
object VehicleControlModule {
    
    /**
     * 车辆控制专用的协程作用域限定符
     */
    @Qualifier
    @Retention(AnnotationRetention.BINARY)
    annotation class VehicleControlScope
    
    /**
     * 应用级别的协程作用域限定符
     */
    @Qualifier
    @Retention(AnnotationRetention.BINARY)
    annotation class ApplicationScope
    
    /**
     * 提供车辆控制专用的协程作用域
     * 
     * 使用 SupervisorJob 确保单个子协程失败不会影响其他协程，
     * 默认在主线程调度器上运行，适合 UI 状态更新。
     */
    @Provides
    @Singleton
    @VehicleControlScope
    fun provideVehicleControlScope(): CoroutineScope {
        return CoroutineScope(SupervisorJob() + Dispatchers.Main)
    }
    
    /**
     * 提供应用级别的协程作用域
     * 
     * 使用默认调度器，适合后台任务处理。
     */
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope {
        return CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
    
    /**
     * 提供车辆控制管理器单例
     * 
     * @param bleRepository BLE 仓库实例
     * @param coroutineScope 车辆控制专用协程作用域
     * @return VehicleControlManager 实例
     */
    @Provides
    @Singleton
    fun provideVehicleControlManager(
        bleRepository: BleRepository,
        @VehicleControlScope coroutineScope: CoroutineScope
    ): VehicleControlManager {
        return VehicleControlManager(bleRepository, coroutineScope)
    }
} 