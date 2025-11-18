package app.web.drjackycv.domain.cast.entity

/**
 * 投屏状态
 */
sealed class CastState {
    /**
     * 空闲状态
     */
    object Idle : CastState()
    
    /**
     * 扫描设备中
     */
    object Scanning : CastState()
    
    /**
     * 连接中
     */
    data class Connecting(val device: DisplayDevice) : CastState()
    
    /**
     * 已连接但未投屏内容
     */
    data class Connected(val device: DisplayDevice) : CastState()
    
    /**
     * 正在投屏
     */
    data class Casting(
        val device: DisplayDevice,
        val content: CastContent
    ) : CastState()
    
    /**
     * 错误
     */
    data class Error(val message: String, val cause: Throwable? = null) : CastState()
    
    /**
     * 断开连接
     */
    object Disconnected : CastState()
}

