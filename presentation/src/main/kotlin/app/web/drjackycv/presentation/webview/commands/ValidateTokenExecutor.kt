package app.web.drjackycv.presentation.webview.commands

import app.web.drjackycv.presentation.auth.UserDataManager
import app.web.drjackycv.presentation.webview.WebResponse
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import timber.log.Timber
import javax.inject.Inject

/**
 * 验证Token命令执行器
 * 
 * 用于验证用户token的有效性，实现双重验证：
 * 1. 检查用户token存在性
 * 2. 验证用户token是否是3天前的，否就返回有效标志；是就清除用户的token，返回无效标志
 * 
 * Web端调用示例：
 * ```javascript
 * const command = {
 *   cmd: "validateToken",
 *   data: {}
 * };
 * window.AndroidBridge.executeCommand(JSON.stringify(command));
 * ```
 * 
 * 响应示例（有效）：
 * ```json
 * {
 *   "code": 1,
 *   "data": {
 *     "isValid": true,
 *     "message": "Token is valid"
 *   }
 * }
 * ```
 * 
 * 响应示例（无效）：
 * ```json
 * {
 *   "code": 1,
 *   "data": {
 *     "isValid": false,
 *     "message": "Token has been cleared"
 *   }
 * }
 * ```
 */
class ValidateTokenExecutor @Inject constructor(
    private val userDataManager: UserDataManager
) : CommandExecutor {
    
    companion object {
        // 3天的毫秒数
        private const val THREE_DAYS_IN_MILLIS = 3L * 24 * 60 * 60 * 1000
    }
    
    override suspend fun execute(data: JsonObject): WebResponse {
        return try {
            // 1. 获取用户数据
            val user = userDataManager.getUserData()
            
            // 2. 检查token存在性
            if (user == null || user.token.isNullOrEmpty()) {
                Timber.w("validateToken: token不存在")
                return WebResponse.success(
                    data = buildJsonObject {
                        put("isValid", false)
                        put("message", "Token does not exist")
                    }
                )
            }
            
            // 3. 获取当前时间
            val currentTime = System.currentTimeMillis()
            val loginTime = user.loginTime
            
            // 4. 计算时间差（当前时间 - 登录时间）
            val timeDifference = currentTime - loginTime
            
            // 5. 验证token是否是3天前的
            // 如果时间差 >= 3天，说明token是3天前或更早的，清除token并返回无效
            // 如果时间差 < 3天，说明token不是3天前的，返回有效
            val isValid = timeDifference <= THREE_DAYS_IN_MILLIS
            
            if (isValid) {
                // Token不是3天前的，返回有效标志
                Timber.w("validateToken: 已有token在3天的有效期内，token有效 (登录时间: ${loginTime}, 当前时间: ${currentTime}, 时间差: ${timeDifference}ms)")
                return WebResponse.success(
                    data = buildJsonObject {
                        put("isValid", true)
                        put("message", "Token is valid")
                        put("loginTime", loginTime)
                        put("timeDifference", timeDifference)
                    }
                )
            } else {
                // Token是3天前的，清除token并返回无效标志
                Timber.d("validateToken: 已有token已超过3天，旧token无效将被清除 (登录时间: ${loginTime}, 当前时间: ${currentTime}, 时间差: ${timeDifference}ms)")
                userDataManager.clearUserData()

                return WebResponse.success(
                    data = buildJsonObject {
                        put("isValid", false)
                        put("message", "Token has been cleared")
                        put("reason", "Token is 3 days old")
                    }
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "validateToken失败")
            WebResponse.error(
                message = "Failed to validate token: ${e.message}"
            )
        }
    }
}

