package app.web.drjackycv.presentation.auth

import kotlinx.coroutines.flow.Flow

/**
 * 认证Repository接口
 */
interface AuthRepository {
    /**
     * 保存用户数据到本地存储
     */
    suspend fun saveUser(user: User)
    
    /**
     * 从本地存储获取当前用户
     */
    suspend fun getCurrentUser(): User?
    
    /**
     * 清除用户数据
     */
    suspend fun clearUser()
    
    /**
     * 刷新用户token
     */
    suspend fun refreshToken(): String?
    
    /**
     * 观察认证状态变化
     */
    fun observeAuthState(): Flow<AuthState>
    
    /**
     * 检查用户是否已登录
     */
    suspend fun isUserLoggedIn(): Boolean
    
    /**
     * 验证token有效性
     */
    suspend fun validateToken(token: String): Boolean
}
