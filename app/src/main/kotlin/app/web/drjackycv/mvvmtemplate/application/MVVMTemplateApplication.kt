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
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

import app.web.drjackycv.data.voice.NativeLibraryLoader

@HiltAndroidApp
class MVVMTemplateApplication : MultiDexApplication() {

    @Inject
    lateinit var dataStoreManager: DataStoreManager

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
        private const val TAG = "sherpa-onnx"
    }

    override fun onCreate() {
        super.onCreate()

        // 初始化日志工具
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        
        // 加载Sherpa-ONNX本地库
        try {
            System.loadLibrary("onnxruntime")
            System.loadLibrary("onnxruntime4j_jni")
            System.loadLibrary("sherpa-onnx-jni")
            Timber.d("Sherpa-ONNX本地库加载成功")
        } catch (e: UnsatisfiedLinkError) {
            Timber.e(e, "加载Sherpa-ONNX本地库失败: ${e.message}")
        }

        setupStrictMode()
        initializeComponents()
    }

    private fun setupStrictMode() {
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                ThreadPolicy.Builder()
                    .detectNetwork()
                    .permitDiskReads()
                    .permitDiskWrites()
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

    override fun onTerminate() {
        appScope.cancel()
        super.onTerminate()
    }
}
