package app.web.drjackycv.data.di

import android.content.Context
import app.web.drjackycv.data.cast.CastPreferences
import app.web.drjackycv.data.cast.CastRepositoryImpl
import app.web.drjackycv.data.cast.DlnaService
import app.web.drjackycv.data.cast.MediaServerService
import app.web.drjackycv.data.cast.MediaUriHelper
import app.web.drjackycv.data.cast.MiracastService
import app.web.drjackycv.data.cast.WifiP2pService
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
     * 提供 CastPreferences 单例
     */
    @Provides
    @Singleton
    fun provideCastPreferences(
        @ApplicationContext context: Context
    ): CastPreferences {
        return CastPreferences(context)
    }
    
    /**
     * 提供 WifiP2pService 单例
     */
    @Provides
    @Singleton
    fun provideWifiP2pService(
        @ApplicationContext context: Context
    ): WifiP2pService {
        return WifiP2pService(context)
    }
    
    /**
     * 提供 MediaServerService 单例
     */
    @Provides
    @Singleton
    fun provideMediaServerService(
        @ApplicationContext context: Context
    ): MediaServerService {
        return MediaServerService(context)
    }
    
    /**
     * 提供 MediaUriHelper 单例
     */
    @Provides
    @Singleton
    fun provideMediaUriHelper(
        @ApplicationContext context: Context,
        mediaServerService: MediaServerService
    ): MediaUriHelper {
        return MediaUriHelper(context, mediaServerService)
    }
    
    /**
     * 提供 DlnaService 单例
     */
    @Provides
    @Singleton
    fun provideDlnaService(
        @ApplicationContext context: Context,
        mediaUriHelper: MediaUriHelper
    ): DlnaService {
        return DlnaService(context, mediaUriHelper)
    }
    
    /**
     * 提供 MiracastService 单例
     */
    @Provides
    @Singleton
    fun provideMiracastService(
        @ApplicationContext context: Context,
        wifiP2pService: WifiP2pService,
        dlnaService: DlnaService
    ): MiracastService {
        return MiracastService(context, wifiP2pService, dlnaService)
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

