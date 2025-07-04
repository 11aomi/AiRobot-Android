package app.web.drjackycv.presentation.di

import app.web.drjackycv.domain.command.VolumeController
import app.web.drjackycv.presentation.controller.AndroidVolumeController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 音量控制相关的依赖注入模块
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class VolumeModule {
    
    /**
     * 绑定音量控制器实现
     */
    @Binds
    @Singleton
    abstract fun bindVolumeController(
        androidVolumeController: AndroidVolumeController
    ): VolumeController
} 