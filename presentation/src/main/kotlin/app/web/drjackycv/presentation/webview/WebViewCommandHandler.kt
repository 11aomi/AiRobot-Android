package app.web.drjackycv.presentation.webview

import app.web.drjackycv.presentation.webview.commands.CommandExecutor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * WebView命令处理器接口
 * 
 * 负责接收Web端的命令，并路由到对应的执行器
 */
interface WebViewCommandHandler {
    /**
     * 处理命令
     * 
     * @param command Web端发送的命令
     * @return WebResponse 执行结果
     */
    suspend fun handleCommand(command: WebCommand): WebResponse
}

/**
 * 默认的命令处理器实现
 * 
 * 使用策略模式，根据命令名称路由到对应的执行器
 * 
 * @property handlers 命令名称到执行器的映射表
 */
class DefaultCommandHandler(
    private val handlers: Map<String, CommandExecutor>
) : WebViewCommandHandler {
    
    override suspend fun handleCommand(command: WebCommand): WebResponse {
        return withContext(Dispatchers.IO) {
            try {
                Timber.d("处理命令: ${command.cmd}")
                
                // 查找对应的命令执行器
                val executor = handlers[command.cmd]
                
                if (executor == null) {
                    Timber.w("未知命令: ${command.cmd}")
                    return@withContext WebResponse.error(
                        message = "Unknown command: ${command.cmd}"
                    )
                }
                
                // 执行命令
                val response = executor.execute(command.data)
                Timber.d("命令执行完成: ${command.cmd}, code=${response.code}")
                
                response
            } catch (e: Exception) {
                Timber.e(e, "命令执行失败: ${command.cmd}")
                WebResponse.error(
                    message = e.message ?: "Command execution failed"
                )
            }
        }
    }
}

/**
 * 命令处理器构建器
 * 
 * 使用Builder模式，方便添加命令执行器
 */
class CommandHandlerBuilder {
    private val handlers = mutableMapOf<String, CommandExecutor>()
    
    /**
     * 注册命令执行器
     * 
     * @param commandName 命令名称
     * @param executor 执行器实例
     */
    fun register(commandName: String, executor: CommandExecutor): CommandHandlerBuilder {
        handlers[commandName] = executor
        return this
    }
    
    /**
     * 构建命令处理器
     */
    fun build(): WebViewCommandHandler {
        return DefaultCommandHandler(handlers.toMap())
    }
}

