package app.web.drjackycv.mvvmtemplate.di.module.chat

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import app.web.drjackycv.domain.chat.repository.SettingDataSource
import app.web.drjackycv.data.chat.repository.SettingRepositoryImpl
import app.web.drjackycv.domain.chat.repository.SettingRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SettingRepositoryModule {
    @Provides
    @Singleton
    fun provideSettingRepository(
        settingDataSource: SettingDataSource
    ): SettingRepository = SettingRepositoryImpl(settingDataSource)
}