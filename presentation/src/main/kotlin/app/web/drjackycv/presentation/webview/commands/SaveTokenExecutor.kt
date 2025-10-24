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
            // 1. 提取token（必需）
            val token = data["token"]?.jsonPrimitive?.content
            if (token.isNullOrEmpty()) {
                Timber.w("saveToken: token is required")
                return WebResponse.error("Token is required")
            }
            
            // 2. 提取其他可选参数
            val refreshToken = data["refreshToken"]?.jsonPrimitive?.content
            val userId = data["userId"]?.jsonPrimitive?.content ?: "unknown"
            val username = data["username"]?.jsonPrimitive?.content ?: "User"
            val email = data["email"]?.jsonPrimitive?.content ?: ""
            val avatar = data["avatar"]?.jsonPrimitive?.content
            
            // 3. 构建用户对象
            val user = User(
                id = userId,
                username = username,
                email = email,
                avatar = avatar,
                token = token,
                refreshToken = refreshToken,
                loginTime = System.currentTimeMillis()
            )
            
            // 4. 保存用户数据
            userDataManager.saveUserData(user)
            
            Timber.d("saveToken成功: userId=$userId, username=$username")
            
            // 5. 返回成功响应
            WebResponse.success(
                data = buildJsonObject {
                    put("saved", true)
                    put("userId", userId)
                    put("username", username)
                }
            )
        } catch (e: Exception) {
            Timber.e(e, "saveToken失败")
            WebResponse.error(
                message = "Failed to save token: ${e.message}"
            )
        }
    }
}

