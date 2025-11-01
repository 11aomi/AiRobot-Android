package app.web.drjackycv.presentation.webview.commands

import app.web.drjackycv.presentation.webview.NavigationManager
import app.web.drjackycv.presentation.webview.WebResponse
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import timber.log.Timber
import javax.inject.Inject

/**
 * 拉起遥控页面命令执行器
 * 
 * 功能说明：
 * - 打开原生遥控界面 ChassisControlScreen
 * - 用于从WebView跳转到原生遥控功能
 * 
 * 实现方式：
 * - 使用 NavigationManager 发送导航事件
 * - UI层监听事件并执行实际导航
 * 
 * Web端调用示例：
 * ```javascript
 * const command = {
 *   cmd: "showControl",
 *   data: {}
 * };
 * window.AndroidBridge.executeCommand(JSON.stringify(command));
 * ```
 * 
 * 响应示例：
 * ```json
 * {
 *   "code": 1,
 *   "data": {
 *     "opened": true,
 *     "targetScreen": "ChassisControlScreen",
 *     "route": "chassis_control"
 *   }
 * }
 * ```
 * 
 * 架构说明：
 * 由于 CommandExecutor 无法直接访问 NavController，采用事件驱动架构：
 * 1. Executor 通过 NavigationManager 发送导航事件
 * 2. WebViewScreen 监听事件并执行导航
 * 3. 解耦了业务逻辑和UI导航
 */
class ShowControlExecutor @Inject constructor(
    private val navigationManager: NavigationManager
) : CommandExecutor {
    
    override suspend fun execute(data: JsonObject): WebResponse {
        return try {
            Timber.d("showControl: 准备打开遥控页面")
            
            // 发送导航事件到小车控制页面
            navigationManager.navigateToChassisControl()
            
            Timber.i("showControl: 导航事件已发送")
            
            WebResponse.success(
                data = buildJsonObject {
                    put("opened", true)
                    put("targetScreen", "ChassisControlScreen")
                    put("route", "chassis_control")
                    put("message", "导航到遥控页面")
                }
            )
        } catch (e: Exception) {
            Timber.e(e, "showControl失败")
            WebResponse.error(
                message = "Failed to open control screen: ${e.message}"
            )
        }
    }
}

