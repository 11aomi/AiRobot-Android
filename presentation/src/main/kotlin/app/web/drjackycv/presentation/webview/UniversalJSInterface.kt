package app.web.drjackycv.presentation.webview

import android.webkit.JavascriptInterface
import android.webkit.WebView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

/**
 * 通用JavaScript接口
 * 
 * 这是Web端调用Native的唯一入口点
 * 基于 ref_integration_webview.md 定义的协议实现
 * 
 * Web端调用方式：
 * ```javascript
 * const command = {
 *   cmd: "saveToken",
 *   data: { token: "xxx" }
 * };
 * window.AndroidBridge.executeCommand(JSON.stringify(command));
 * ```
 * 
 * @property commandHandler 命令处理器
 * @property webView WebView实例，用于回调Web端
 * @property scope 协程作用域
 */
class UniversalJSInterface(
    private val commandHandler: WebViewCommandHandler,
    private val webView: WebView,
    private val scope: CoroutineScope
) {
    
    private val json = Json { 
        ignoreUnknownKeys = true
        isLenient = true
    }
    
    /**
     * 执行命令（Web端调用的通用方法）
     * 
     * 这个方法是暴露给JavaScript的唯一接口
     * 接收JSON格式的命令，处理后返回结果
     * 
     * @param commandJson JSON格式的命令字符串
     */
    @JavascriptInterface
    fun executeCommand(commandJson: String) {
        Timber.d("🔵 UniversalJSInterface: 收到Web命令: $commandJson")
        
        scope.launch {
            try {
                // 1. 解析JSON命令
                val command = json.decodeFromString<WebCommand>(commandJson)
                Timber.d("🔵 UniversalJSInterface: 解析命令成功: cmd=${command.cmd}")
                
                // 2. 执行命令
                val response = commandHandler.handleCommand(command)
                
                // 3. 针对 saveToken 命令添加特殊标记日志
                if (command.cmd == "saveToken") {
                    Timber.d("✅ === 登录数据通过 AndroidBridge 路径保存成功 ===")
                    Timber.d("✅ 桥接方式: UniversalJSInterface → SaveTokenExecutor → UserDataManager")
                }
                
                // 4. 返回结果给Web端
                sendResponseToWeb(response)
                
            } catch (e: Exception) {
                Timber.e(e, "❌ UniversalJSInterface: 命令执行异常: $commandJson")
                
                // 返回错误响应
                val errorResponse = WebResponse.error(
                    message = e.message ?: "命令执行失败"
                )
                sendResponseToWeb(errorResponse)
            }
        }
    }
    
    /**
     * 将响应发送给Web端
     * 
     * 调用Web端的 window.onNativeResponse 回调函数
     * 
     * @param response 响应对象
     */
    private fun sendResponseToWeb(response: WebResponse) {
        try {
            val responseJson = json.encodeToString(response)
            Timber.d("返回响应给Web: $responseJson")
            
            // 必须在主线程执行evaluateJavascript
            webView.post {
                webView.evaluateJavascript(
                    "window.onNativeResponse && window.onNativeResponse($responseJson)",
                    null
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "发送响应失败")
        }
    }
    
    /**
     * 获取接口版本（可选，用于版本兼容性检查）
     */
    @JavascriptInterface
    fun getInterfaceVersion(): String {
        return "1.0.0"
    }
    
    /**
     * 检查接口是否就绪（可选，Web端可用于检测）
     */
    @JavascriptInterface
    fun isReady(): Boolean {
        return true
    }
}

