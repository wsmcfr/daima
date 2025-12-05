package com.smarthome.iot.data.api

import com.smarthome.iot.data.model.*
import retrofit2.Response
import retrofit2.http.*

/**
 * 华为云IoTDA API接口
 * 文档: https://support.huaweicloud.com/api-iothub/iot_06_v5_0001.html
 */
interface HuaweiIoTApi {

    /**
     * 查询设备列表
     */
    @GET("v5/iot/{project_id}/devices")
    suspend fun getDevices(
        @Path("project_id") projectId: String,
        @Query("product_id") productId: String? = null,
        @Query("gateway_id") gatewayId: String? = null,
        @Query("is_cascade_query") isCascadeQuery: Boolean? = null,
        @Query("node_id") nodeId: String? = null,
        @Query("device_name") deviceName: String? = null,
        @Query("limit") limit: Int = 50,
        @Query("marker") marker: String? = null,
        @Query("offset") offset: Int = 0
    ): Response<DeviceListResponse>

    /**
     * 查询设备详情
     */
    @GET("v5/iot/{project_id}/devices/{device_id}")
    suspend fun getDevice(
        @Path("project_id") projectId: String,
        @Path("device_id") deviceId: String
    ): Response<Device>

    /**
     * 查询设备影子数据
     */
    @GET("v5/iot/{project_id}/devices/{device_id}/shadow")
    suspend fun getDeviceShadow(
        @Path("project_id") projectId: String,
        @Path("device_id") deviceId: String
    ): Response<DeviceShadow>

    /**
     * 修改设备影子预期数据
     */
    @PUT("v5/iot/{project_id}/devices/{device_id}/shadow")
    suspend fun updateDeviceShadow(
        @Path("project_id") projectId: String,
        @Path("device_id") deviceId: String,
        @Body shadow: UpdateShadowRequest
    ): Response<DeviceShadow>

    /**
     * 下发设备命令
     */
    @POST("v5/iot/{project_id}/devices/{device_id}/commands")
    suspend fun sendCommand(
        @Path("project_id") projectId: String,
        @Path("device_id") deviceId: String,
        @Body command: DeviceCommand
    ): Response<CommandResponse>

    /**
     * 下发设备消息
     */
    @POST("v5/iot/{project_id}/devices/{device_id}/messages")
    suspend fun sendMessage(
        @Path("project_id") projectId: String,
        @Path("device_id") deviceId: String,
        @Body message: DeviceMessage
    ): Response<MessageResponse>

    /**
     * 修改设备属性
     */
    @PUT("v5/iot/{project_id}/devices/{device_id}/properties")
    suspend fun setDeviceProperties(
        @Path("project_id") projectId: String,
        @Path("device_id") deviceId: String,
        @Body properties: SetPropertiesRequest
    ): Response<Unit>

    /**
     * 查询设备属性
     */
    @GET("v5/iot/{project_id}/devices/{device_id}/properties")
    suspend fun getDeviceProperties(
        @Path("project_id") projectId: String,
        @Path("device_id") deviceId: String,
        @Query("service_id") serviceId: String
    ): Response<DeviceProperty>
}

/**
 * 更新设备影子请求体
 */
data class UpdateShadowRequest(
    val shadow: List<ShadowUpdateItem>
)

data class ShadowUpdateItem(
    val service_id: String,
    val desired: DesiredProperties
)

data class DesiredProperties(
    val properties: Map<String, Any>
)

/**
 * 设备消息
 */
data class DeviceMessage(
    val message_id: String? = null,
    val name: String? = null,
    val message: String,
    val encoding: String = "none",
    val payload_format: String = "standard",
    val topic: String? = null,
    val topic_full_name: String? = null
)

/**
 * 消息响应
 */
data class MessageResponse(
    val message_id: String
)

/**
 * 设置属性请求
 */
data class SetPropertiesRequest(
    val services: List<ServiceProperty>
)

data class ServiceProperty(
    val service_id: String,
    val properties: Map<String, Any>
)
