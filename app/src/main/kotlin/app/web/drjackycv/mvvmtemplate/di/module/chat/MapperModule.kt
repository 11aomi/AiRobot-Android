package app.web.drjackycv.mvvmtemplate.di.module.chat

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import app.web.drjackycv.data.chat.mapper.ChatRoomMapper
import app.web.drjackycv.data.chat.mapper.MessageMapper
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object MapperModule {
    @Provides
    @Singleton
    fun provideChatRoomMapper(): ChatRoomMapper = ChatRoomMapper

    @Provides
    @Singleton
    fun provideMessageMapper(): MessageMapper = MessageMapper
}