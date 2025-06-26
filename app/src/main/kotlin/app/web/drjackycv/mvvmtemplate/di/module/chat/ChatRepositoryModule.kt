package app.web.drjackycv.mvvmtemplate.di.module.chat

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import app.web.drjackycv.data.chat.database.dao.ChatRoomDao
import app.web.drjackycv.data.chat.database.dao.MessageDao
import app.web.drjackycv.data.chat.mapper.ChatRoomMapper
import app.web.drjackycv.data.chat.mapper.MessageMapper
import app.web.drjackycv.data.chat.network.api.AnthropicAPI
import app.web.drjackycv.data.chat.repository.ChatRepositoryImpl
import app.web.drjackycv.domain.chat.repository.ChatRepository
import app.web.drjackycv.domain.chat.repository.SettingRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ChatRepositoryModule {
    @Provides
    @Singleton
    fun provideChatRepository(
        @ApplicationContext appContext: Context,
        chatRoomDao: ChatRoomDao,
        messageDao: MessageDao,
        settingRepository: SettingRepository,
        anthropicAPI: AnthropicAPI,
        chatRoomMapper: ChatRoomMapper,
        messageMapper: MessageMapper
    ): ChatRepository = ChatRepositoryImpl(
        appContext,
        chatRoomDao,
        messageDao,
        settingRepository,
        anthropicAPI,
        chatRoomMapper,
        messageMapper
    )
}