package com.smarthome.iot.data.model

import java.util.UUID

/**
 * 场景图标类型
 */
enum class SceneIcon(val iconName: String) {
    HOME("home"),
    AWAY("exit_to_app"),
    SLEEP("bedtime"),
    MOVIE("movie"),
    PARTY("celebration"),
    WORK("work"),
    MORNING("wb_sunny"),
    EVENING("nights_stay"),
    CUSTOM("auto_awesome")
}

/**
 * 场景模型
 */
data class Scene(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val icon: SceneIcon = SceneIcon.CUSTOM,
    val actions: List<SceneAction>,
    val isActive: Boolean = false,
    val createTime: Long = System.currentTimeMillis()
)

/**
 * 场景动作
 */
data class SceneAction(
    val deviceId: String,
    val deviceName: String,
    val serviceId: String,
    val properties: Map<String, Any>
)

/**
 * 预设场景
 */
object PresetScenes {
    val homeScene = Scene(
        id = "scene_home",
        name = "回家模式",
        icon = SceneIcon.HOME,
        actions = listOf(
            SceneAction(
                deviceId = "",
                deviceName = "客厅灯",
                serviceId = "LED",
                properties = mapOf("switch" to true, "brightness" to 80)
            )
        )
    )

    val awayScene = Scene(
        id = "scene_away",
        name = "离家模式",
        icon = SceneIcon.AWAY,
        actions = listOf(
            SceneAction(
                deviceId = "",
                deviceName = "所有灯",
                serviceId = "LED",
                properties = mapOf("switch" to false)
            )
        )
    )

    val sleepScene = Scene(
        id = "scene_sleep",
        name = "睡眠模式",
        icon = SceneIcon.SLEEP,
        actions = listOf(
            SceneAction(
                deviceId = "",
                deviceName = "所有灯",
                serviceId = "LED",
                properties = mapOf("switch" to false)
            )
        )
    )

    val movieScene = Scene(
        id = "scene_movie",
        name = "观影模式",
        icon = SceneIcon.MOVIE,
        actions = listOf(
            SceneAction(
                deviceId = "",
                deviceName = "客厅灯",
                serviceId = "LED",
                properties = mapOf("switch" to true, "brightness" to 20)
            )
        )
    )
}
