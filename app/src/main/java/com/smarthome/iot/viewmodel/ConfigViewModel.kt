package com.smarthome.iot.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smarthome.iot.data.api.HuaweiIoTApi
import com.smarthome.iot.data.repository.CloudConfig
import com.smarthome.iot.data.repository.ConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject

/**
 * 连接状态
 */
sealed class ConnectionState {
    data object Idle : ConnectionState()
    data object Connecting : ConnectionState()
    data object Success : ConnectionState()
    data class Failed(val message: String) : ConnectionState()
    data object Timeout : ConnectionState()
}

data class ConfigUiState(
    val endpoint: String = "https://iotda.cn-north-4.myhuaweicloud.com",
    val projectId: String = "",
    val accessKey: String = "",
    val secretKey: String = "",
    val connectionState: ConnectionState = ConnectionState.Idle,
    val isConfigured: Boolean = false,
    val showPassword: Boolean = false,
    val connectingProgress: Float = 0f,
    val timeoutSeconds: Int = 15
)

@HiltViewModel
class ConfigViewModel @Inject constructor(
    private val configRepository: ConfigRepository,
    private val api: HuaweiIoTApi
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConfigUiState())
    val uiState: StateFlow<ConfigUiState> = _uiState.asStateFlow()

    private var connectJob: Job? = null
    private var progressJob: Job? = null

    init {
        loadSavedConfig()
    }

    private fun loadSavedConfig() {
        viewModelScope.launch {
            configRepository.getConfig().collect { config ->
                _uiState.update {
                    it.copy(
                        endpoint = config.endpoint.ifEmpty { it.endpoint },
                        projectId = config.projectId,
                        accessKey = config.accessKey,
                        secretKey = config.secretKey,
                        isConfigured = config.isConfigured
                    )
                }
            }
        }
    }

    fun updateEndpoint(value: String) {
        _uiState.update { it.copy(endpoint = value) }
    }

    fun updateProjectId(value: String) {
        _uiState.update { it.copy(projectId = value) }
    }

    fun updateAccessKey(value: String) {
        _uiState.update { it.copy(accessKey = value) }
    }

    fun updateSecretKey(value: String) {
        _uiState.update { it.copy(secretKey = value) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(showPassword = !it.showPassword) }
    }

    /**
     * 测试连接
     */
    fun testConnection() {
        val state = _uiState.value

        // 验证输入
        if (state.endpoint.isBlank()) {
            _uiState.update { it.copy(connectionState = ConnectionState.Failed("请输入接入地址")) }
            return
        }
        if (state.projectId.isBlank()) {
            _uiState.update { it.copy(connectionState = ConnectionState.Failed("请输入项目ID")) }
            return
        }
        if (state.accessKey.isBlank()) {
            _uiState.update { it.copy(connectionState = ConnectionState.Failed("请输入Access Key")) }
            return
        }
        if (state.secretKey.isBlank()) {
            _uiState.update { it.copy(connectionState = ConnectionState.Failed("请输入Secret Key")) }
            return
        }

        // 取消之前的连接
        connectJob?.cancel()
        progressJob?.cancel()

        // 开始连接
        _uiState.update {
            it.copy(
                connectionState = ConnectionState.Connecting,
                connectingProgress = 0f
            )
        }

        // 进度条动画
        progressJob = viewModelScope.launch {
            val totalTime = state.timeoutSeconds * 1000L
            val startTime = System.currentTimeMillis()

            while (isActive) {
                val elapsed = System.currentTimeMillis() - startTime
                val progress = (elapsed.toFloat() / totalTime).coerceIn(0f, 1f)
                _uiState.update { it.copy(connectingProgress = progress) }

                if (progress >= 1f) break
                delay(100)
            }
        }

        // 连接测试
        connectJob = viewModelScope.launch {
            try {
                // 设置超时
                val result = withTimeoutOrNull(state.timeoutSeconds * 1000L) {
                    testApiConnection(state)
                }

                progressJob?.cancel()

                when {
                    result == null -> {
                        _uiState.update {
                            it.copy(
                                connectionState = ConnectionState.Timeout,
                                connectingProgress = 1f
                            )
                        }
                    }
                    result.isSuccess -> {
                        // 保存配置
                        saveConfig()
                        _uiState.update {
                            it.copy(
                                connectionState = ConnectionState.Success,
                                isConfigured = true,
                                connectingProgress = 1f
                            )
                        }
                    }
                    else -> {
                        _uiState.update {
                            it.copy(
                                connectionState = ConnectionState.Failed(
                                    result.exceptionOrNull()?.message ?: "连接失败"
                                ),
                                connectingProgress = 0f
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                progressJob?.cancel()
                _uiState.update {
                    it.copy(
                        connectionState = ConnectionState.Failed(e.message ?: "未知错误"),
                        connectingProgress = 0f
                    )
                }
            }
        }
    }

    /**
     * 实际测试API连接
     */
    private suspend fun testApiConnection(state: ConfigUiState): Result<Boolean> {
        return try {
            // 调用设备列表API测试连接
            val response = api.getDevices(
                projectId = state.projectId,
                limit = 1
            )

            if (response.isSuccessful) {
                Result.success(true)
            } else {
                val errorMsg = when (response.code()) {
                    401 -> "认证失败，请检查AK/SK"
                    403 -> "权限不足，请检查IAM权限"
                    404 -> "项目ID不正确"
                    else -> "错误码: ${response.code()}"
                }
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("网络错误: ${e.message}"))
        }
    }

    /**
     * 保存配置
     */
    private suspend fun saveConfig() {
        val state = _uiState.value
        configRepository.saveConfig(
            CloudConfig(
                endpoint = state.endpoint,
                projectId = state.projectId,
                accessKey = state.accessKey,
                secretKey = state.secretKey,
                isConfigured = true,
                lastConnectedTime = System.currentTimeMillis()
            )
        )
    }

    /**
     * 重置连接状态
     */
    fun resetConnectionState() {
        connectJob?.cancel()
        progressJob?.cancel()
        _uiState.update {
            it.copy(
                connectionState = ConnectionState.Idle,
                connectingProgress = 0f
            )
        }
    }

    /**
     * 清除配置
     */
    fun clearConfig() {
        viewModelScope.launch {
            configRepository.clearConfig()
            _uiState.update {
                ConfigUiState()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        connectJob?.cancel()
        progressJob?.cancel()
    }
}
