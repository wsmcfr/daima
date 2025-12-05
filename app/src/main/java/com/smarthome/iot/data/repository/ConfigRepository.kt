package com.smarthome.iot.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.configDataStore: DataStore<Preferences> by preferencesDataStore(name = "iot_config")

/**
 * 云端配置数据
 */
data class CloudConfig(
    val endpoint: String = "",
    val projectId: String = "",
    val accessKey: String = "",
    val secretKey: String = "",
    val isConfigured: Boolean = false,
    val lastConnectedTime: Long = 0
)

@Singleton
class ConfigRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private val KEY_ENDPOINT = stringPreferencesKey("endpoint")
        private val KEY_PROJECT_ID = stringPreferencesKey("project_id")
        private val KEY_ACCESS_KEY = stringPreferencesKey("access_key")
        private val KEY_SECRET_KEY = stringPreferencesKey("secret_key")
        private val KEY_IS_CONFIGURED = booleanPreferencesKey("is_configured")
        private val KEY_LAST_CONNECTED = longPreferencesKey("last_connected_time")
    }

    /**
     * 获取云端配置
     */
    fun getConfig(): Flow<CloudConfig> = context.configDataStore.data.map { prefs ->
        CloudConfig(
            endpoint = prefs[KEY_ENDPOINT] ?: "",
            projectId = prefs[KEY_PROJECT_ID] ?: "",
            accessKey = prefs[KEY_ACCESS_KEY] ?: "",
            secretKey = prefs[KEY_SECRET_KEY] ?: "",
            isConfigured = prefs[KEY_IS_CONFIGURED] ?: false,
            lastConnectedTime = prefs[KEY_LAST_CONNECTED] ?: 0
        )
    }

    /**
     * 获取当前配置（同步）
     */
    suspend fun getConfigSync(): CloudConfig {
        return getConfig().first()
    }

    /**
     * 保存云端配置
     */
    suspend fun saveConfig(config: CloudConfig) {
        context.configDataStore.edit { prefs ->
            prefs[KEY_ENDPOINT] = config.endpoint
            prefs[KEY_PROJECT_ID] = config.projectId
            prefs[KEY_ACCESS_KEY] = config.accessKey
            prefs[KEY_SECRET_KEY] = config.secretKey
            prefs[KEY_IS_CONFIGURED] = config.isConfigured
            prefs[KEY_LAST_CONNECTED] = config.lastConnectedTime
        }
    }

    /**
     * 标记连接成功
     */
    suspend fun markConnected() {
        context.configDataStore.edit { prefs ->
            prefs[KEY_IS_CONFIGURED] = true
            prefs[KEY_LAST_CONNECTED] = System.currentTimeMillis()
        }
    }

    /**
     * 清除配置
     */
    suspend fun clearConfig() {
        context.configDataStore.edit { it.clear() }
    }
}
