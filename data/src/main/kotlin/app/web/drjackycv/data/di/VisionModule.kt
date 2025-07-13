package app.web.drjackycv.data.di

import android.content.Context
import app.web.drjackycv.data.service.VisionProcessingService
import app.web.drjackycv.data.vision.VisionManagerImpl
import app.web.drjackycv.domain.service.VisionService
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Vision 依赖注入模块
 * 提供视觉相关的依赖注入配置
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class VisionModule {
    
    /**
     * 绑定VisionService接口到VisionManagerImpl实现
     * 使用@Binds注解进行接口绑定，更高效
     */
    @Binds
    @Singleton
    abstract fun bindVisionService(visionManagerImpl: VisionManagerImpl): VisionService
    
    companion object {
        /**
         * 提供VisionProcessingService
         * 后台视觉处理服务，用于长时间运行的检测任务
         */
        @Provides
        @Singleton
        fun provideVisionProcessingService(
            @ApplicationContext context: Context
        ): VisionProcessingService {
            return VisionProcessingService()
        }
    }
} 