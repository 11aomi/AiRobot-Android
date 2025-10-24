package app.web.drjackycv.presentation.webview

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject

/**
 * Native返回给Web端的响应模型
 * 
 * 基于 ref_integration_webview.md 中定义的响应格式：
 * {
 *   "code": 1,  // 1=成功, 0=失败
 *   "message": null,
 *   "data": {}
 * }
 * 
 * @property code 状态码，1表示成功，0表示失败
 * @property message 错误信息，成功时可为null
 * @property data 返回的数据，默认为空对象
 */
@Serializable
data class WebResponse(
    val code: Int,
    val message: String? = null,
    val data: JsonObject = buildJsonObject {}
) {
    companion object {
        /**
         * 创建成功响应
         */
        fun success(data: JsonObject = buildJsonObject {}): WebResponse {
            return WebResponse(code = 1, data = data)
        }
        
        /**
         * 创建失败响应
         */
        fun error(message: String, data: JsonObject = buildJsonObject {}): WebResponse {
            return WebResponse(code = 0, message = message, data = data)
        }
    }
}

