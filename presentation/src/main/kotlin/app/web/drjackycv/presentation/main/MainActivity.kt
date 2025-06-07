package app.web.drjackycv.presentation.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.FloatingActionButton
import androidx.compose.material.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.web.drjackycv.domain.extension.allowReads
import app.web.drjackycv.presentation.R
import app.web.drjackycv.presentation.base.navigation.MyAppState
import app.web.drjackycv.presentation.base.navigation.MyNavHost
import app.web.drjackycv.presentation.base.navigation.rememberMyAppState
import app.web.drjackycv.presentation.datastore.DataStoreManager
import app.web.drjackycv.presentation.extension.collectIn
import coil.annotation.ExperimentalCoilApi
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import timber.log.Timber
import javax.inject.Inject

@ExperimentalCoilApi
@ExperimentalComposeUiApi
@ExperimentalAnimationGraphicsApi
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    object ThemeState {
        var darkModeState: MutableState<Boolean> = mutableStateOf(false)
    }

    private var uiStateJob: Job? = null

    @Inject
    lateinit var dataStoreManager: DataStoreManager

    override fun onCreate(savedInstanceState: Bundle?) {
        try {
            super.onCreate(savedInstanceState)

            // 设置初始主题
            setupInitialTheme()

            // 设置返回键处理
            setupBackPress()

            // 设置UI
            setupContent()

            // 监听主题变化
            observeThemeChanges()
        } catch (e: Exception) {
            Timber.e(e, "onCreate发生错误")
            throw e
        }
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

    override fun onDestroy() {
        if (isTaskRoot && isFinishing) {
            finishAfterTransition()
        }
        super.onDestroy()
    }
}