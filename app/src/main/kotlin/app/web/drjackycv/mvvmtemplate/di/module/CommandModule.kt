package app.web.drjackycv.mvvmtemplate.di.module

import app.web.drjackycv.data.command.DefaultCommandRegistry
import app.web.drjackycv.data.command.DefaultCommandSystem
import app.web.drjackycv.data.command.SmartCommandProcessor
import app.web.drjackycv.domain.command.CommandRegistry
import app.web.drjackycv.domain.command.CommandSystem
import app.web.drjackycv.domain.voice.CommandProcessor
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 指令系统DI模块
 * 提供新的指令系统组件绑定
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class CommandModule {
    
    /**
     * 绑定指令注册表
     */
    @Binds
    @Singleton
    abstract fun bindCommandRegistry(
        defaultCommandRegistry: DefaultCommandRegistry
    ): CommandRegistry
    
    /**
     * 绑定指令系统
     */
    @Binds
    @Singleton
    abstract fun bindCommandSystem(
        defaultCommandSystem: DefaultCommandSystem
    ): CommandSystem
    
    /**
     * 绑定智能指令处理器
     * 这里可以选择使用新的SmartCommandProcessor或者保持原来的SimpleCommandProcessor
     * 如果要启用新的指令系统，取消下面的注释，并注释掉VoiceModule中的CommandProcessor绑定
     */
    /*
    @Binds
    @Singleton
    abstract fun bindCommandProcessor(
        smartCommandProcessor: SmartCommandProcessor
    ): CommandProcessor
    */
} 