package app.web.drjackycv.mvvmtemplate.di.module

import app.web.drjackycv.domain.emotion.EmotionManager
import app.web.drjackycv.domain.emotion.EmotionManagerImpl
import app.web.drjackycv.domain.emotion.EmotionAnalyzer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 表情管理依赖注入模块
 * 
 * 提供表情分析和管理相关的单例组件
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class EmotionModule {
    
    /**
     * 绑定表情管理器接口到实现类
     * 
     * @param emotionManagerImpl 表情管理器实现
     * @return EmotionManager 表情管理器接口
     */
    @Binds
    @Singleton
    abstract fun bindEmotionManager(
        emotionManagerImpl: EmotionManagerImpl
    ): EmotionManager
    
    // EmotionAnalyzer 不需要绑定，因为它是直接实现类，会自动通过@Inject注入
} 