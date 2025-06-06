package app.web.drjackycv.mvvmtemplate.di.module

import app.web.drjackycv.data.voice.VoiceCommandProcessorImpl
import app.web.drjackycv.data.voice.VoiceAssistantRepositoryImpl
import app.web.drjackycv.domain.voice.VoiceCommandProcessor
import app.web.drjackycv.domain.voice.VoiceAssistantRepository
import app.web.drjackycv.domain.voice.VoiceAssistantUseCase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class VoiceModule {
    
    @Binds
    @Singleton
    abstract fun bindVoiceCommandProcessor(
        voiceCommandProcessorImpl: VoiceCommandProcessorImpl
    ): VoiceCommandProcessor

    @Binds
    @Singleton
    abstract fun bindVoiceAssistantRepository(
        voiceAssistantRepositoryImpl: VoiceAssistantRepositoryImpl
    ): VoiceAssistantRepository

    companion object {
        @Provides
        @Singleton
        fun provideVoiceAssistantUseCase(
            voiceCommandProcessor: VoiceCommandProcessor
        ): VoiceAssistantUseCase {
            return VoiceAssistantUseCase(voiceCommandProcessor)
        }
    }
} 