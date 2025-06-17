package app.web.drjackycv.mvvmtemplate.di.module.chat

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import app.web.drjackycv.domain.chat.repository.SettingDataSource
import app.web.drjackycv.data.chat.repository.SettingDataSourceImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SettingDataSourceModule {
    @Provides
    @Singleton
    fun provideSettingDataSource(dataStore: DataStore<Preferences>): SettingDataSource = SettingDataSourceImpl(dataStore)
}