package app.web.drjackycv.presentation.base.preference

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey

object Settings {

    val NIGHT_MODE = booleanPreferencesKey("night_mode")
    
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    
    val BLUETOOTH_CONNECTED = booleanPreferencesKey("bluetooth_connected")
    val BLUETOOTH_DEVICE_NAME = stringPreferencesKey("bluetooth_device_name")
    val BLUETOOTH_DEVICE_ADDRESS = stringPreferencesKey("bluetooth_device_address")
    
    val USER_NAME = stringPreferencesKey("user_name")
    val USER_AVATAR_PATH = stringPreferencesKey("user_avatar_path")
    
    val ROBOT_VOICE_VOLUME = intPreferencesKey("robot_voice_volume")
    val ROBOT_RESPONSE_SPEED = intPreferencesKey("robot_response_speed")
    val AUTO_CONNECT_BLUETOOTH = booleanPreferencesKey("auto_connect_bluetooth")
    
    val CHAT_FONT_SIZE = intPreferencesKey("chat_font_size")
    val CHAT_BUBBLE_STYLE = stringPreferencesKey("chat_bubble_style")
    
    val DATA_COLLECTION_ENABLED = booleanPreferencesKey("data_collection_enabled")
    val LOCATION_SHARING_ENABLED = booleanPreferencesKey("location_sharing_enabled")
    
    val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
    val CLOUD_SYNC_LAST_TIME = stringPreferencesKey("cloud_sync_last_time")

}