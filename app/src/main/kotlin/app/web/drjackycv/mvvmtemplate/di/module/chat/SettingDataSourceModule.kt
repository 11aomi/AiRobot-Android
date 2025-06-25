package app.web.drjackycv.mvvmtemplate.di.module.chat

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import app.web.drjackycv.domain.chat.repository.SettingDataSource
import app.web.drjackycv.data.chat.repository.SettingDataSourceImpl
import app.web.drjackycv.domain.repository.LocalSettingsRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SettingDataSourceModule {
    @Provides
    @Singleton
    fun provideSettingDataSource(localSettingsRepository: LocalSettingsRepository): SettingDataSource = 
        SettingDataSourceImpl(localSettingsRepository)
}