package com.smarthome.iot.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.smarthome.iot.data.model.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sceneDataStore: DataStore<Preferences> by preferencesDataStore(name = "scenes")

@Singleton
class SceneRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val deviceRepository: DeviceRepository
) {
    private val gson = Gson()

    companion object {
        private val SCENES_KEY = stringPreferencesKey("scenes_list")
        private val ACTIVE_SCENES_KEY = stringSetPreferencesKey("active_scenes")
    }

    /**
     * 获取所有场景
     */
    fun getScenes(): Flow<List<Scene>> = context.sceneDataStore.data.map { preferences ->
        val scenesJson = preferences[SCENES_KEY]
        val activeScenes = preferences[ACTIVE_SCENES_KEY] ?: emptySet()

        if (scenesJson.isNullOrEmpty()) {
            // 返回预设场景
            listOf(
                PresetScenes.homeScene,
                PresetScenes.awayScene,
                PresetScenes.sleepScene,
                PresetScenes.movieScene
            ).map { it.copy(isActive = it.id in activeScenes) }
        } else {
            val type = object : TypeToken<List<Scene>>() {}.type
            val scenes: List<Scene> = gson.fromJson(scenesJson, type)
            scenes.map { it.copy(isActive = it.id in activeScenes) }
        }
    }

    /**
     * 保存场景
     */
    suspend fun saveScene(scene: Scene) {
        context.sceneDataStore.edit { preferences ->
            val currentScenes = getScenesList(preferences)
            val updatedScenes = currentScenes.filter { it.id != scene.id } + scene
            preferences[SCENES_KEY] = gson.toJson(updatedScenes)
        }
    }

    /**
     * 删除场景
     */
    suspend fun deleteScene(sceneId: String) {
        context.sceneDataStore.edit { preferences ->
            val currentScenes = getScenesList(preferences)
            val updatedScenes = currentScenes.filter { it.id != sceneId }
            preferences[SCENES_KEY] = gson.toJson(updatedScenes)

            // 同时移除激活状态
            val activeScenes = preferences[ACTIVE_SCENES_KEY]?.toMutableSet() ?: mutableSetOf()
            activeScenes.remove(sceneId)
            preferences[ACTIVE_SCENES_KEY] = activeScenes
        }
    }

    /**
     * 执行场景
     */
    suspend fun executeScene(scene: Scene): Result<Unit> {
        return try {
            // 执行场景中的每个动作
            for (action in scene.actions) {
                if (action.deviceId.isNotEmpty()) {
                    deviceRepository.updateDeviceShadow(
                        deviceId = action.deviceId,
                        serviceId = action.serviceId,
                        properties = action.properties
                    )
                }
            }

            // 标记场景为激活状态
            context.sceneDataStore.edit { preferences ->
                val activeScenes = preferences[ACTIVE_SCENES_KEY]?.toMutableSet() ?: mutableSetOf()
                activeScenes.add(scene.id)
                preferences[ACTIVE_SCENES_KEY] = activeScenes
            }

            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error("执行场景失败: ${e.message}", e)
        }
    }

    /**
     * 取消激活场景
     */
    suspend fun deactivateScene(sceneId: String) {
        context.sceneDataStore.edit { preferences ->
            val activeScenes = preferences[ACTIVE_SCENES_KEY]?.toMutableSet() ?: mutableSetOf()
            activeScenes.remove(sceneId)
            preferences[ACTIVE_SCENES_KEY] = activeScenes
        }
    }

    /**
     * 取消所有激活场景
     */
    suspend fun deactivateAllScenes() {
        context.sceneDataStore.edit { preferences ->
            preferences[ACTIVE_SCENES_KEY] = emptySet()
        }
    }

    private fun getScenesList(preferences: Preferences): List<Scene> {
        val scenesJson = preferences[SCENES_KEY]
        return if (scenesJson.isNullOrEmpty()) {
            listOf(
                PresetScenes.homeScene,
                PresetScenes.awayScene,
                PresetScenes.sleepScene,
                PresetScenes.movieScene
            )
        } else {
            val type = object : TypeToken<List<Scene>>() {}.type
            gson.fromJson(scenesJson, type)
        }
    }
}
