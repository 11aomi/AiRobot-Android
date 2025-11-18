package app.web.drjackycv.data.cast

import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import app.web.drjackycv.domain.cast.entity.CastContent
import app.web.drjackycv.domain.cast.entity.CastState
import app.web.drjackycv.domain.cast.entity.DisplayDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Miracast 服务类
 * 使用 Android 原生 API 实现投屏功能
 */
@Singleton
class MiracastService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val displayManager: DisplayManager = 
        context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    
    private var currentPresentation: Presentation? = null
    private var currentDisplay: Display? = null
    
    private val _castState = MutableStateFlow<CastState>(CastState.Idle)
    val castState: StateFlow<CastState> = _castState
    
    /**
     * 扫描可用的外部显示设备
     */
    fun scanDevices(): Flow<List<DisplayDevice>> = callbackFlow {
        _castState.value = CastState.Scanning
        
        val callback = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                Timber.d("Display added: $displayId")
                sendDeviceList()
            }
            
            override fun onDisplayRemoved(displayId: Int) {
                Timber.d("Display removed: $displayId")
                sendDeviceList()
            }
            
            override fun onDisplayChanged(displayId: Int) {
                Timber.d("Display changed: $displayId")
                sendDeviceList()
            }
            
            private fun sendDeviceList() {
                val devices = getAvailableDisplays()
                trySend(devices)
            }
        }
        
        // 注册监听器
        displayManager.registerDisplayListener(callback, null)
        
        // 发送初始设备列表
        trySend(getAvailableDisplays())
        
        awaitClose {
            displayManager.unregisterDisplayListener(callback)
            if (_castState.value == CastState.Scanning) {
                _castState.value = CastState.Idle
            }
        }
    }
    
    /**
     * 获取可用的显示设备列表
     */
    private fun getAvailableDisplays(): List<DisplayDevice> {
        return try {
            val displays = displayManager.displays
            displays
                .filter { display ->
                    // 过滤出支持 Presentation 的外部显示器
                    display.flags and Display.FLAG_PRESENTATION != 0 &&
                    display.displayId != Display.DEFAULT_DISPLAY
                }
                .map { display ->
                    DisplayDeviceMapper.mapToDomain(display)
                }
        } catch (e: Exception) {
            Timber.e(e, "Failed to get available displays")
            emptyList()
        }
    }
    
    /**
     * 投屏内容到指定设备
     */
    suspend fun castContent(device: DisplayDevice, content: CastContent): Result<Unit> {
        return try {
            _castState.value = CastState.Connecting(device)
            
            // 获取 Display 对象
            val display = displayManager.displays.find { it.displayId == device.displayId }
                ?: return Result.failure(Exception("Display not found"))
            
            // 关闭之前的 Presentation
            currentPresentation?.dismiss()
            
            // 创建新的 Presentation
            val presentation = createPresentation(display, content)
            presentation.show()
            
            currentPresentation = presentation
            currentDisplay = display
            _castState.value = CastState.Casting(device, content)
            
            Timber.d("Successfully cast content to ${device.name}")
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "Failed to cast content")
            _castState.value = CastState.Error(e.message ?: "Cast failed")
            Result.failure(e)
        }
    }
    
    /**
     * 创建 Presentation
     */
    private fun createPresentation(display: Display, content: CastContent): Presentation {
        return object : Presentation(context, display) {
            override fun onCreate(savedInstanceState: Bundle?) {
                super.onCreate(savedInstanceState)
                
                // 根据内容类型设置不同的视图
                // 这里是简化实现，实际需要根据 CastContent 类型创建不同的视图
                // 在 Compose 中，可以使用 ComposeView 来渲染 Compose UI
                
                window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
    
    /**
     * 断开连接
     */
    fun disconnect(): Result<Unit> {
        return try {
            currentPresentation?.dismiss()
            currentPresentation = null
            currentDisplay = null
            _castState.value = CastState.Disconnected
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "Failed to disconnect")
            Result.failure(e)
        }
    }
}

