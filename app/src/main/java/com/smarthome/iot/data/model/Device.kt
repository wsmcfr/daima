package com.smarthome.iot.data.model

import com.google.gson.annotations.SerializedName

/**
 * 设备类型枚举
 */
enum class DeviceType(val displayName: String, val icon: String) {
    LED("LED灯", "lightbulb"),
    SWITCH("开关", "toggle_on"),
    TEMPERATURE_SENSOR("温度传感器", "thermostat"),
    HUMIDITY_SENSOR("湿度传感器", "water_drop"),
    LIGHT_SENSOR("光照传感器", "wb_sunny"),
    MOTION_SENSOR("人体传感器", "sensors"),
    DOOR_SENSOR("门磁传感器", "door_front"),
    FAN("风扇", "mode_fan"),
    CURTAIN("窗帘", "blinds"),
    UNKNOWN("未知设备", "device_unknown")
}

/**
 * 设备状态枚举
 */
enum class DeviceStatus {
    ONLINE,
    OFFLINE,
    INACTIVE
}

/**
 * 设备数据模型
 */
data class Device(
    @SerializedName("device_id")
    val deviceId: String,

    @SerializedName("device_name")
    val deviceName: String,

    @SerializedName("product_id")
    val productId: String,

    @SerializedName("node_id")
    val nodeId: String? = null,

    @SerializedName("status")
    val status: String = "OFFLINE",

    @SerializedName("create_time")
    val createTime: String? = null,

    @SerializedName("tags")
    val tags: Map<String, String>? = null,

    // 本地扩展字段
    val deviceType: DeviceType = DeviceType.UNKNOWN,
    val roomName: String = "默认房间"
) {
    val isOnline: Boolean
        get() = status == "ONLINE"

    val deviceStatus: DeviceStatus
        get() = when (status) {
            "ONLINE" -> DeviceStatus.ONLINE
            "OFFLINE" -> DeviceStatus.OFFLINE
            else -> DeviceStatus.INACTIVE
        }
}

/**
 * 设备属性
 */
data class DeviceProperty(
    @SerializedName("service_id")
    val serviceId: String,

    @SerializedName("properties")
    val properties: Map<String, Any>
)

/**
 * 设备影子数据
 */
data class DeviceShadow(
    @SerializedName("device_id")
    val deviceId: String,

    @SerializedName("shadow")
    val shadow: List<ShadowData>
)

data class ShadowData(
    @SerializedName("service_id")
    val serviceId: String,

    @SerializedName("desired")
    val desired: DesiredState?,

    @SerializedName("reported")
    val reported: ReportedState?
)

data class DesiredState(
    @SerializedName("properties")
    val properties: Map<String, Any>?,

    @SerializedName("event_time")
    val eventTime: String?
)

data class ReportedState(
    @SerializedName("properties")
    val properties: Map<String, Any>?,

    @SerializedName("event_time")
    val eventTime: String?
)

/**
 * 设备命令
 */
data class DeviceCommand(
    @SerializedName("service_id")
    val serviceId: String,

    @SerializedName("command_name")
    val commandName: String,

    @SerializedName("paras")
    val paras: Map<String, Any>
)

/**
 * 命令响应
 */
data class CommandResponse(
    @SerializedName("command_id")
    val commandId: String,

    @SerializedName("response")
    val response: Map<String, Any>?
)

/**
 * 设备列表响应
 */
data class DeviceListResponse(
    @SerializedName("devices")
    val devices: List<Device>,

    @SerializedName("page")
    val page: PageInfo?
)

data class PageInfo(
    @SerializedName("count")
    val count: Int,

    @SerializedName("marker")
    val marker: String?
)
