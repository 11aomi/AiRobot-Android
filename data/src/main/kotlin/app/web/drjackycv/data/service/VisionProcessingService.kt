package app.web.drjackycv.data.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.content.Context
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import kotlinx.coroutines.*

/**
 * Background service for processing vision tasks
 * 后台视觉处理服务 - 暂时简化版本
 */
@AndroidEntryPoint
class VisionProcessingService : Service() {

    @Inject
    @ApplicationContext
    lateinit var appContext: Context

    private val serviceScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default
    )

    override fun onCreate() {
        super.onCreate()
        Timber.d("🔧 VisionProcessingService created")
        // TODO: 等visionkit集成完成后在这里初始化视觉检测
    }

    override fun onBind(intent: Intent?): IBinder? {
        Timber.d("📎 VisionProcessingService bind request")
        return null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Timber.d("▶️ VisionProcessingService started")
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        Timber.d("🛑 VisionProcessingService destroyed")
    }
} 