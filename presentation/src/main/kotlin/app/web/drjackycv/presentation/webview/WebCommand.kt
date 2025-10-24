package app.web.drjackycv.presentation.webview

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Web端发送给Native的命令模型
 * 
 * 基于 ref_integration_webview.md 中定义的JSON格式：
 * {
 *   "cmd": "saveToken",
 *   "data": { "token": "xxx" }
 * }
 * 
 * @property cmd 命令名称，如 "saveToken", "getDeviceInfo"
 * @property data 命令参数，动态JSON对象
 */
@Serializable
data class WebCommand(
    val cmd: String,
    val data: JsonObject
)

