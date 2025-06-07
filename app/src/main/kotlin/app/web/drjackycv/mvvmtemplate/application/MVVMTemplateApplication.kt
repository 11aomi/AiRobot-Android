package app.web.drjackycv.mvvmtemplate.application

import android.app.Application
import android.os.StrictMode
import android.os.StrictMode.ThreadPolicy
import android.os.StrictMode.VmPolicy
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

@HiltAndroidApp
class MVVMTemplateApplication : MultiDexApplication() {

    @Inject
    lateinit var dataStoreManager: DataStoreManager

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(base)
        MultiDex.install(this)
    }

    override fun onCreate() {
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        
        super.onCreate()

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
