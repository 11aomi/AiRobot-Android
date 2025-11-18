package app.web.drjackycv.domain.cast.repository

import app.web.drjackycv.domain.cast.entity.CastContent
import app.web.drjackycv.domain.cast.entity.CastState
import app.web.drjackycv.domain.cast.entity.DisplayDevice
import kotlinx.coroutines.flow.Flow

/**
 * 投屏仓库接口
 */
interface CastRepository {
    
    /**
     * 扫描可用的外部显示设备（Miracast）
     * @return 设备列表的Flow
     */
    fun scanDevices(): Flow<List<DisplayDevice>>
    
    /**
     * 获取当前投屏状态
     * @return 投屏状态的Flow
     */
    fun getCastState(): Flow<CastState>
    
    /**
     * 投屏内容到指定设备
     * @param device 目标设备
     * @param content 投屏内容
     * @return 操作结果
     */
    suspend fun castContent(device: DisplayDevice, content: CastContent): Result<Unit>
    
    /**
     * 断开当前连接
     * @return 操作结果
     */
    suspend fun disconnect(): Result<Unit>
    
    /**
     * 停止设备扫描
     */
    fun stopScanning()
}

