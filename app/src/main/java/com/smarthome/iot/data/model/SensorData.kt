package com.smarthome.iot.data.model

import com.google.gson.annotations.SerializedName

/**
 * 传感器数据类型
 */
enum class SensorType {
    TEMPERATURE,
    HUMIDITY,
    LIGHT,
    MOTION,
    DOOR
}

/**
 * 传感器数据
 */
data class SensorData(
    val deviceId: String,
    val sensorType: SensorType,
    val value: Float,
    val unit: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    val displayValue: String
        get() = when (sensorType) {
            SensorType.TEMPERATURE -> String.format("%.1f%s", value, unit)
            SensorType.HUMIDITY -> String.format("%.0f%s", value, unit)
            SensorType.LIGHT -> String.format("%.0f%s", value, unit)
            SensorType.MOTION -> if (value > 0) "有人" else "无人"
            SensorType.DOOR -> if (value > 0) "开启" else "关闭"
        }
}

/**
 * 设备上报数据
 */
data class DeviceDataReport(
    @SerializedName("device_id")
    val deviceId: String,

    @SerializedName("services")
    val services: List<ServiceData>
)

data class ServiceData(
    @SerializedName("service_id")
    val serviceId: String,

    @SerializedName("properties")
    val properties: Map<String, Any>,

    @SerializedName("event_time")
    val eventTime: String?
)

/**
 * 历史数据查询响应
 */
data class HistoryDataResponse(
    @SerializedName("device_id")
    val deviceId: String,

    @SerializedName("data_list")
    val dataList: List<HistoryDataItem>
)

data class HistoryDataItem(
    @SerializedName("service_id")
    val serviceId: String,

    @SerializedName("properties")
    val properties: Map<String, Any>,

    @SerializedName("event_time")
    val eventTime: String
)

/**
 * 仪表盘数据汇总
 */
data class DashboardSummary(
    val totalDevices: Int = 0,
    val onlineDevices: Int = 0,
    val offlineDevices: Int = 0,
    val temperature: Float? = null,
    val humidity: Float? = null,
    val activeScenes: List<String> = emptyList()
)
