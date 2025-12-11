package app.web.drjackycv.presentation.webview.commands

import app.web.drjackycv.presentation.auth.User
import app.web.drjackycv.presentation.auth.UserDataManager
import app.web.drjackycv.presentation.webview.WebResponse
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import timber.log.Timber
import javax.inject.Inject

/**
 * 保存Token命令执行器
 * 
 * 用于处理Web端登录成功后保存token的请求
 * 
 * Web端调用示例：
 * ```javascript
 * const command = {
 *   cmd: "saveToken",
 *   data: {
 *     token: "xxx",
 *     refreshToken: "yyy",  // 可选
 *     userId: "user123",     // 可选
 *     username: "张三",      // 可选
 *     email: "user@example.com"  // 可选
 *   }
 * };
 * window.AndroidBridge.executeCommand(JSON.stringify(command));
 * ```
 */
class SaveTokenExecutor @Inject constructor(
    private val userDataManager: UserDataManager
) : CommandExecutor {
    
    override suspend fun execute(data: JsonObject): WebResponse {
        return try {
            Timber.d("🔐 saveToken: 开始处理保存token请求")
            
            // 1. 提取token（必需）
            val token = data["token"]?.jsonPrimitive?.content
            if (token.isNullOrEmpty()) {
                Timber.w("❌ saveToken: token is required")
                return WebResponse.error("Token is required")
            }
            
            // 2. 提取其他可选参数
            val refreshToken = data["refreshToken"]?.jsonPrimitive?.content
            val userId = data["userId"]?.jsonPrimitive?.content ?: "unknown"
            val username = data["username"]?.jsonPrimitive?.content ?: "User"
            val email = data["email"]?.jsonPrimitive?.content ?: ""
            val avatar = data["avatar"]?.jsonPrimitive?.content
            // 提取 token 过期时间（如果 Web 端直接提供）
            val tokenExpireTime = data["tokenExpireTime"]?.jsonPrimitive?.content?.toLongOrNull()
            
            Timber.d("🔐 saveToken: 提取参数完成 - userId=$userId, username=$username, token=${if (token.isNotEmpty()) "已设置" else "空"}, tokenExpireTime=${tokenExpireTime?.let { "$it" } ?: "未提供"}")
            
            // 3. 构建用户对象（UserDataManager 会尝试从 JWT token 中提取tokenExpireTime）
            val user = User(
                id = userId,
                username = username,
                email = email,
                avatar = avatar,
                token = token,
                refreshToken = refreshToken,
                loginTime = System.currentTimeMillis(),
                tokenExpireTime = tokenExpireTime
            )
            
            // 4. 保存用户数据
            Timber.d("🔐 saveToken: 开始保存用户数据到本地存储")
            try {
                userDataManager.saveUserData(user)
                Timber.d("✅ saveToken: 用户数据保存成功")
            } catch (e: Exception) {
                Timber.e(e, "❌ saveToken: 保存用户数据失败")
                // 重新抛出异常，让外层 catch 处理
                throw e
            }
            
            // 5. 返回成功响应
            val response = WebResponse.success(
                data = buildJsonObject {
                    put("saved", true)
                    put("userId", userId)
                    put("username", username)
                }
            )
            Timber.d("✅ saveToken: 处理完成，返回成功响应")
            response
        } catch (e: Exception) {
            Timber.e(e, "❌ saveToken: 处理失败 - ${e.message}")
            val errorMessage = "保存用户数据失败: ${e.message ?: "未知错误"}"
            WebResponse.error(message = errorMessage)
        }
    }
}

