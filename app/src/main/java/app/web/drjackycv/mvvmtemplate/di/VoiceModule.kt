package app.web.drjackycv.mvvmtemplate.di

import com.example.data.voice.VoiceCommandProcessorImpl
import com.example.domain.voice.VoiceCommandProcessor
import dagger.Binds
import dagger.Module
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
} 