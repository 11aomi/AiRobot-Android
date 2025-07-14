package app.web.drjackycv.mvvmtemplate.di.module

import app.web.drjackycv.data.command.DefaultCommandRegistry
import app.web.drjackycv.data.command.DefaultCommandSystem
import app.web.drjackycv.data.command.SmartCommandProcessor
import app.web.drjackycv.data.command.RobotControlCommandHandler
import app.web.drjackycv.data.command.CameraCommandHandler
import app.web.drjackycv.data.command.PermissionManagerImpl
import app.web.drjackycv.data.voice.SimpleCommandProcessor
import app.web.drjackycv.domain.chat.repository.ChatRepository
import app.web.drjackycv.domain.command.CommandRegistry
import app.web.drjackycv.domain.command.CommandSystem
import app.web.drjackycv.domain.command.PermissionManager
import app.web.drjackycv.domain.controller.RobotController
import app.web.drjackycv.domain.voice.CommandProcessor
import dagger.Binds
import dagger.Module
import dagger.Provides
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
     * 启用新的F/G/H指令系统，支持功能性、交互性和查询性指令
     */
    @Binds
    @Singleton
    abstract fun bindCommandProcessor(
        smartCommandProcessor: SmartCommandProcessor
    ): CommandProcessor
    
    /**
     * 绑定权限管理器
     */
    @Binds
    @Singleton
    abstract fun bindPermissionManager(
        permissionManagerImpl: PermissionManagerImpl
    ): PermissionManager
}

/**
 * 指令系统提供者模块
 * 提供具体实例的创建方法
 */
@Module
@InstallIn(SingletonComponent::class)
object CommandProviderModule {
    /**
     * 提供SimpleCommandProcessor作为fallback处理器
     * SmartCommandProcessor需要它作为依赖
     */
    @Provides
    @Singleton
    fun provideSimpleCommandProcessor(
        robotController: RobotController
    ): SimpleCommandProcessor {
        return SimpleCommandProcessor(robotController)
    }

    /**
     * 提供机器人控制命令处理器
     */
    @Provides
    @Singleton
    fun provideRobotControlCommandHandler(
        robotController: RobotController
    ): RobotControlCommandHandler {
        return RobotControlCommandHandler(robotController)
    }

    /**
     * 提供相机命令处理器
     */
    @Provides
    @Singleton
    fun provideCameraCommandHandler(): CameraCommandHandler {
        return CameraCommandHandler()
    }
} 