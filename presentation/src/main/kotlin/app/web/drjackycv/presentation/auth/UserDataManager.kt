package app.web.drjackycv.presentation.auth

import app.web.drjackycv.presentation.datastore.DataStoreManager
import app.web.drjackycv.presentation.base.preference.Settings
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 用户数据管理器
 */
@Singleton
class UserDataManager @Inject constructor(
    private val dataStoreManager: DataStoreManager
) {
    
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * 保存用户数据到本地存储
     */
    suspend fun saveUserData(user: User) {
        try {
            Timber.d("🔐 开始保存用户数据: username=${user.username}, loginTime=${user.loginTime}, token=${if (user.token.isNullOrEmpty()) "空" else "已设置"}")
            
            // 保存到DataStore
            dataStoreManager.dataStore.edit { preferences ->
                preferences[Settings.USER_ID] = user.id
                preferences[Settings.USER_NAME] = user.username
                preferences[Settings.USER_EMAIL] = user.email
                preferences[Settings.USER_AVATAR_URL] = user.avatar ?: ""
                preferences[Settings.USER_TOKEN] = user.token ?: ""
                preferences[Settings.USER_REFRESH_TOKEN] = user.refreshToken ?: ""
                preferences[Settings.USER_LOGIN_TIME] = user.loginTime
                preferences[Settings.IS_USER_LOGGED_IN] = true
            }
            
            // 验证保存是否成功
            val savedLoginTime = dataStoreManager.dataStore.data.first()[Settings.USER_LOGIN_TIME]
            val savedToken = dataStoreManager.dataStore.data.first()[Settings.USER_TOKEN]
            Timber.d("✅ 用户数据已保存: username=${user.username}, savedLoginTime=$savedLoginTime, savedToken=${if (savedToken.isNullOrEmpty()) "空" else "已设置"}")
        } catch (e: Exception) {
            Timber.e(e, "❌ 保存用户数据失败")
            throw e
        }
    }

    /**
     * 从本地存储获取用户数据
     */
    suspend fun getUserData(): User? {
        return try {
            val preferences = dataStoreManager.dataStore.data.first()
            
            val isLoggedIn = preferences[Settings.IS_USER_LOGGED_IN] ?: false
            Timber.d("🔍 读取用户数据: isLoggedIn=$isLoggedIn")
            
            if (!isLoggedIn) {
                Timber.w("⚠️ 用户未登录")
                return null
            }
            
            val userId = preferences[Settings.USER_ID] ?: run {
                Timber.w("⚠️ USER_ID为空")
                return null
            }
            val username = preferences[Settings.USER_NAME] ?: run {
                Timber.w("⚠️ USER_NAME为空")
                return null
            }
            val email = preferences[Settings.USER_EMAIL] ?: ""
            val avatar = preferences[Settings.USER_AVATAR_URL]?.takeIf { it.isNotEmpty() }
            val token = preferences[Settings.USER_TOKEN]?.takeIf { it.isNotEmpty() }
            val refreshToken = preferences[Settings.USER_REFRESH_TOKEN]?.takeIf { it.isNotEmpty() }
            val loginTime = preferences[Settings.USER_LOGIN_TIME]
            
            Timber.d("🔍 读取到的数据: userId=$userId, username=$username, token=${if (token.isNullOrEmpty()) "空" else "已设置"}, loginTime=$loginTime")
            
            if (loginTime == null) {
                Timber.e("❌ USER_LOGIN_TIME为空，这是严重错误！登录时间必须被保存。")
                // 如果登录时间为空，说明数据不完整，返回null
                return null
            }
            
            val finalLoginTime = loginTime
            
            User(
                id = userId,
                username = username,
                email = email,
                avatar = avatar,
                token = token,
                refreshToken = refreshToken,
                loginTime = finalLoginTime
            )
        } catch (e: Exception) {
            Timber.e(e, "❌ 获取用户数据失败")
            null
        }
    }

    /**
     * 清除用户数据
     */
    suspend fun clearUserData() {
        try {
            dataStoreManager.dataStore.edit { preferences ->
                preferences.remove(Settings.USER_ID)
                preferences.remove(Settings.USER_NAME)
                preferences.remove(Settings.USER_EMAIL)
                preferences.remove(Settings.USER_AVATAR_URL)
                preferences.remove(Settings.USER_TOKEN)
                preferences.remove(Settings.USER_REFRESH_TOKEN)
                preferences.remove(Settings.USER_LOGIN_TIME)
                preferences[Settings.IS_USER_LOGGED_IN] = false
            }
            
            Timber.d("用户数据已清除")
        } catch (e: Exception) {
            Timber.e(e, "清除用户数据失败")
            throw e
        }
    }

    /**
     * 检查用户是否已登录
     */
    suspend fun isUserLoggedIn(): Boolean {
        return try {
            val preferences = dataStoreManager.dataStore.data.first()
            preferences[Settings.IS_USER_LOGGED_IN] ?: false
        } catch (e: Exception) {
            Timber.e(e, "检查登录状态失败")
            false
        }
    }

    /**
     * 更新用户token
     * 
     * @param token 新的token
     * @param refreshToken 新的refreshToken（可选）
     * @param updateLoginTime 是否更新登录时间，默认为true（每次更新token都视为重新登录）
     */
    suspend fun updateUserToken(
        token: String, 
        refreshToken: String? = null,
        updateLoginTime: Boolean = true
    ) {
        try {
            dataStoreManager.dataStore.edit { preferences ->
                preferences[Settings.USER_TOKEN] = token
                refreshToken?.let { preferences[Settings.USER_REFRESH_TOKEN] = it }
                // 更新token时，同时更新登录时间（视为重新登录）
                if (updateLoginTime) {
                    preferences[Settings.USER_LOGIN_TIME] = System.currentTimeMillis()
                    Timber.d("更新token时同时更新登录时间")
                }
            }
            
            Timber.d("用户token已更新")
        } catch (e: Exception) {
            Timber.e(e, "更新用户token失败")
            throw e
        }
    }

    /**
     * 观察登录状态变化
     */
    fun observeLoginState(): Flow<Boolean> {
        return dataStoreManager.dataStore.data.map { preferences ->
            preferences[Settings.IS_USER_LOGGED_IN] ?: false
        }
    }

    /**
     * 获取用户token
     */
    suspend fun getUserToken(): String? {
        return try {
            val preferences = dataStoreManager.dataStore.data.first()
            preferences[Settings.USER_TOKEN]?.takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            Timber.e(e, "获取用户token失败")
            null
        }
    }

    /**
     * 获取用户刷新token
     */
    suspend fun getUserRefreshToken(): String? {
        return try {
            val preferences = dataStoreManager.dataStore.data.first()
            preferences[Settings.USER_REFRESH_TOKEN]?.takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            Timber.e(e, "获取用户刷新token失败")
            null
        }
    }
}
