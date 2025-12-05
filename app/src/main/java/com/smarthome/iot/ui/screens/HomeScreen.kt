package com.smarthome.iot.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.smarthome.iot.data.model.Device
import com.smarthome.iot.data.model.DeviceType
import com.smarthome.iot.data.model.Scene
import com.smarthome.iot.ui.components.*
import com.smarthome.iot.ui.theme.*
import com.smarthome.iot.viewmodel.HomeUiState
import com.smarthome.iot.viewmodel.HomeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onDeviceClick: (Device) -> Unit,
    onSeeAllDevices: () -> Unit,
    onSeeAllScenes: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // 显示错误或成功消息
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
            HomeTopBar(onRefresh = { viewModel.loadData() })
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (uiState.isLoading && uiState.devices.isEmpty()) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                HomeContent(
                    uiState = uiState,
                    onDeviceClick = onDeviceClick,
                    onDeviceToggle = { device, turnOn ->
                        viewModel.controlDevice(device, turnOn)
                    },
                    onSceneClick = { scene ->
                        viewModel.executeScene(scene)
                    },
                    onSeeAllDevices = onSeeAllDevices,
                    onSeeAllScenes = onSeeAllScenes
                )
            }

            // 刷新指示器
            if (uiState.isLoading && uiState.devices.isNotEmpty()) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(onRefresh: () -> Unit) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = "智能家居",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "欢迎回家",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        actions = {
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新")
            }
            IconButton(onClick = { /* TODO: 通知 */ }) {
                BadgedBox(
                    badge = {
                        Badge { Text("2") }
                    }
                ) {
                    Icon(Icons.Outlined.Notifications, contentDescription = "通知")
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent
        )
    )
}

@Composable
private fun HomeContent(
    uiState: HomeUiState,
    onDeviceClick: (Device) -> Unit,
    onDeviceToggle: (Device, Boolean) -> Unit,
    onSceneClick: (Scene) -> Unit,
    onSeeAllDevices: () -> Unit,
    onSeeAllScenes: () -> Unit
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp)
    ) {
        // 状态概览卡片
        StatusOverviewSection(uiState)

        Spacer(modifier = Modifier.height(24.dp))

        // 快捷场景
        SectionHeader(
            title = "快捷场景",
            onSeeAll = onSeeAllScenes
        )
        Spacer(modifier = Modifier.height(12.dp))
        SceneSection(
            scenes = uiState.scenes.take(4),
            onSceneClick = onSceneClick
        )

        Spacer(modifier = Modifier.height(24.dp))

        // 常用设备
        SectionHeader(
            title = "常用设备",
            onSeeAll = onSeeAllDevices
        )
        Spacer(modifier = Modifier.height(12.dp))
        DeviceSection(
            devices = uiState.devices.take(4),
            onDeviceClick = onDeviceClick,
            onDeviceToggle = onDeviceToggle
        )

        Spacer(modifier = Modifier.height(24.dp))

        // 环境数据
        if (uiState.summary.temperature != null || uiState.summary.humidity != null) {
            Text(
                text = "环境数据",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(12.dp))
            EnvironmentSection(
                temperature = uiState.summary.temperature,
                humidity = uiState.summary.humidity
            )
        }

        Spacer(modifier = Modifier.height(100.dp)) // 底部导航栏空间
    }
}

@Composable
private fun StatusOverviewSection(uiState: HomeUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(GradientStart, GradientEnd)
                    )
                )
                .padding(24.dp)
        ) {
            Column {
                Text(
                    text = "设备状态",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.9f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusItem(
                        value = uiState.summary.totalDevices.toString(),
                        label = "全部设备",
                        icon = Icons.Filled.Devices
                    )
                    StatusItem(
                        value = uiState.summary.onlineDevices.toString(),
                        label = "在线",
                        icon = Icons.Filled.Cloud
                    )
                    StatusItem(
                        value = uiState.summary.offlineDevices.toString(),
                        label = "离线",
                        icon = Icons.Filled.CloudOff
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusItem(
    value: String,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.8f)
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    onSeeAll: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        TextButton(onClick = onSeeAll) {
            Text("查看全部")
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SceneSection(
    scenes: List<Scene>,
    onSceneClick: (Scene) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(scenes) { scene ->
            SceneCard(
                scene = scene,
                onClick = { onSceneClick(scene) },
                modifier = Modifier.width(120.dp)
            )
        }
    }
}

@Composable
private fun DeviceSection(
    devices: List<Device>,
    onDeviceClick: (Device) -> Unit,
    onDeviceToggle: (Device, Boolean) -> Unit
) {
    // 记录设备状态
    val deviceStates = remember(devices) {
        mutableStateMapOf<String, Boolean>().apply {
            devices.forEach { device ->
                put(device.deviceId, device.isOnline)
            }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.height(320.dp),
        userScrollEnabled = false
    ) {
        items(devices) { device ->
            val isOn = deviceStates[device.deviceId] ?: false
            DeviceCard(
                device = device,
                isOn = isOn,
                onToggle = { turnOn ->
                    deviceStates[device.deviceId] = turnOn
                    onDeviceToggle(device, turnOn)
                },
                onClick = { onDeviceClick(device) }
            )
        }
    }
}

@Composable
private fun EnvironmentSection(
    temperature: Float?,
    humidity: Float?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        temperature?.let {
            SensorDataCard(
                title = "室内温度",
                value = String.format("%.1f", it),
                unit = "°C",
                icon = Icons.Filled.Thermostat,
                gradientColors = listOf(Color(0xFFFF6B6B), Color(0xFFFF8E53)),
                modifier = Modifier.weight(1f)
            )
        }

        humidity?.let {
            SensorDataCard(
                title = "室内湿度",
                value = String.format("%.0f", it),
                unit = "%",
                icon = Icons.Filled.WaterDrop,
                gradientColors = listOf(Color(0xFF4ECDC4), Color(0xFF44A08D)),
                modifier = Modifier.weight(1f)
            )
        }
    }
}
