package app.web.drjackycv.presentation.auth

import app.web.drjackycv.presentation.datastore.DataStoreManager
import app.web.drjackycv.presentation.base.preference.Settings
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import android.util.Base64
import kotlinx.serialization.json.jsonPrimitive
import java.nio.charset.StandardCharsets

/**
 * 用户数据管理器
 */
@Singleton
class UserDataManager @Inject constructor(
    private val dataStoreManager: DataStoreManager
) {
    
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * 从 JWT token 中提取过期时间（exp 字段）
     * 
     * JWT 格式：header.payload.signature
     * payload 是 base64 编码的 JSON，通常包含 exp 字段（Unix 时间戳，秒）
     * 
     * @param token JWT token 字符串
     * @return 过期时间（Unix 时间戳，秒），如果解析失败或没有 exp 字段则返回 null
     */
    private fun extractExpireTimeFromJwt(token: String): Long? {
        return try {
            // JWT 由三部分组成，用 . 分隔
            val parts = token.split(".")
            if (parts.size != 3) {
                Timber.d("🔍 JWT token 格式不正确，不是标准 JWT")
                return null
            }
            
            // 解析 payload（第二部分）
            val payload = parts[1]
            
            // Base64 解码（需要处理 URL-safe base64）
            val decodedBytes = try {
                Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            } catch (e: Exception) {
                // 如果 URL-safe 解码失败，尝试标准 base64
                Base64.decode(payload, Base64.DEFAULT)
            }
            
            val payloadJson = String(decodedBytes, StandardCharsets.UTF_8)
            val payloadObj = json.parseToJsonElement(payloadJson).jsonObject
            
            // 提取 exp 字段（通常是数字，表示秒级时间戳）
            val expValue = payloadObj["exp"]
            if (expValue != null) {
                val exp = expValue.jsonPrimitive.content.toLongOrNull()
                if (exp != null) {
                    Timber.d("🔍 从 JWT token 中提取到过期时间: $exp (${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(exp * 1000))})")
                    return exp
                }
            }
            
            Timber.d("🔍 JWT token payload 中没有 exp 字段")
            null
        } catch (e: Exception) {
            Timber.w(e, "🔍 解析 JWT token 过期时间失败，可能不是 JWT 格式")
            null
        }
    }

    /**
     * 保存用户数据到本地存储
     */
    suspend fun saveUserData(user: User) {
        try {
            Timber.d("🔐 开始保存用户数据: username=${user.username}, loginTime=${user.loginTime}, token=${if (user.token.isNullOrEmpty()) "空" else "已设置"}")
            
            // 如果用户没有提供 tokenExpireTime，但提供了 token，尝试从 JWT token 中提取过期时间
            var tokenExpireTime = user.tokenExpireTime
            if (tokenExpireTime == null && !user.token.isNullOrEmpty()) {
                try {
                    tokenExpireTime = extractExpireTimeFromJwt(user.token)
                    if (tokenExpireTime != null) {
                        Timber.d("🔐 从 JWT token 中成功提取过期时间: $tokenExpireTime")
                    } else {
                        Timber.d("🔐 JWT token 中没有 exp 字段或提取失败，将使用默认的登录时间判断")
                    }
                } catch (e: Exception) {
                    Timber.w(e, "🔐 从 JWT token 中提取过期时间失败，将使用默认的登录时间判断")
                    tokenExpireTime = null
                }
            }
            
            // 保存到DataStore
            dataStoreManager.dataStore.edit { preferences ->
                preferences[Settings.USER_ID] = user.id
                preferences[Settings.USER_NAME] = user.username
                preferences[Settings.USER_EMAIL] = user.email
                preferences[Settings.USER_AVATAR_URL] = user.avatar ?: ""
                preferences[Settings.USER_TOKEN] = user.token ?: ""
                preferences[Settings.USER_REFRESH_TOKEN] = user.refreshToken ?: ""
                preferences[Settings.USER_LOGIN_TIME] = user.loginTime
                // 保存 token 过期时间（如果有则保存实际值，否则保存 0 表示未设置）
                if (tokenExpireTime != null) {
                    preferences[Settings.USER_TOKEN_EXPIRE_TIME] = tokenExpireTime
                    Timber.d("🔐 保存 token 过期时间: $tokenExpireTime")
                } else {
                    // 如果没有过期时间，保存 0 表示未设置（保持字段存在，确保数据结构完整性）
                    preferences[Settings.USER_TOKEN_EXPIRE_TIME] = 0L
                    Timber.d("🔐 未设置 token 过期时间，保存为 0，将使用登录时间判断")
                }
                // 重要：确保登录状态被设置为 true
                preferences[Settings.IS_USER_LOGGED_IN] = true
                Timber.d("🔐 已设置登录状态为 true")
            }
            
            // 验证保存是否成功
            val savedLoginTime = dataStoreManager.dataStore.data.first()[Settings.USER_LOGIN_TIME]
            val savedToken = dataStoreManager.dataStore.data.first()[Settings.USER_TOKEN]
            val savedExpireTime = dataStoreManager.dataStore.data.first()[Settings.USER_TOKEN_EXPIRE_TIME]
            val isLoggedIn = dataStoreManager.dataStore.data.first()[Settings.IS_USER_LOGGED_IN] ?: false
            val expireTimeDisplay = savedExpireTime?.let { 
                if (it > 0) {
                    "$it (${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(it * 1000))})"
                } else {
                    "未设置(0)"
                }
            } ?: "未设置(null)"
            Timber.d("✅ 用户数据已保存: username=${user.username}, savedLoginTime=$savedLoginTime, savedToken=${if (savedToken.isNullOrEmpty()) "空" else "已设置"}, savedExpireTime=$expireTimeDisplay, isLoggedIn=$isLoggedIn")
            
            // 验证关键数据是否保存成功
            if (savedLoginTime == null) {
                Timber.e("❌ 验证失败: USER_LOGIN_TIME 为空")
                throw IllegalStateException("登录时间保存失败")
            }
            if (!isLoggedIn) {
                Timber.e("❌ 验证失败: IS_USER_LOGGED_IN 为 false")
                throw IllegalStateException("登录状态保存失败")
            }
        } catch (e: Exception) {
            Timber.e(e, "❌ 保存用户数据失败: ${e.message}")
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
            // 读取 token 过期时间，如果为 0 或 null，则视为未设置
            val rawExpireTime = preferences[Settings.USER_TOKEN_EXPIRE_TIME]
            val tokenExpireTime = rawExpireTime?.takeIf { it > 0 }
            
            val expireTimeDisplay = rawExpireTime?.let { 
                if (it > 0) {
                    "$it (${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(it * 1000))})"
                } else {
                    "未设置(0)"
                }
            } ?: "未设置(null)"
            Timber.d("🔍 读取到的数据: userId=$userId, username=$username, token=${if (token.isNullOrEmpty()) "空" else "已设置"}, loginTime=$loginTime, tokenExpireTime=$expireTimeDisplay")
            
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
                loginTime = finalLoginTime,
                tokenExpireTime = tokenExpireTime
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
                preferences.remove(Settings.USER_TOKEN_EXPIRE_TIME)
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

    /**
     * 获取 token 过期时间
     * 
     * @return token 过期时间（Unix 时间戳，秒），如果未设置（为 0 或 null）则返回 null
     */
    suspend fun getTokenExpireTime(): Long? {
        return try {
            val preferences = dataStoreManager.dataStore.data.first()
            preferences[Settings.USER_TOKEN_EXPIRE_TIME]?.takeIf { it > 0 }
        } catch (e: Exception) {
            Timber.e(e, "获取 token 过期时间失败")
            null
        }
    }
}
