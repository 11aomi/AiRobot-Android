package app.web.drjackycv.data.di

import app.web.drjackycv.data.repository.CloudSettingsRepositoryImpl
import app.web.drjackycv.data.repository.LocalSettingsRepositoryImpl
import app.web.drjackycv.domain.repository.CloudSettingsRepository
import app.web.drjackycv.domain.repository.LocalSettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsModule {

    @Binds
    @Singleton
    abstract fun bindLocalSettingsRepository(
        localSettingsRepositoryImpl: LocalSettingsRepositoryImpl
    ): LocalSettingsRepository

    @Binds
    @Singleton
    @CloudSettings
    abstract fun bindCloudSettingsRepository(
        cloudSettingsRepositoryImpl: CloudSettingsRepositoryImpl
    ): CloudSettingsRepository

    companion object {
        @Provides
        @Singleton
        @OptionalCloudSettings
        fun provideOptionalCloudSettingsRepository(
            @CloudSettings cloudRepository: CloudSettingsRepository
        ): CloudSettingsRepository? {
            // 可以根据配置决定是否启用云端存储
            return try {
                cloudRepository
            } catch (e: Exception) {
                // 如果云端存储不可用，返回null
                null
            }
        }
    }
}

/**
 * 用于区分不同类型的设置存储库的限定符
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class CloudSettings

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class OptionalCloudSettings 