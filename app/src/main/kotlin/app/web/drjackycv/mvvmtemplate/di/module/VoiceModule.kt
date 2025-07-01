package app.web.drjackycv.mvvmtemplate.di.module

import app.web.drjackycv.data.command.SmartCommandProcessor
import app.web.drjackycv.data.voice.*
import app.web.drjackycv.domain.voice.*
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
    abstract fun bindVoiceManager(
        voiceManagerImpl: VoiceManagerImpl
    ): VoiceManager

    @Binds
    @Singleton
    abstract fun bindSpeechRecognizer(
        sherpaRecognizer: SherpaRecognizer
    ): SpeechRecognizer

    @Binds
    @Singleton
    abstract fun bindTextToSpeechManager(
        androidTextToSpeech: AndroidTextToSpeech
    ): TextToSpeechManager

    @Binds
    @Singleton
    abstract fun bindWakeWordDetector(
        smartWakeWordDetector: SmartWakeWordDetector
    ): WakeWordDetector

    @Binds
    @Singleton
    abstract fun bindCommandProcessor(
//        simpleCommandProcessor: SimpleCommandProcessor
        smartCommandProcessor: SmartCommandProcessor
    ): CommandProcessor
} 