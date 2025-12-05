package com.smarthome.iot.data.repository

import com.smarthome.iot.data.api.*
import com.smarthome.iot.data.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

sealed class Result<out T> {
    data class Success<T>(val data: T) : Result<T>()
    data class Error(val message: String, val exception: Exception? = null) : Result<Nothing>()
    data object Loading : Result<Nothing>()
}

@Singleton
class DeviceRepository @Inject constructor(
    private val api: HuaweiIoTApi,
    private val configRepository: ConfigRepository
) {

    private suspend fun getProjectId(): String {
        return configRepository.getConfig().first().projectId
    }

    /**
     * 获取设备列表
     */
    fun getDevices(): Flow<Result<List<Device>>> = flow {
        emit(Result.Loading)
        try {
            val projectId = getProjectId()
            if (projectId.isBlank()) {
                emit(Result.Error("请先配置华为云参数"))
                return@flow
            }
            val response = api.getDevices(projectId)
            if (response.isSuccessful) {
                val devices = response.body()?.devices ?: emptyList()
                // 根据设备名称推断设备类型
                val enrichedDevices = devices.map { device ->
                    device.copy(
                        deviceType = inferDeviceType(device.deviceName)
                    )
                }
                emit(Result.Success(enrichedDevices))
            } else {
                emit(Result.Error("获取设备列表失败: ${response.code()}"))
            }
        } catch (e: Exception) {
            emit(Result.Error("网络错误: ${e.message}", e))
        }
    }

    /**
     * 获取设备详情
     */
    fun getDevice(deviceId: String): Flow<Result<Device>> = flow {
        emit(Result.Loading)
        try {
            val projectId = getProjectId()
            if (projectId.isBlank()) {
                emit(Result.Error("请先配置华为云参数"))
                return@flow
            }
            val response = api.getDevice(projectId, deviceId)
            if (response.isSuccessful) {
                response.body()?.let { device ->
                    emit(Result.Success(device.copy(deviceType = inferDeviceType(device.deviceName))))
                } ?: emit(Result.Error("设备不存在"))
            } else {
                emit(Result.Error("获取设备详情失败: ${response.code()}"))
            }
        } catch (e: Exception) {
            emit(Result.Error("网络错误: ${e.message}", e))
        }
    }

    /**
     * 获取设备影子状态
     */
    fun getDeviceShadow(deviceId: String): Flow<Result<DeviceShadow>> = flow {
        emit(Result.Loading)
        try {
            val projectId = getProjectId()
            if (projectId.isBlank()) {
                emit(Result.Error("请先配置华为云参数"))
                return@flow
            }
            val response = api.getDeviceShadow(projectId, deviceId)
            if (response.isSuccessful) {
                response.body()?.let {
                    emit(Result.Success(it))
                } ?: emit(Result.Error("获取设备状态失败"))
            } else {
                emit(Result.Error("获取设备状态失败: ${response.code()}"))
            }
        } catch (e: Exception) {
            emit(Result.Error("网络错误: ${e.message}", e))
        }
    }

    /**
     * 控制LED开关
     */
    suspend fun controlLed(deviceId: String, turnOn: Boolean): Result<Unit> {
        return try {
            val projectId = getProjectId()
            if (projectId.isBlank()) {
                return Result.Error("请先配置华为云参数")
            }
            val request = SetPropertiesRequest(
                services = listOf(
                    ServiceProperty(
                        service_id = "LED",
                        properties = mapOf("switch" to turnOn)
                    )
                )
            )
            val response = api.setDeviceProperties(projectId, deviceId, request)
            if (response.isSuccessful) {
                Result.Success(Unit)
            } else {
                Result.Error("控制失败: ${response.code()}")
            }
        } catch (e: Exception) {
            Result.Error("网络错误: ${e.message}", e)
        }
    }

    /**
     * 设置LED亮度
     */
    suspend fun setLedBrightness(deviceId: String, brightness: Int): Result<Unit> {
        return try {
            val projectId = getProjectId()
            if (projectId.isBlank()) {
                return Result.Error("请先配置华为云参数")
            }
            val request = SetPropertiesRequest(
                services = listOf(
                    ServiceProperty(
                        service_id = "LED",
                        properties = mapOf("brightness" to brightness.coerceIn(0, 100))
                    )
                )
            )
            val response = api.setDeviceProperties(projectId, deviceId, request)
            if (response.isSuccessful) {
                Result.Success(Unit)
            } else {
                Result.Error("设置亮度失败: ${response.code()}")
            }
        } catch (e: Exception) {
            Result.Error("网络错误: ${e.message}", e)
        }
    }

    /**
     * 发送设备命令
     */
    suspend fun sendCommand(
        deviceId: String,
        serviceId: String,
        commandName: String,
        params: Map<String, Any>
    ): Result<CommandResponse> {
        return try {
            val projectId = getProjectId()
            if (projectId.isBlank()) {
                return Result.Error("请先配置华为云参数")
            }
            val command = DeviceCommand(
                serviceId = serviceId,
                commandName = commandName,
                paras = params
            )
            val response = api.sendCommand(projectId, deviceId, command)
            if (response.isSuccessful) {
                response.body()?.let {
                    Result.Success(it)
                } ?: Result.Error("命令发送失败")
            } else {
                Result.Error("命令发送失败: ${response.code()}")
            }
        } catch (e: Exception) {
            Result.Error("网络错误: ${e.message}", e)
        }
    }

    /**
     * 更新设备影子期望值
     */
    suspend fun updateDeviceShadow(
        deviceId: String,
        serviceId: String,
        properties: Map<String, Any>
    ): Result<DeviceShadow> {
        return try {
            val projectId = getProjectId()
            if (projectId.isBlank()) {
                return Result.Error("请先配置华为云参数")
            }
            val request = UpdateShadowRequest(
                shadow = listOf(
                    ShadowUpdateItem(
                        service_id = serviceId,
                        desired = DesiredProperties(properties)
                    )
                )
            )
            val response = api.updateDeviceShadow(projectId, deviceId, request)
            if (response.isSuccessful) {
                response.body()?.let {
                    Result.Success(it)
                } ?: Result.Error("更新失败")
            } else {
                Result.Error("更新失败: ${response.code()}")
            }
        } catch (e: Exception) {
            Result.Error("网络错误: ${e.message}", e)
        }
    }

    /**
     * 根据设备名称推断设备类型
     */
    private fun inferDeviceType(deviceName: String): DeviceType {
        val nameLower = deviceName.lowercase()
        return when {
            nameLower.contains("led") || nameLower.contains("灯") || nameLower.contains("light") -> DeviceType.LED
            nameLower.contains("switch") || nameLower.contains("开关") -> DeviceType.SWITCH
            nameLower.contains("temp") || nameLower.contains("温度") -> DeviceType.TEMPERATURE_SENSOR
            nameLower.contains("humi") || nameLower.contains("湿度") -> DeviceType.HUMIDITY_SENSOR
            nameLower.contains("light") && nameLower.contains("sensor") -> DeviceType.LIGHT_SENSOR
            nameLower.contains("motion") || nameLower.contains("人体") -> DeviceType.MOTION_SENSOR
            nameLower.contains("door") || nameLower.contains("门") -> DeviceType.DOOR_SENSOR
            nameLower.contains("fan") || nameLower.contains("风扇") -> DeviceType.FAN
            nameLower.contains("curtain") || nameLower.contains("窗帘") -> DeviceType.CURTAIN
            else -> DeviceType.UNKNOWN
        }
    }
}
