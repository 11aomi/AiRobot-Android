package app.web.drjackycv.presentation.webview.commands

import android.content.Context
import app.web.drjackycv.presentation.webview.WebResponse
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import timber.log.Timber
import javax.inject.Inject

/**
 * 切换机器人模式命令执行器（Demo版本）
 * 
 * 功能说明：
 * - 切换机器人运行模式（1=睡眠，2=静息，3=探索）
 * - 将模式保存到配置文件
 * 
 * 当前Demo实现：
 * - 验证模式参数
 * - 保存到 SharedPreferences
 * - 具体模式行为待后续开发
 * 
 * Web端调用示例：
 * ```javascript
 * const command = {
 *   cmd: "switchMode",
 *   data: {
 *     mode: 2  // 1=睡眠, 2=静息, 3=探索
 *   }
 * };
 * window.AndroidBridge.executeCommand(JSON.stringify(command));
 * ```
 * 
 * 响应示例：
 * ```json
 * {
 *   "code": 1,
 *   "data": {
 *     "mode": 2,
 *     "modeName": "静息模式",
 *     "message": "模式切换成功"
 *   }
 * }
 * ```
 */
class SwitchModeExecutor @Inject constructor(
    @ApplicationContext private val context: Context
) : CommandExecutor {
    
    companion object {
        private const val PREFS_NAME = "robot_settings"
        private const val KEY_ROBOT_MODE = "robot_mode"
        
        // 模式定义
        private const val MODE_SLEEP = 1      // 睡眠模式
        private const val MODE_REST = 2       // 静息模式
        private const val MODE_EXPLORE = 3    // 探索模式
    }
    
    override suspend fun execute(data: JsonObject): WebResponse {
        return try {
            // 获取模式参数
            val mode = data["mode"]?.jsonPrimitive?.int
            
            if (mode == null) {
                Timber.w("switchMode: mode参数缺失")
                return WebResponse.error("Mode parameter is required")
            }
            
            // 验证模式值
            if (mode !in MODE_SLEEP..MODE_EXPLORE) {
                Timber.w("switchMode: 无效的模式值=$mode")
                return WebResponse.error("Invalid mode value. Must be 1, 2, or 3")
            }
            
            // 保存模式到配置文件
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putInt(KEY_ROBOT_MODE, mode).apply()
            
            val modeName = getModeName(mode)
            Timber.d("switchMode成功: mode=$mode ($modeName)")
            
            // Demo实现：仅保存配置
            // TODO: 完整实现需要：
            // 1. 发送指令到机器人主控
            // 2. 切换对应的行为模式
            // 3. 更新UI状态
            
            WebResponse.success(
                data = buildJsonObject {
                    put("mode", mode)
                    put("modeName", modeName)
                    put("message", "模式切换成功（Demo模式）")
                    put("timestamp", System.currentTimeMillis())
                }
            )
        } catch (e: Exception) {
            Timber.e(e, "switchMode失败")
            WebResponse.error(
                message = "Failed to switch mode: ${e.message}"
            )
        }
    }
    
    /**
     * 获取模式名称
     */
    private fun getModeName(mode: Int): String {
        return when (mode) {
            MODE_SLEEP -> "睡眠模式"
            MODE_REST -> "静息模式"
            MODE_EXPLORE -> "探索模式"
            else -> "未知模式"
        }
    }
}

