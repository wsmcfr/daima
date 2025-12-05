package com.smarthome.iot.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smarthome.iot.data.model.*
import com.smarthome.iot.data.repository.DeviceRepository
import com.smarthome.iot.data.repository.Result
import com.smarthome.iot.data.repository.SceneRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = false,
    val devices: List<Device> = emptyList(),
    val scenes: List<Scene> = emptyList(),
    val summary: DashboardSummary = DashboardSummary(),
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val deviceRepository: DeviceRepository,
    private val sceneRepository: SceneRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        loadDevices()
        loadScenes()
    }

    private fun loadDevices() {
        viewModelScope.launch {
            deviceRepository.getDevices().collect { result ->
                when (result) {
                    is Result.Loading -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                    is Result.Success -> {
                        val devices = result.data
                        val summary = DashboardSummary(
                            totalDevices = devices.size,
                            onlineDevices = devices.count { it.isOnline },
                            offlineDevices = devices.count { !it.isOnline }
                        )
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                devices = devices,
                                summary = summary,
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

    private fun loadScenes() {
        viewModelScope.launch {
            sceneRepository.getScenes().collect { scenes ->
                _uiState.update { it.copy(scenes = scenes) }
            }
        }
    }

    fun controlDevice(device: Device, turnOn: Boolean) {
        viewModelScope.launch {
            val result = deviceRepository.controlLed(device.deviceId, turnOn)
            when (result) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(successMessage = if (turnOn) "已开启 ${device.deviceName}" else "已关闭 ${device.deviceName}")
                    }
                    // 刷新设备状态
                    loadDevices()
                }
                is Result.Error -> {
                    _uiState.update { it.copy(errorMessage = result.message) }
                }
                else -> {}
            }
        }
    }

    fun executeScene(scene: Scene) {
        viewModelScope.launch {
            val result = sceneRepository.executeScene(scene)
            when (result) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(successMessage = "已执行场景: ${scene.name}")
                    }
                    loadScenes()
                    loadDevices()
                }
                is Result.Error -> {
                    _uiState.update { it.copy(errorMessage = result.message) }
                }
                else -> {}
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
