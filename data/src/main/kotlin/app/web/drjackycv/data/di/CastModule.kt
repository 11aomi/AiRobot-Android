package app.web.drjackycv.data.di

import android.content.Context
import app.web.drjackycv.data.cast.CastRepositoryImpl
import app.web.drjackycv.data.cast.MiracastService
import app.web.drjackycv.domain.cast.repository.CastRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 投屏功能的依赖注入模块
 */
@Module
@InstallIn(SingletonComponent::class)
object CastModule {
    
    /**
     * 提供 MiracastService 单例
     */
    @Provides
    @Singleton
    fun provideMiracastService(
        @ApplicationContext context: Context
    ): MiracastService {
        return MiracastService(context)
    }
    
    /**
     * 提供 CastRepository 单例
     */
    @Provides
    @Singleton
    fun provideCastRepository(
        miracastService: MiracastService
    ): CastRepository {
        return CastRepositoryImpl(miracastService)
    }
}

