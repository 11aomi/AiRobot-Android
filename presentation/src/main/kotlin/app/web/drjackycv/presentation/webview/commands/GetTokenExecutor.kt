package app.web.drjackycv.presentation.webview.commands

import app.web.drjackycv.presentation.auth.UserDataManager
import app.web.drjackycv.presentation.webview.WebResponse
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import timber.log.Timber
import javax.inject.Inject

/**
 * 获取Token命令执行器
 * 
 * 用于WebView获取之前保存的登录token
 * 配合 saveToken 接口使用
 * 
 * Web端调用示例：
 * ```javascript
 * const command = {
 *   cmd: "getToken",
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
 *     "token": "xxx",
 *     "refreshToken": "yyy",
 *     "userId": "user123",
 *     "username": "张三",
 *     "loginTime": 1234567890
 *   }
 * }
 * ```
 */
class GetTokenExecutor @Inject constructor(
    private val userDataManager: UserDataManager
) : CommandExecutor {
    
    override suspend fun execute(data: JsonObject): WebResponse {
        return try {
            // 获取保存的用户数据
            val user = userDataManager.getUserData()
            
            if (user == null) {
                Timber.w("getToken: 未找到保存的token")
                return WebResponse.success(
                    data = buildJsonObject {
                        put("hasToken", false)
                        put("token", "")
                    }
                )
            }
            
            Timber.d("getToken成功: userId=${user.id}")
            
            // 返回token信息
            WebResponse.success(
                data = buildJsonObject {
                    put("hasToken", true)
                    put("token", user.token ?: "")
                    put("refreshToken", user.refreshToken ?: "")
                    put("userId", user.id)
                    put("username", user.username)
                    put("email", user.email)
                    put("loginTime", user.loginTime)
                }
            )
        } catch (e: Exception) {
            Timber.e(e, "getToken失败")
            WebResponse.error(
                message = "Failed to get token: ${e.message}"
            )
        }
    }
}

