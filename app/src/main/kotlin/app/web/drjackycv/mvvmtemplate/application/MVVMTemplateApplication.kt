package app.web.drjackycv.mvvmtemplate.application

import android.app.Application
import android.os.StrictMode
import android.os.StrictMode.ThreadPolicy
import android.os.StrictMode.VmPolicy
import android.util.Log
import androidx.multidex.MultiDex
import androidx.multidex.MultiDexApplication
import app.web.drjackycv.mvvmtemplate.BuildConfig
import app.web.drjackycv.presentation.datastore.DataStoreManager
import app.web.drjackycv.data.chat.config.ApiConfigurationInitializer
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

@HiltAndroidApp
class MVVMTemplateApplication : MultiDexApplication() {

    @Inject
    lateinit var dataStoreManager: DataStoreManager
    
    @Inject
    lateinit var apiConfigurationInitializer: ApiConfigurationInitializer

    // 应用级协程作用域
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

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


    companion object {
        private const val TAG = "MVVMTemplateApplication"
    }

    override fun onCreate() {
<<<<<<< first_lost_need_improve
        super.onCreate()

        // 初始化日志工具
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        
        // 加载Sherpa-ONNX本地库
        loadNativeLibraries()

        setupStrictMode()
        initializeComponents()
    }
    
    /**
     * 加载本地库
     * 注意：必须按照依赖顺序加载库文件
     */
    private fun loadNativeLibraries() {
        try {
            // 检查库文件
            val libDir = applicationInfo.nativeLibraryDir
            val libFiles = arrayOf(
                "libonnxruntime.so",
                "libonnxruntime4j_jni.so",
                "libsherpa-onnx-jni.so"
            )
            
            // 首先检查库文件是否存在
            for (file in libFiles) {
                val libFile = java.io.File(libDir, file)
                if (libFile.exists()) {
                    Timber.d("库文件存在: ${libFile.absolutePath}, 大小: ${libFile.length()} 字节")
                } else {
                    Timber.w("库文件不存在: ${libFile.absolutePath}，但系统可能会从其他位置加载")
                }
            }
            
            // 首先加载基础ONNX运行时库
            try {
                System.loadLibrary("onnxruntime")
                Timber.d("onnxruntime库加载成功")
            } catch (e: UnsatisfiedLinkError) {
                Timber.e(e, "加载onnxruntime库失败: ${e.message}")
                throw e
            }
            
            // 然后加载ONNX JNI桥接库
            try {
                System.loadLibrary("onnxruntime4j_jni")
                Timber.d("onnxruntime4j_jni库加载成功")
            } catch (e: UnsatisfiedLinkError) {
                Timber.e(e, "加载onnxruntime4j_jni库失败: ${e.message}")
                throw e
            }
            
            // 最后加载Sherpa-ONNX JNI库
            try {
                System.loadLibrary("sherpa-onnx-jni")
                Timber.d("sherpa-onnx-jni库加载成功")
            } catch (e: UnsatisfiedLinkError) {
                Timber.e(e, "加载sherpa-onnx-jni库失败: ${e.message}")
                throw e
            }
            
            // 验证库是否正确加载
            try {
                val clazz = Class.forName("com.k2fsa.sherpa.onnx.OfflineRecognizer")
                Timber.d("成功验证sherpa-onnx-jni库加载，找到类: ${clazz.name}")
            } catch (e: ClassNotFoundException) {
                Timber.e(e, "验证库加载失败，找不到类: ${e.message}")
            }
            
            Timber.d("所有本地库加载成功")
        } catch (e: UnsatisfiedLinkError) {
            Timber.e(e, "加载本地库失败: ${e.message}")
            // 我们不在这里抛出异常，而是记录错误并继续，让应用程序尝试启动
            // 在需要使用库的地方再进行适当的错误处理
        } catch (e: Exception) {
            Timber.e(e, "加载本地库时发生异常: ${e.message}")
        }
=======
        // 首先设置StrictMode（如果是Debug模式）
        setupStrictMode()
        
        super.onCreate()
        
        // 初始化必要的组件
        initTimber()
        
        // 异步初始化非关键组件
        initializeAsync()
>>>>>>> merge/voice
    }

    private fun setupStrictMode() {
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                ThreadPolicy.Builder()
<<<<<<< first_lost_need_improve
                    .detectNetwork()
                    .permitDiskReads()
                    .permitDiskWrites()
=======
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
>>>>>>> merge/voice
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .detectLeakedRegistrationObjects()
                    .penaltyLog()
                    .build()
            )
            Timber.d("StrictMode策略已配置")
        }
    }

<<<<<<< first_lost_need_improve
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
=======
    private fun initTimber() {
        if (BuildConfig.DEBUG) {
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
>>>>>>> merge/voice
        }
    }

    override fun onTerminate() {
<<<<<<< first_lost_need_improve
        appScope.cancel()
        super.onTerminate()
    }
}
=======
        super.onTerminate()
        // 取消应用级协程作用域
        applicationScope.cancel()
    }
}
>>>>>>> merge/voice
