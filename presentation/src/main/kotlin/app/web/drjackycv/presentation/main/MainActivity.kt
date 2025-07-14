package app.web.drjackycv.presentation.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.web.drjackycv.domain.extension.allowReads
import app.web.drjackycv.presentation.R
import app.web.drjackycv.presentation.base.navigation.MyAppState
import app.web.drjackycv.presentation.base.navigation.MyNavHost
import app.web.drjackycv.presentation.base.navigation.rememberMyAppState
import app.web.drjackycv.presentation.datastore.DataStoreManager
import app.web.drjackycv.presentation.extension.collectIn
import app.web.drjackycv.data.command.PermissionRequestHandler
import app.web.drjackycv.data.command.PermissionService
import coil.annotation.ExperimentalCoilApi
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import timber.log.Timber
import javax.inject.Inject
import com.devbrackets.rive.components.ExampleAnimation
import com.devbrackets.rive.components.ExampleAnimationType
import com.devbrackets.rive.components.AnimationTrigger
import androidx.compose.runtime.remember
import com.devbrackets.rive.sample.SimpleExample
import com.devbrackets.rive.ui.theme.RiveSampleTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.compose.rememberNavController
import app.web.drjackycv.presentation.mainpage.MainPageNavHost
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import app.web.drjackycv.presentation.base.theme.BaseTheme

@ExperimentalCoilApi
@ExperimentalComposeUiApi
@ExperimentalAnimationGraphicsApi
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    object ThemeState {
        var darkModeState: MutableState<Boolean> = mutableStateOf(false)
    }

    private var uiStateJob: Job? = null
    private var startTime: Long = 0L

    @Inject
    lateinit var dataStoreManager: DataStoreManager
    
    @Inject
    lateinit var permissionRequestHandler: PermissionRequestHandler
    
    @Inject
    lateinit var permissionService: PermissionService

    override fun onCreate(savedInstanceState: Bundle?) {
        startTime = System.currentTimeMillis()
        super.onCreate(savedInstanceState)
        
        // 启用全屏显示
        enableFullScreen()
        
        // 初始化权限请求处理器
        initializePermissionHandler()

        setContent {
            val navController = rememberNavController()
            val darkMode by dataStoreManager.isDarkMode.collectAsState(initial = true)
            BaseTheme(darkTheme = darkMode) {
                Surface {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MainPageNavHost(navController = navController)
                    }
                }
            }
        }
        
        // 监听权限状态，如果有缺失权限且用户未主动请求过，则提示用户
        observePermissionStates()
    }

    private fun setupInitialTheme() {
        try {
            runBlocking {
                val isDarkMode = dataStoreManager.isDarkMode.first()
                val mode = if (isDarkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
                AppCompatDelegate.setDefaultNightMode(mode)
                ThemeState.darkModeState.value = isDarkMode
            }
        } catch (e: Exception) {
            Timber.e(e, "设置初始主题失败")
            // 使用默认的亮色主题
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            ThemeState.darkModeState.value = false
        }
    }

    private fun setupBackPress() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finish()
            }
        })
        
        // 记录启动耗时
        val endTime = System.currentTimeMillis()
        Timber.d("Activity创建耗时: ${endTime - startTime}ms")
    }

    private fun enableFullScreen() {
        // 启用edge-to-edge显示
        enableEdgeToEdge()
        
        // 隐藏状态栏和导航栏
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        
        windowInsetsController.apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        
        // 保持屏幕常亮
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onResume() {
        super.onResume()
        // 确保从后台返回时保持全屏模式
        enableFullScreen()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            // 当窗口获得焦点时重新启用全屏模式
            enableFullScreen()
        }
    }

    private fun setupContent() {
        setContent {
            val darkMode by dataStoreManager.isDarkMode.collectAsStateWithLifecycle(
                initialValue = ThemeState.darkModeState.value
            )
            
            val appState = rememberMyAppState()

            MyNavHost(
                navController = appState.navController,
                themeFAB = {
                    FloatingActionButton(
                        onClick = { setNightMode(darkMode.not()) },
                        content = {
                            Icon(
                                painter = painterResource(
                                    id = if (darkMode) R.drawable.ic_mode_night_no_black 
                                    else R.drawable.ic_mode_night_yes_black
                                ),
                                contentDescription = "切换主题",
                                tint = Color.Black
                            )
                        }
                    )
                },
                onNavigateToDestination = { destination, route ->
                    appState.navigate(destination, route)
                },
                onBackClick = { appState.onBackClick() }
            )
        }
    }

    private fun observeThemeChanges() {
        lifecycleScope.launchWhenStarted {
            dataStoreManager.isDarkMode.collectIn(this@MainActivity) { isDark ->
                val mode = if (isDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
                if (AppCompatDelegate.getDefaultNightMode() != mode) {
                    AppCompatDelegate.setDefaultNightMode(mode)
                }
            }
        }
    }

    private fun setNightMode(isDark: Boolean) {
        allowReads {
            uiStateJob?.cancel()
            uiStateJob = lifecycleScope.launch {
                try {
                    dataStoreManager.setDarkMode(isDark)
                    ThemeState.darkModeState.value = isDark
                } catch (e: Exception) {
                    Timber.e(e, "设置夜间模式失败")
                }
            }
        }
    }

    override fun onStop() {
        uiStateJob?.cancel()
        super.onStop()
    }

    /**
     * 初始化权限请求处理器
     */
    private fun initializePermissionHandler() {
        // 初始化权限请求处理器
        permissionRequestHandler.initialize(this)
        
        Timber.d("🔐 权限请求处理器已初始化")
    }
    
    /**
     * 监听权限状态变化
     */
    private fun observePermissionStates() {
        lifecycleScope.launch {
            // 监听权限检查状态
            permissionService.permissionCheckState.collect { state ->
                when (state) {
                    is PermissionService.PermissionCheckState.Completed -> {
                        val missingPermissions = permissionService.missingPermissions.value
                        if (missingPermissions.isNotEmpty()) {
                            // 延迟一段时间后检查是否需要主动请求权限
                            // 这里可以根据需要决定是否主动弹出权限请求
                            Timber.i("💡 发现缺失权限: ${missingPermissions.joinToString(", ")}")
                            Timber.i("🔔 应用将在用户使用相关功能时自动请求权限")
                        }
                    }
                    else -> { /* 其他状态不需要特殊处理 */ }
                }
            }
        }
    }

    override fun onDestroy() {
        if (isTaskRoot && isFinishing) {
            finishAfterTransition()
        }
        super.onDestroy()
    }
}