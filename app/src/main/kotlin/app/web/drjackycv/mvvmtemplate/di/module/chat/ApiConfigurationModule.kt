package app.web.drjackycv.mvvmtemplate.di.module.chat

import app.web.drjackycv.data.chat.config.ApiConfigurationInitializer
import app.web.drjackycv.domain.chat.repository.SettingRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ApiConfigurationModule {
    
    @Provides
    @Singleton
    fun provideApiConfigurationInitializer(
        settingRepository: SettingRepository
    ): ApiConfigurationInitializer = ApiConfigurationInitializer(settingRepository)
} 