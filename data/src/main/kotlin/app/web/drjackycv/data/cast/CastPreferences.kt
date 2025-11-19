package app.web.drjackycv.data.cast

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.castPreferencesDataStore by preferencesDataStore("cast_preferences")

/**
 * 投屏偏好设置存储
 * 用于保存上次成功投屏的设备信息
 */
@Singleton
class CastPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.castPreferencesDataStore
    
    companion object {
        private val LAST_DEVICE_KEY = stringPreferencesKey("last_cast_device")
    }
    
    /**
     * 保存上次投屏的设备信息
     */
    suspend fun saveLastDevice(deviceId: String, deviceName: String, deviceType: String) {
        try {
            val deviceInfo = LastDeviceInfo(
                id = deviceId,
                name = deviceName,
                deviceType = deviceType,
                timestamp = System.currentTimeMillis()
            )
            
            val json = Json.encodeToString(deviceInfo)
            
            dataStore.edit { preferences ->
                preferences[LAST_DEVICE_KEY] = json
            }
            
            Timber.d("Saved last device: $deviceName ($deviceId)")
        } catch (e: Exception) {
            Timber.e(e, "Failed to save last device")
        }
    }
    
    /**
     * 获取上次投屏的设备信息
     */
    fun getLastDevice(): Flow<LastDeviceInfo?> {
        return dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    Timber.e(exception, "Error reading last device")
                    emit(androidx.datastore.preferences.core.emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                val json = preferences[LAST_DEVICE_KEY]
                if (json != null) {
                    try {
                        Json.decodeFromString<LastDeviceInfo>(json)
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to parse last device")
                        null
                    }
                } else {
                    null
                }
            }
    }
    
    /**
     * 清除上次设备信息
     */
    suspend fun clearLastDevice() {
        try {
            dataStore.edit { preferences ->
                preferences.remove(LAST_DEVICE_KEY)
            }
            Timber.d("Cleared last device")
        } catch (e: Exception) {
            Timber.e(e, "Failed to clear last device")
        }
    }
}

/**
 * 上次投屏设备信息
 */
@Serializable
data class LastDeviceInfo(
    val id: String,
    val name: String,
    val deviceType: String,
    val timestamp: Long
)

