package app.web.drjackycv.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * 设置存储抽象接口
 * 支持本地存储和云端存储的统一抽象
 */
interface SettingsRepository {
    
    // 基础设置操作
    suspend fun setBooleanSetting(key: String, value: Boolean)
    suspend fun setStringSetting(key: String, value: String)
    suspend fun setIntSetting(key: String, value: Int)
    
    fun getBooleanSetting(key: String, defaultValue: Boolean = false): Flow<Boolean>
    fun getStringSetting(key: String, defaultValue: String = ""): Flow<String>
    fun getIntSetting(key: String, defaultValue: Int = 0): Flow<Int>
    
    // 批量操作
    suspend fun saveAllSettings(settings: Map<String, Any>)
    suspend fun getAllSettings(): Map<String, Any>
    
    // 清除操作
    suspend fun clearSetting(key: String)
    suspend fun clearAllSettings()
    
    // 同步操作（用于云端实现）
    suspend fun syncToCloud(): Result<Boolean>
    suspend fun syncFromCloud(): Result<Map<String, Any>>
    
    // 监听设置变化
    fun observeSettingChanges(): Flow<Map<String, Any>>
}

/**
 * 本地设置存储接口
 */
interface LocalSettingsRepository : SettingsRepository {
    suspend fun exportSettings(): String // 导出为JSON
    suspend fun importSettings(jsonData: String): Result<Boolean> // 从JSON导入
}

/**
 * 云端设置存储接口
 */
interface CloudSettingsRepository : SettingsRepository {
    suspend fun uploadSettings(userId: String, settings: Map<String, Any>): Result<Boolean>
    suspend fun downloadSettings(userId: String): Result<Map<String, Any>>
    suspend fun deleteCloudSettings(userId: String): Result<Boolean>
    
    // 云端冲突解决策略
    enum class ConflictResolution {
        LOCAL_WINS,     // 本地优先
        CLOUD_WINS,     // 云端优先
        MERGE_LATEST,   // 按时间戳合并
        ASK_USER        // 询问用户
    }
    
    suspend fun resolveConflict(
        localSettings: Map<String, Any>,
        cloudSettings: Map<String, Any>,
        strategy: ConflictResolution
    ): Map<String, Any>
} 