package app.web.drjackycv.mvvmtemplate.di.module

import app.web.drjackycv.domain.controller.RobotController
import app.web.drjackycv.presentation.controller.RobotControllerImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 机器人控制器依赖注入模块
 * 
 * 负责绑定RobotController接口到具体实现
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RobotControllerModule {
    
    /**
     * 绑定机器人控制器接口到实现类
     * 
     * @param robotControllerImpl 机器人控制器实现
     * @return RobotController 机器人控制器接口
     */
    @Binds
    @Singleton
    abstract fun bindRobotController(
        robotControllerImpl: RobotControllerImpl
    ): RobotController
} 