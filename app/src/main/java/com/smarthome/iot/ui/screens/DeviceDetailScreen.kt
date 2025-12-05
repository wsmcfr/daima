package com.smarthome.iot.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.smarthome.iot.data.model.DeviceType
import com.smarthome.iot.ui.components.*
import com.smarthome.iot.ui.theme.*
import com.smarthome.iot.viewmodel.DeviceUiState
import com.smarthome.iot.viewmodel.DeviceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetailScreen(
    deviceId: String,
    onBack: () -> Unit,
    viewModel: DeviceViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // 加载设备数据
    LaunchedEffect(deviceId) {
        viewModel.loadDevice(deviceId)
    }

    // 显示消息
    LaunchedEffect(uiState.errorMessage, uiState.successMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.device?.deviceName ?: "设备控制",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                    }
                    IconButton(onClick = { /* TODO: 设置 */ }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "设置")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                uiState.isLoading && uiState.device == null -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                uiState.device != null -> {
                    DeviceControlContent(
                        uiState = uiState,
                        onToggle = { viewModel.toggleLed(it) },
                        onBrightnessChange = { viewModel.setBrightness((it * 100).toInt()) }
                    )
                }
                else -> {
                    Text(
                        text = "设备未找到",
                        modifier = Modifier.align(Alignment.Center),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            if (uiState.isLoading && uiState.device != null) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                )
            }
        }
    }
}

@Composable
private fun DeviceControlContent(
    uiState: DeviceUiState,
    onToggle: (Boolean) -> Unit,
    onBrightnessChange: (Float) -> Unit
) {
    val device = uiState.device ?: return
    val ledState = uiState.ledState
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        // 主控制区域
        MainControlSection(
            isOn = ledState.isOn,
            deviceType = device.deviceType,
            onToggle = onToggle
        )

        Spacer(modifier = Modifier.height(32.dp))

        // LED专属控制
        if (device.deviceType == DeviceType.LED) {
            LedControlSection(
                ledState = ledState,
                onBrightnessChange = onBrightnessChange,
                enabled = ledState.isOn
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 设备信息
        DeviceInfoSection(uiState)

        Spacer(modifier = Modifier.height(100.dp))
    }
}

@Composable
private fun MainControlSection(
    isOn: Boolean,
    deviceType: DeviceType,
    onToggle: (Boolean) -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isOn) 1.1f else 1f,
        label = "scale"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isOn) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isOn) 12.dp else 4.dp
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 大按钮
                Surface(
                    modifier = Modifier
                        .size(160.dp)
                        .scale(scale),
                    shape = CircleShape,
                    color = if (isOn) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    shadowElevation = if (isOn) 16.dp else 4.dp,
                    onClick = { onToggle(!isOn) }
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        // 发光效果
                        if (isOn) {
                            Box(
                                modifier = Modifier
                                    .size(140.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = 0.4f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                        }

                        Icon(
                            imageVector = Icons.Filled.Lightbulb,
                            contentDescription = if (isOn) "关闭" else "开启",
                            tint = if (isOn) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 状态文字
                Text(
                    text = if (isOn) "已开启" else "已关闭",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isOn) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "点击按钮切换状态",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LedControlSection(
    ledState: com.smarthome.iot.viewmodel.LedState,
    onBrightnessChange: (Float) -> Unit,
    enabled: Boolean
) {
    var brightness by remember(ledState.brightness) {
        mutableFloatStateOf(ledState.brightness / 100f)
    }

    BrightnessSlider(
        brightness = brightness,
        onBrightnessChange = { brightness = it },
        onBrightnessChangeFinished = { onBrightnessChange(brightness) },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun DeviceInfoSection(uiState: DeviceUiState) {
    val device = uiState.device ?: return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = "设备信息",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(16.dp))

            InfoRow(label = "设备ID", value = device.deviceId)
            InfoRow(label = "产品ID", value = device.productId)
            InfoRow(label = "设备类型", value = device.deviceType.displayName)
            InfoRow(
                label = "连接状态",
                value = if (device.isOnline) "在线" else "离线",
                valueColor = if (device.isOnline) OnlineGreen else OfflineGray
            )
            device.createTime?.let {
                InfoRow(label = "创建时间", value = it)
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = valueColor
        )
    }
}
