package app.web.drjackycv.presentation.webview.commands

import app.web.drjackycv.presentation.webview.WebResponse
import kotlinx.serialization.json.JsonObject

/**
 * 命令执行器接口
 * 
 * 每个具体的命令（如saveToken, getDeviceInfo）都需要实现此接口
 * 
 * 使用策略模式，每个命令独立实现，便于扩展和维护
 */
interface CommandExecutor {
    /**
     * 执行命令
     * 
     * @param data 命令参数（JSON对象）
     * @return WebResponse 执行结果
     */
    suspend fun execute(data: JsonObject): WebResponse
}

