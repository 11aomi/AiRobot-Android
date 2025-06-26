package app.web.drjackycv.domain.chat.repository

import app.web.drjackycv.domain.chat.entity.Platform
import app.web.drjackycv.domain.chat.entity.ThemeSetting

/**
 * 设置仓库接口
 * 定义应用设置相关的操作
 */
interface SettingRepository {
    /**
     * 获取平台配置列表
     * @return 平台列表
     */
    suspend fun fetchPlatforms(): List<Platform>

    /**
     * 获取主题设置
     * @return 主题设置
     */
    suspend fun fetchThemes(): ThemeSetting

    /**
     * 更新平台配置
     * @param platforms 平台配置列表
     */
    suspend fun updatePlatforms(platforms: List<Platform>)

    /**
     * 更新主题设置
     * @param themeSetting 主题设置
     */
    suspend fun updateThemes(themeSetting: ThemeSetting)
}

