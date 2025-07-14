package app.web.drjackycv.mvvmtemplate.application

import android.app.Application
import android.os.StrictMode
import android.os.StrictMode.ThreadPolicy
import android.os.StrictMode.VmPolicy
import android.util.Log
import androidx.multidex.MultiDex
import androidx.multidex.MultiDexApplication
import app.web.drjackycv.presentation.datastore.DataStoreManager
import app.web.drjackycv.data.chat.config.ApiConfigurationInitializer
import app.web.drjackycv.domain.controller.RobotController
import app.web.drjackycv.domain.service.VisionService
import app.web.drjackycv.data.command.PermissionService
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import javax.inject.Inject

@HiltAndroidApp
class MVVMTemplateApplication : MultiDexApplication() {

    @Inject
    lateinit var dataStoreManager: DataStoreManager
    
    @Inject
    lateinit var apiConfigurationInitializer: ApiConfigurationInitializer
    
    @Inject
    lateinit var robotController: RobotController
    
    @Inject
    lateinit var visionService: VisionService
    
    @Inject
    lateinit var permissionService: PermissionService

    // 应用级协程作用域
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    
    companion object {
        private const val TAG = "MVVMTemplateApplication"
    }

    // 定义一个应用级别的协程作用域，使用SupervisorJob和主线程调度器
    // - private: 私有属性，仅在当前类中可见
    // - val: 不可变变量
    // - appScope: 变量名，表示应用范围的协程作用域
    // - CoroutineScope: 协程作用域类
    // - SupervisorJob(): 创建一个监督作业，子协程失败不会影响其他子协程
    // - Dispatchers.Main: 主线程调度器，协程将在主线程执行
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // 重写attachBaseContext方法，用于多dex支持
    // - override: 表示重写父类方法
    // - attachBaseContext: 应用上下文附加方法
    // - base: 基础上下文对象
    // - MultiDex.install(this): 安装多dex支持，解决65536方法数限制问题
    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(base)
        MultiDex.install(this)
    }

    override fun onCreate() {
        // 首先设置StrictMode（如果是Debug模式）
        setupStrictMode()
        
        super.onCreate()
        
        // 初始化必要的组件
        initTimber()

        // 加载本地库
        loadNativeLibraries()

        initializeComponents()

        // 异步初始化非关键组件
        initializeAsync()
        
        // 初始化机器人控制器
        initializeRobotController()
        
        // 初始化视觉服务
        initializeVisionService()
        
        // 启动权限检测
        initializePermissionService()
    }

    /**
     * 预加载本地库 - 简化版本，实际库加载在SherpaRecognizer中处理
     * 这里只做一个简单的尝试，避免在某些设备上的延迟
     */
    private fun loadNativeLibraries() {
        val cpuAbi = android.os.Build.SUPPORTED_ABIS[0]
        Timber.d("当前设备CPU架构: $cpuAbi")
        
        try {
            // 尝试预加载核心库，如果失败不影响应用启动
            // 实际的库加载和验证逻辑在SherpaRecognizer中处理
            System.loadLibrary("onnxruntime")
            Timber.d("预加载onnxruntime库成功")
            
            try {
                System.loadLibrary("onnxruntime4j_jni")
                Timber.d("预加载onnxruntime4j_jni库成功")
            } catch (e: UnsatisfiedLinkError) {
                Timber.d("onnxruntime4j_jni库预加载跳过")
            }
            
            try {
                System.loadLibrary("sherpa-onnx-jni")
                Timber.d("预加载sherpa-onnx-jni库成功")
            } catch (e: UnsatisfiedLinkError) {
                Timber.d("sherpa-onnx-jni库预加载跳过")
            }
            
        } catch (e: Exception) {
            Timber.d("本地库预加载跳过，将在使用时按需加载")
        }
        
        Timber.i("应用初始化完成，语音功能将在使用时自动检测可用性")
    }

    private fun setupStrictMode() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && 
            (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            StrictMode.setThreadPolicy(
                ThreadPolicy.Builder()
                    .detectNetwork()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                VmPolicy.Builder()
                    .detectLeakedSqlLiteObjects()
                    .detectLeakedClosableObjects()
                    .detectLeakedRegistrationObjects()
                    .penaltyLog()
                    .build()
            )
            Timber.d("StrictMode策略已配置")
        }
    }

    private fun initializeComponents() {
        appScope.launch(Dispatchers.IO) {
            try {
                Timber.d("开始预热组件")
                // 在这里添加实际需要的组件初始化
                // 例如：预热数据库、初始化缓存等

                // 如果确实需要访问系统设置，应该使用Settings.System或Settings.Global
                // 并确保在AndroidManifest.xml中声明了相应的权限

                Timber.d("组件预热完成")
            } catch (e: Exception) {
                Timber.e(e, "组件预热失败")
            }
        }
    }

    private fun initTimber() {
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            Timber.plant(Timber.DebugTree())
        }
    }

    private fun initializeAsync() {
        applicationScope.launch {
            // 在这里可以进行一些异步初始化工作
            // 例如：预加载一些配置、初始化第三方SDK等
            
            // 初始化API配置
            Timber.d("开始初始化API配置...")
            apiConfigurationInitializer.initializeApiConfigurations()
            
            Timber.d("异步初始化完成")
        }
    }
    
    /**
     * 初始化机器人控制器，自动扫描并连接机器人设备
     * 
     * 注意：如果蓝牙权限未授予，初始化会失败。
     * 用户需要在应用设置中授予权限后，可以在BLE界面手动连接设备。
     */
    private fun initializeRobotController() {
        applicationScope.launch {
            try {
                Timber.d("开始初始化机器人控制器...")
                
                // 延迟一段时间再初始化，给应用启动留出时间
                kotlinx.coroutines.delay(2000)
                
                val result = robotController.initialize()
                if (result.isSuccess) {
                    Timber.d("✅ 机器人控制器初始化成功")
                } else {
                    val error = result.exceptionOrNull()
                    Timber.w("⚠️ 机器人控制器初始化失败: ${error?.message}")
                    
                    // 如果是权限问题，给出友好提示
                    if (error?.message?.contains("权限") == true) {
                        Timber.i("💡 提示：请在应用设置中授予蓝牙权限，然后在BLE界面手动连接机器人设备")
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "❌ 机器人控制器初始化异常: ${e.message}")
                Timber.i("💡 应用启动不受影响，用户可稍后手动连接机器人设备")
            }
        }
    }

    /**
     * 初始化视觉服务
     */
    private fun initializeVisionService() {
        applicationScope.launch {
            try {
                Timber.d("开始初始化视觉服务...")
                
                // 延迟一段时间再初始化
                kotlinx.coroutines.delay(3000)
                
                // 检查摄像头权限
                val hasCameraPermission = ContextCompat.checkSelfPermission(
                    this@MVVMTemplateApplication,
                    android.Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                
                Timber.i("📷 摄像头权限状态: ${if (hasCameraPermission) "已授予" else "未授予"}")
                visionService.setCameraPermission(hasCameraPermission)
                
                if (!hasCameraPermission) {
                    Timber.w("⚠️ 摄像头权限未授予，Vision服务将无法工作")
                    Timber.w("💡 请在应用设置中授予摄像头权限，或通过系统提醒授予")
                    return@launch
                }
                
                val result = visionService.initialize()
                if (result.isSuccess) {
                    Timber.d("✅ 视觉服务初始化成功")
                    
                    // 监听检测结果
                    launch {
                        visionService.detectionResults.collect { result ->
                            val summary = result.detections.joinToString(", ") { 
                                "${it.displayName}(${String.format("%.2f", it.score)})" 
                            }
                            Timber.i("🔍 [${result.type}] 检测结果: $summary")
                        }
                    }
                    
                } else {
                    val error = result.exceptionOrNull()
                    Timber.w("⚠️ 视觉服务初始化失败: ${error?.message}")
                }
            } catch (e: Exception) {
                Timber.e(e, "❌ 视觉服务初始化异常: ${e.message}")
                Timber.i("💡 应用启动不受影响，视觉功能暂时不可用")
            }
        }
    }

    /**
     * 初始化权限服务，检查所有系统命令所需权限
     */
    private fun initializePermissionService() {
        applicationScope.launch {
            try {
                Timber.d("🔐 开始检查系统权限...")
                
                // 初始化权限检测服务
                permissionService.initialize()
                
                // 检查所有系统命令的权限
                permissionService.checkAllPermissions()
                
                // 监听权限状态
                launch {
                    permissionService.permissionCheckState.collect { state ->
                        when (state) {
                            is PermissionService.PermissionCheckState.Idle -> {
                                Timber.d("🔄 权限检查待机中...")
                            }
                            is PermissionService.PermissionCheckState.Checking -> {
                                Timber.d("🔍 正在检查权限...")
                            }
                            is PermissionService.PermissionCheckState.Completed -> {
                                val stats = permissionService.getPermissionStatistics()
                                Timber.i("✅ 权限检查完成 - 总计:${stats.totalPermissions}, 已授予:${stats.grantedPermissions}, 缺失:${stats.missingPermissions}")
                                
                                if (stats.missingPermissions > 0) {
                                    val missing = permissionService.missingPermissions.value
                                    Timber.w("⚠️ 缺失权限: ${missing.joinToString(", ")}")
                                    
                                    // 主动请求缺失的权限
                                    Timber.i("🔐 开始请求缺失权限...")
                                    permissionService.requestMissingPermissions { results ->
                                        val granted = results.count { it.value }
                                        val failed = results.count { !it.value }
                                        Timber.i("🔐 权限请求完成 - 成功:$granted, 失败:$failed")
                                        
                                        if (failed > 0) {
                                            val stillMissing = results.filter { !it.value }.keys.toList()
                                            Timber.w("⚠️ 仍有权限未授予: ${stillMissing.joinToString(", ")}")
                                            Timber.i("💡 用户可以在设置中手动授予这些权限")
                                        }
                                    }
                                } else {
                                    Timber.i("🎉 所有权限已授予")
                                }
                            }
                            is PermissionService.PermissionCheckState.Error -> {
                                Timber.e("❌ 权限检查失败: ${state.message}")
                            }
                        }
                    }
                }
                
                Timber.d("🔐 权限服务初始化完成")
            } catch (e: Exception) {
                Timber.e(e, "❌ 权限服务初始化失败")
            }
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        // 释放视觉服务资源
        applicationScope.launch {
            visionService.release()
        }
        // 权限服务无需手动停止
        // 取消应用级协程作用域
        applicationScope.cancel()
    }
}
