package app.web.drjackycv.mvvmtemplate.application

import android.os.StrictMode
import android.os.StrictMode.ThreadPolicy
import android.os.StrictMode.VmPolicy
import androidx.multidex.MultiDexApplication
import app.web.drjackycv.mvvmtemplate.BuildConfig
import app.web.drjackycv.presentation.datastore.DataStoreManager
import app.web.drjackycv.data.chat.config.ApiConfigurationInitializer
import dagger.hilt.android.HiltAndroidApp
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

    override fun onCreate() {
        // 首先设置StrictMode（如果是Debug模式）
        setupStrictMode()
        
        super.onCreate()
        
        // 初始化必要的组件
        initTimber()
        
        // 异步初始化非关键组件
        initializeAsync()
    }

    private fun setupStrictMode() {
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                VmPolicy.Builder()
                    .detectLeakedSqlLiteObjects()
                    .detectLeakedClosableObjects()
                    .penaltyLog()
                    .build()
            )
        }
    }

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
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        // 取消应用级协程作用域
        applicationScope.cancel()
    }
}