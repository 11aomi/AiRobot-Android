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
 * ```javascriwozaipt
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
            Timber.d("🔐 开始验证Token...")
            
            // 1. 获取用户数据
            val user = userDataManager.getUserData()
            
            // 2. 检查token存在性
            if (user == null || user.token.isNullOrEmpty()) {
                Timber.w("⚠️ validateToken: token不存在 (user=${user != null}, token=${if (user?.token.isNullOrEmpty()) "空" else "已设置"})")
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
            val tokenExpireTime = user.tokenExpireTime  // JWT token 的过期时间（Unix 时间戳，秒）
            
            Timber.d("🔐 验证Token: loginTime=$loginTime, currentTime=$currentTime, username=${user.username}, tokenExpireTime=${tokenExpireTime?.let { "$it (${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(it * 1000))})" } ?: "未设置"}")
            
            // 4. 优先使用 JWT token 的过期时间进行验证（如果存在）
            var isValid = false
            var validationReason = ""
            
            if (tokenExpireTime != null) {
                // 使用 JWT token 的过期时间判断（exp 字段是秒级时间戳）
                val currentTimeSeconds = currentTime / 1000
                isValid = currentTimeSeconds < tokenExpireTime
                
                if (isValid) {
                    val remainingSeconds = tokenExpireTime - currentTimeSeconds
                    val remainingDays = remainingSeconds / (24 * 60 * 60.0)
                    validationReason = "JWT token 未过期，剩余时间: ${String.format("%.2f", remainingDays)}天"
                    Timber.d("✅ 使用 JWT expire time 验证: 当前时间=${currentTimeSeconds}秒, 过期时间=${tokenExpireTime}秒, $validationReason")
                } else {
                    validationReason = "JWT token 已过期"
                    Timber.w("❌ 使用 JWT expire time 验证: $validationReason (当前时间=${currentTimeSeconds}秒, 过期时间=${tokenExpireTime}秒)")
                }
            } else {
                // 如果没有 JWT expire time，回退到使用登录时间判断（3天规则）
                val timeDifference = currentTime - loginTime
                val daysDifference = timeDifference / (24 * 60 * 60 * 1000.0)
                
                Timber.d("🔐 未找到 JWT expire time，使用登录时间判断: 时间差=${timeDifference}ms (约${String.format("%.2f", daysDifference)}天)")
                
                // 如果时间差 <= 3天，说明token在有效期内，返回有效
                // 如果时间差 > 3天，说明token已过期，清除token并返回无效
                isValid = timeDifference <= THREE_DAYS_IN_MILLIS
                validationReason = if (isValid) {
                    "登录时间在3天内（${String.format("%.2f", daysDifference)}天）"
                } else {
                    "登录时间超过3天（${String.format("%.2f", daysDifference)}天）"
                }
            }
            
            if (isValid) {
                // Token在有效期内，返回有效标志
                Timber.d("✅ validateToken: Token有效 - $validationReason")
                return WebResponse.success(
                    data = buildJsonObject {
                        put("isValid", true)
                        put("message", "Token is valid")
                        put("reason", validationReason)
                        put("loginTime", loginTime)
                        tokenExpireTime?.let { put("tokenExpireTime", it) }
                    }
                )
            } else {
                // Token已过期，清除token并返回无效标志
                Timber.w("❌ validateToken: Token已过期 - $validationReason")
                userDataManager.clearUserData()

                return WebResponse.success(
                    data = buildJsonObject {
                        put("isValid", false)
                        put("message", "Token has been cleared")
                        put("reason", validationReason)
                    }
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "❌ validateToken失败")
            WebResponse.error(
                message = "Failed to validate token: ${e.message}"
            )
        }
    }
}

