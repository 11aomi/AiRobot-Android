package app.web.drjackycv.data.chat.repository

import app.web.drjackycv.domain.chat.entity.ApiType
import app.web.drjackycv.domain.chat.entity.DynamicTheme
import app.web.drjackycv.domain.chat.entity.ThemeMode
import app.web.drjackycv.domain.chat.repository.SettingDataSource
import app.web.drjackycv.domain.repository.LocalSettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class SettingDataSourceImpl @Inject constructor(
    private val localSettingsRepository: LocalSettingsRepository
) : SettingDataSource {
    
    // API设置键名常量
    private object Keys {
        fun statusKey(apiType: ApiType) = "${apiType.name.lowercase()}_status"
        fun urlKey(apiType: ApiType) = "${apiType.name.lowercase()}_url"
        fun tokenKey(apiType: ApiType) = "${apiType.name.lowercase()}_token"
        fun modelKey(apiType: ApiType) = "${apiType.name.lowercase()}_model"
        fun temperatureKey(apiType: ApiType) = "${apiType.name.lowercase()}_temperature"
        fun topPKey(apiType: ApiType) = "${apiType.name.lowercase()}_top_p"
        fun systemPromptKey(apiType: ApiType) = "${apiType.name.lowercase()}_system_prompt"
        
        const val DYNAMIC_MODE = "dynamic_mode"
        const val THEME_MODE = "theme_mode"
    }

    override suspend fun updateDynamicTheme(theme: DynamicTheme) {
        localSettingsRepository.setIntSetting(Keys.DYNAMIC_MODE, theme.ordinal)
    }

    override suspend fun updateThemeMode(themeMode: ThemeMode) {
        localSettingsRepository.setIntSetting(Keys.THEME_MODE, themeMode.ordinal)
    }

    override suspend fun updateStatus(apiType: ApiType, status: Boolean) {
        localSettingsRepository.setBooleanSetting(Keys.statusKey(apiType), status)
    }

    override suspend fun updateAPIUrl(apiType: ApiType, url: String) {
        localSettingsRepository.setStringSetting(Keys.urlKey(apiType), url)
    }

    override suspend fun updateToken(apiType: ApiType, token: String) {
        localSettingsRepository.setStringSetting(Keys.tokenKey(apiType), token)
    }

    override suspend fun updateModel(apiType: ApiType, model: String) {
        localSettingsRepository.setStringSetting(Keys.modelKey(apiType), model)
    }

    override suspend fun updateTemperature(apiType: ApiType, temperature: Float) {
        localSettingsRepository.setStringSetting(Keys.temperatureKey(apiType), temperature.toString())
    }

    override suspend fun updateTopP(apiType: ApiType, topP: Float) {
        localSettingsRepository.setStringSetting(Keys.topPKey(apiType), topP.toString())
    }

    override suspend fun updateSystemPrompt(apiType: ApiType, prompt: String) {
        localSettingsRepository.setStringSetting(Keys.systemPromptKey(apiType), prompt)
    }

    override suspend fun getDynamicTheme(): DynamicTheme? {
        return try {
            val mode = localSettingsRepository.getIntSetting(Keys.DYNAMIC_MODE, -1).first()
            if (mode == -1) null else DynamicTheme.getByValue(mode)
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun getThemeMode(): ThemeMode? {
        return try {
            val mode = localSettingsRepository.getIntSetting(Keys.THEME_MODE, -1).first()
            if (mode == -1) null else ThemeMode.getByValue(mode)
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun getStatus(apiType: ApiType): Boolean? {
        return try {
            val hasValue = localSettingsRepository.getStringSetting(Keys.statusKey(apiType), "").first()
            if (hasValue.isEmpty()) null else localSettingsRepository.getBooleanSetting(Keys.statusKey(apiType), false).first()
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun getAPIUrl(apiType: ApiType): String? {
        return try {
            val value = localSettingsRepository.getStringSetting(Keys.urlKey(apiType), "").first()
            if (value.isEmpty()) null else value
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun getToken(apiType: ApiType): String? {
        return try {
            val value = localSettingsRepository.getStringSetting(Keys.tokenKey(apiType), "").first()
            if (value.isEmpty()) null else value
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun getModel(apiType: ApiType): String? {
        return try {
            val value = localSettingsRepository.getStringSetting(Keys.modelKey(apiType), "").first()
            if (value.isEmpty()) null else value
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun getTemperature(apiType: ApiType): Float? {
        return try {
            val value = localSettingsRepository.getStringSetting(Keys.temperatureKey(apiType), "").first()
            if (value.isEmpty()) null else value.toFloatOrNull()
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun getTopP(apiType: ApiType): Float? {
        return try {
            val value = localSettingsRepository.getStringSetting(Keys.topPKey(apiType), "").first()
            if (value.isEmpty()) null else value.toFloatOrNull()
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun getSystemPrompt(apiType: ApiType): String? {
        return try {
            val value = localSettingsRepository.getStringSetting(Keys.systemPromptKey(apiType), "").first()
            if (value.isEmpty()) null else value
        } catch (e: Exception) {
            null
        }
    }
}
