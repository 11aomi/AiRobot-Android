package app.web.drjackycv.presentation.webview

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import app.web.drjackycv.presentation.auth.UserDataManager
import app.web.drjackycv.presentation.auth.AuthRoute
import app.web.drjackycv.presentation.mainpage.MainPageRoute
import app.web.drjackycv.presentation.webview.commands.*
import kotlinx.serialization.json.jsonPrimitive
import timber.log.Timber

/**
 * Token验证Screen
 * 
 * 在应用启动时验证用户token的有效性，根据验证结果进行路由：
 * - 有效 → 导航到首页
 * - 无效 → 导航到登录页
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokenValidationScreen(
    navController: NavController,
    userDataManager: UserDataManager,
    getDeviceInfoExecutor: GetDeviceInfoExecutor
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    var isValidating by remember { mutableStateOf(true) }
    var validationMessage by remember { mutableStateOf("正在验证Token...") }
    
    // 创建命令处理器
    val commandHandler = remember(userDataManager) {
        CommandHandlerBuilder()
            .register("validateToken", ValidateTokenExecutor(userDataManager))
            .register("getToken", GetTokenExecutor(userDataManager))
            .register("getDeviceInfo", getDeviceInfoExecutor)
            .build()
    }
    
    // 启动时验证Token
    LaunchedEffect(Unit) {
        try {
            Timber.d("开始验证Token...")
            validationMessage = "正在验证Token..."
            
            // 创建验证命令
            val validateCommand = WebCommand(
                cmd = "validateToken",
                data = kotlinx.serialization.json.buildJsonObject {}
            )
            
            // 执行验证命令
            val response = commandHandler.handleCommand(validateCommand)
            
            // 处理验证结果
            if (response.code == 1) {
                val isValid = response.data["isValid"]?.jsonPrimitive?.content?.toBoolean() ?: false
                
                if (isValid) {
                    Timber.d("Token验证成功，导航到首页")
                    validationMessage = "Token有效，正在跳转..."
                    
                    // 延迟一小段时间显示消息
                    kotlinx.coroutines.delay(500)
                    
                    // 导航到首页
                    navController.navigate(MainPageRoute.Home.route) {
                        // 清除导航栈，避免返回验证页面
                        popUpTo(0) { inclusive = true }
                    }
                } else {
                    Timber.w("Token验证失败，导航到登录页")
                    validationMessage = "Token无效，正在跳转到登录页..."
                    
                    // 延迟一小段时间显示消息
                    kotlinx.coroutines.delay(500)
                    
                    // 导航到登录页
                    navController.navigate(AuthRoute.WEBVIEW_LOGIN) {
                        // 清除导航栈，避免返回验证页面
                        popUpTo(0) { inclusive = true }
                    }
                }
            } else {
                // 验证命令执行失败，导航到登录页
                Timber.e("Token验证命令执行失败: ${response.message}")
                validationMessage = "验证失败，正在跳转到登录页..."
                
                kotlinx.coroutines.delay(500)
                
                navController.navigate(AuthRoute.WEBVIEW_LOGIN) {
                    popUpTo(0) { inclusive = true }
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Token验证异常")
            validationMessage = "验证异常，正在跳转到登录页..."
            
            kotlinx.coroutines.delay(500)
            
            // 异常情况下导航到登录页
            navController.navigate(AuthRoute.WEBVIEW_LOGIN) {
                popUpTo(0) { inclusive = true }
            }
        } finally {
            isValidating = false
        }
    }
    
    // 显示验证界面
    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isValidating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(48.dp)
                    )
                }
                
                Text(
                    text = validationMessage,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

