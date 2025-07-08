package app.web.drjackycv.presentation.emotion

import app.web.drjackycv.domain.service.TimeService
import app.web.drjackycv.domain.service.TimeServiceImpl
import app.web.drjackycv.domain.service.VolumeService
import app.web.drjackycv.domain.service.VolumeServiceImpl
import app.web.drjackycv.domain.service.SystemMonitorService
import app.web.drjackycv.domain.service.SystemMonitorServiceImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 表情和功能服务相关的依赖注入模块
 * 
 * 该模块提供了表情分析、功能场景服务等相关的依赖注入绑定
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class FunctionalServiceModule {

    /**
     * 绑定时间服务实现
     */
    @Binds
    @Singleton
    abstract fun bindTimeService(
        timeServiceImpl: TimeServiceImpl
    ): TimeService

    /**
     * 绑定音量服务实现
     */
    @Binds
    @Singleton
    abstract fun bindVolumeService(
        volumeServiceImpl: VolumeServiceImpl
    ): VolumeService

    /**
     * 绑定系统监控服务实现
     */
    @Binds
    @Singleton
    abstract fun bindSystemMonitorService(
        systemMonitorServiceImpl: SystemMonitorServiceImpl
    ): SystemMonitorService
} 