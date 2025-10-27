package app.web.drjackycv.presentation.webview

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.web.drjackycv.presentation.auth.UserDataManager
import app.web.drjackycv.presentation.webview.commands.GetDeviceInfoExecutor
import app.web.drjackycv.presentation.webview.commands.SaveTokenExecutor

/**
 * WebView框架测试页面
 * 
 * 提供一个可视化的界面来测试不同的WebView配置和命令
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebViewTestScreen(
    userDataManager: UserDataManager,
    getDeviceInfoExecutor: GetDeviceInfoExecutor,
    onBackClick: () -> Unit
) {
    var showWebView by remember { mutableStateOf(false) }
    var selectedConfig by remember { mutableStateOf<TestConfig?>(null) }
    
    // 创建SaveTokenExecutor
    val saveTokenExecutor = remember { SaveTokenExecutor(userDataManager) }
    
    // 创建通用命令处理器
    val commandHandler = remember(saveTokenExecutor, getDeviceInfoExecutor) {
        CommandHandlerBuilder()
            .register("saveToken", saveTokenExecutor)
            .register("getDeviceInfo", getDeviceInfoExecutor)
            .build()
    }
    
    if (showWebView && selectedConfig != null) {
        // 显示WebView
        UniversalWebViewScreen(
            config = selectedConfig!!.config,
            commandHandler = commandHandler,
            onBackClick = {
                showWebView = false
                selectedConfig = null
            }
        )
    } else {
        // 显示测试选项
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("WebView框架测试") },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 标题
                Text(
                    text = "选择要测试的WebView页面",
                    style = MaterialTheme.typography.headlineSmall
                )
                
                // 预定义配置测试
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "预定义页面",
                            style = MaterialTheme.typography.titleMedium
                        )
                        
                        TestConfigButton(
                            title = "登录页面",
                            description = "测试登录页面和saveToken命令",
                            onClick = {
                                selectedConfig = TestConfig(
                                    name = "登录页面",
                                    config = WebViewConfigs.login()
                                )
                                showWebView = true
                            }
                        )
                        
                        TestConfigButton(
                            title = "注册页面",
                            description = "测试注册页面",
                            onClick = {
                                selectedConfig = TestConfig(
                                    name = "注册页面",
                                    config = WebViewConfigs.register()
                                )
                                showWebView = true
                            }
                        )
                        
                        TestConfigButton(
                            title = "个人资料",
                            description = "测试个人资料页面",
                            onClick = {
                                selectedConfig = TestConfig(
                                    name = "个人资料",
                                    config = WebViewConfigs.profile()
                                )
                                showWebView = true
                            }
                        )
                        
                        TestConfigButton(
                            title = "帮助页面",
                            description = "测试帮助中心",
                            onClick = {
                                selectedConfig = TestConfig(
                                    name = "帮助页面",
                                    config = WebViewConfigs.help()
                                )
                                showWebView = true
                            }
                        )
                    }
                }
                
                // 本地测试HTML
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "本地测试",
                            style = MaterialTheme.typography.titleMedium
                        )
                        
                        Text(
                            text = "使用本地HTML文件测试命令功能",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        
                        TestConfigButton(
                            title = "本地测试页面",
                            description = "加载assets/test_webview.html",
                            onClick = {
                                selectedConfig = TestConfig(
                                    name = "本地测试",
                                    config = WebViewConfig(
                                        url = "file:///android_asset/test_webview.html",
                                        title = "本地测试",
                                        allowedDomains = emptyList(),
                                        showToolbar = true,
                                        showBackButton = true
                                    )
                                )
                                showWebView = true
                            }
                        )
                    }
                }
                
                // 自定义URL测试
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "自定义URL",
                            style = MaterialTheme.typography.titleMedium
                        )
                        
                        var customUrl by remember { mutableStateOf("") }
                        
                        OutlinedTextField(
                            value = customUrl,
                            onValueChange = { customUrl = it },
                            label = { Text("输入URL") },
                            placeholder = { Text("https://robottest.huakefuture.com/#/login") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        Button(
                            onClick = {
                                if (customUrl.isNotBlank()) {
                                    selectedConfig = TestConfig(
                                        name = "自定义",
                                        config = WebViewConfigs.custom(
                                            url = customUrl,
                                            title = "自定义页面"
                                        )
                                    )
                                    showWebView = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("加载自定义URL")
                        }
                    }
                }
                
                // 说明信息
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "💡 测试提示",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "• 确保Web页面已正确集成AndroidBridge接口",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "• 使用Chrome远程调试查看Web端日志",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "• 查看Logcat搜索'WebView'关键字",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "• 本地测试页面路径: app/src/main/assets/test_webview.html",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

/**
 * 测试配置数据类
 */
private data class TestConfig(
    val name: String,
    val config: WebViewConfig
)

/**
 * 测试配置按钮
 */
@Composable
private fun TestConfigButton(
    title: String,
    description: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

