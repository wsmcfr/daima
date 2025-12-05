package com.smarthome.iot.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smarthome.iot.data.model.*
import com.smarthome.iot.data.repository.DeviceRepository
import com.smarthome.iot.data.repository.Result
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DeviceUiState(
    val isLoading: Boolean = false,
    val device: Device? = null,
    val shadow: DeviceShadow? = null,
    val ledState: LedState = LedState(),
    val sensorData: Map<String, Any> = emptyMap(),
    val errorMessage: String? = null,
    val successMessage: String? = null
)

data class LedState(
    val isOn: Boolean = false,
    val brightness: Int = 100,
    val color: String = "#FFFFFF"
)

@HiltViewModel
class DeviceViewModel @Inject constructor(
    private val deviceRepository: DeviceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DeviceUiState())
    val uiState: StateFlow<DeviceUiState> = _uiState.asStateFlow()

    private var currentDeviceId: String? = null

    fun loadDevice(deviceId: String) {
        currentDeviceId = deviceId
        loadDeviceDetail(deviceId)
        loadDeviceShadow(deviceId)
    }

    private fun loadDeviceDetail(deviceId: String) {
        viewModelScope.launch {
            deviceRepository.getDevice(deviceId).collect { result ->
                when (result) {
                    is Result.Loading -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                    is Result.Success -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                device = result.data,
                                errorMessage = null
                            )
                        }
                    }
                    is Result.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = result.message
                            )
                        }
                    }
                }
            }
        }
    }

    private fun loadDeviceShadow(deviceId: String) {
        viewModelScope.launch {
            deviceRepository.getDeviceShadow(deviceId).collect { result ->
                when (result) {
                    is Result.Success -> {
                        val shadow = result.data
                        _uiState.update { it.copy(shadow = shadow) }
                        // 解析LED状态
                        parseLedState(shadow)
                    }
                    is Result.Error -> {
                        // 静默处理影子获取失败
                    }
                    else -> {}
                }
            }
        }
    }

    private fun parseLedState(shadow: DeviceShadow) {
        val ledService = shadow.shadow.find { it.serviceId == "LED" }
        ledService?.reported?.properties?.let { props ->
            val isOn = props["switch"] as? Boolean ?: false
            val brightness = (props["brightness"] as? Number)?.toInt() ?: 100
            val color = props["color"] as? String ?: "#FFFFFF"
            _uiState.update {
                it.copy(
                    ledState = LedState(
                        isOn = isOn,
                        brightness = brightness,
                        color = color
                    )
                )
            }
        }
    }

    fun toggleLed(turnOn: Boolean) {
        val deviceId = currentDeviceId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = deviceRepository.controlLed(deviceId, turnOn)
            when (result) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            ledState = it.ledState.copy(isOn = turnOn),
                            successMessage = if (turnOn) "LED已开启" else "LED已关闭"
                        )
                    }
                }
                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
                else -> {}
            }
        }
    }

    fun setBrightness(brightness: Int) {
        val deviceId = currentDeviceId ?: return
        viewModelScope.launch {
            val result = deviceRepository.setLedBrightness(deviceId, brightness)
            when (result) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            ledState = it.ledState.copy(brightness = brightness),
                            successMessage = "亮度已设置为 $brightness%"
                        )
                    }
                }
                is Result.Error -> {
                    _uiState.update { it.copy(errorMessage = result.message) }
                }
                else -> {}
            }
        }
    }

    fun sendCommand(serviceId: String, commandName: String, params: Map<String, Any>) {
        val deviceId = currentDeviceId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = deviceRepository.sendCommand(deviceId, serviceId, commandName, params)
            when (result) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "命令已发送"
                        )
                    }
                    // 刷新状态
                    loadDeviceShadow(deviceId)
                }
                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
                else -> {}
            }
        }
    }

    fun refresh() {
        currentDeviceId?.let { loadDevice(it) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
