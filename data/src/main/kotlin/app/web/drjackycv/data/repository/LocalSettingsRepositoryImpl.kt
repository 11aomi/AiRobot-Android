package app.web.drjackycv.data.repository

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import app.web.drjackycv.domain.repository.LocalSettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore("app_settings")

@Singleton
class LocalSettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : LocalSettingsRepository {

    private val dataStore = context.settingsDataStore
    
    override suspend fun setBooleanSetting(key: String, value: Boolean) {
        dataStore.edit { preferences ->
            preferences[booleanPreferencesKey(key)] = value
        }
    }

    override suspend fun setStringSetting(key: String, value: String) {
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey(key)] = value
        }
    }

    override suspend fun setIntSetting(key: String, value: Int) {
        dataStore.edit { preferences ->
            preferences[intPreferencesKey(key)] = value
        }
    }

    override fun getBooleanSetting(key: String, defaultValue: Boolean): Flow<Boolean> {
        return dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                preferences[booleanPreferencesKey(key)] ?: defaultValue
            }
    }

    override fun getStringSetting(key: String, defaultValue: String): Flow<String> {
        return dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                preferences[stringPreferencesKey(key)] ?: defaultValue
            }
    }

    override fun getIntSetting(key: String, defaultValue: Int): Flow<Int> {
        return dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                preferences[intPreferencesKey(key)] ?: defaultValue
            }
    }

    override suspend fun saveAllSettings(settings: Map<String, Any>) {
        dataStore.edit { preferences ->
            settings.forEach { (key, value) ->
                when (value) {
                    is Boolean -> preferences[booleanPreferencesKey(key)] = value
                    is String -> preferences[stringPreferencesKey(key)] = value
                    is Int -> preferences[intPreferencesKey(key)] = value
                    is Float -> preferences[floatPreferencesKey(key)] = value
                    is Long -> preferences[longPreferencesKey(key)] = value
                    // 其他类型转换为String存储
                    else -> preferences[stringPreferencesKey(key)] = value.toString()
                }
            }
        }
    }

    override suspend fun getAllSettings(): Map<String, Any> {
        return try {
            dataStore.data.map { preferences ->
                preferences.asMap().mapKeys { it.key.name }.mapValues { it.value }
            }.catch { exception ->
                if (exception is IOException) {
                    emit(emptyMap())
                } else {
                    throw exception
                }
            }.let { flow ->
                // 获取当前值
                var result = emptyMap<String, Any>()
                flow.collect { result = it }
                result
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    override suspend fun clearSetting(key: String) {
        dataStore.edit { preferences ->
            // 尝试清除所有可能的类型
            preferences.remove(booleanPreferencesKey(key))
            preferences.remove(stringPreferencesKey(key))
            preferences.remove(intPreferencesKey(key))
            preferences.remove(floatPreferencesKey(key))
            preferences.remove(longPreferencesKey(key))
        }
    }

    override suspend fun clearAllSettings() {
        dataStore.edit { preferences ->
            preferences.clear()
        }
    }

    override suspend fun exportSettings(): String {
        val settings = getAllSettings()
        return try {
            Json.encodeToString(settings)
        } catch (e: Exception) {
            "{}"
        }
    }

    override suspend fun importSettings(jsonData: String): Result<Boolean> {
        return try {
            val settings = Json.decodeFromString<Map<String, Any>>(jsonData)
            saveAllSettings(settings)
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 本地存储不支持云端同步，返回失败
    override suspend fun syncToCloud(): Result<Boolean> {
        return Result.failure(UnsupportedOperationException("Local repository doesn't support cloud sync"))
    }

    override suspend fun syncFromCloud(): Result<Map<String, Any>> {
        return Result.failure(UnsupportedOperationException("Local repository doesn't support cloud sync"))
    }

    override fun observeSettingChanges(): Flow<Map<String, Any>> {
        return dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                preferences.asMap().mapKeys { it.key.name }.mapValues { it.value }
            }
    }
} 