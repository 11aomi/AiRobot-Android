package app.web.drjackycv.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * 认证ViewModel
 */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val userDataManager: UserDataManager
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        // 检查本地是否有已保存的用户信息
        checkSavedUser()
    }

    /**
     * 处理登录成功
     */
    fun handleLoginSuccess(user: User) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _errorMessage.value = null
                
                // 确保登录时间已记录（如果未记录，使用当前时间）
                val userWithLoginTime = if (user.loginTime == 0L) {
                    user.copy(loginTime = System.currentTimeMillis())
                } else {
                    user
                }
                
                // 保存用户数据到本地存储（包含登录时间）
                userDataManager.saveUserData(userWithLoginTime)
                
                Timber.d("用户登录成功: ${userWithLoginTime.username}, 登录时间: ${userWithLoginTime.loginTime}")
                
                _authState.value = AuthState.Authenticated(userWithLoginTime)
            } catch (e: Exception) {
                Timber.e(e, "保存用户数据失败")
                _errorMessage.value = "保存用户数据失败: ${e.message}"
                _authState.value = AuthState.Error("保存用户数据失败")
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * 处理登录错误
     */
    fun handleLoginError(error: String) {
        _errorMessage.value = error
        _authState.value = AuthState.Error(error)
        _isLoading.value = false
        Timber.e("登录失败: $error")
    }

    /**
     * 登出
     */
    fun logout() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                
                // 清除本地用户数据
                userDataManager.clearUserData()
                
                _authState.value = AuthState.Unauthenticated
                _errorMessage.value = null
                Timber.d("用户已登出")
            } catch (e: Exception) {
                Timber.e(e, "登出失败")
                _errorMessage.value = "登出失败: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * 刷新用户信息
     */
    fun refreshUserInfo() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                
                // TODO: 从服务器刷新用户信息
                // val refreshedUser = refreshUserFromServer()
                // if (refreshedUser != null) {
                //     _authState.value = AuthState.Authenticated(refreshedUser)
                // }
                
            } catch (e: Exception) {
                Timber.e(e, "刷新用户信息失败")
                _errorMessage.value = "刷新用户信息失败: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * 清除错误信息
     */
    fun clearError() {
        _errorMessage.value = null
    }

    /**
     * 检查本地保存的用户信息
     */
    private fun checkSavedUser() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                
                // 从本地存储读取用户信息
                val savedUser = userDataManager.getUserData()
                if (savedUser != null) {
                    _authState.value = AuthState.Authenticated(savedUser)
                    Timber.d("从本地存储恢复用户信息: ${savedUser.username}")
                } else {
                    _authState.value = AuthState.Unauthenticated
                }
            } catch (e: Exception) {
                Timber.e(e, "检查本地用户信息失败")
                _authState.value = AuthState.Unauthenticated
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * 获取当前用户
     */
    fun getCurrentUser(): User? {
        return when (val state = _authState.value) {
            is AuthState.Authenticated -> state.user
            else -> null
        }
    }

    /**
     * 检查是否已登录
     */
    fun isLoggedIn(): Boolean {
        return _authState.value is AuthState.Authenticated
    }
}
