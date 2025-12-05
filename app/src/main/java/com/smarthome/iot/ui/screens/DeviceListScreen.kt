package com.smarthome.iot.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.smarthome.iot.data.model.Device
import com.smarthome.iot.data.model.DeviceType
import com.smarthome.iot.ui.components.DeviceCard
import com.smarthome.iot.viewmodel.HomeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceListScreen(
    onDeviceClick: (Device) -> Unit,
    onBack: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedFilter by remember { mutableStateOf<DeviceType?>(null) }
    var showOnlineOnly by remember { mutableStateOf(false) }

    val filteredDevices = remember(uiState.devices, selectedFilter, showOnlineOnly) {
        uiState.devices.filter { device ->
            val typeMatch = selectedFilter == null || device.deviceType == selectedFilter
            val onlineMatch = !showOnlineOnly || device.isOnline
            typeMatch && onlineMatch
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "全部设备",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${filteredDevices.size}个设备",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadData() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // 筛选器
            FilterSection(
                selectedFilter = selectedFilter,
                showOnlineOnly = showOnlineOnly,
                onFilterSelected = { selectedFilter = it },
                onOnlineFilterChanged = { showOnlineOnly = it }
            )

            // 设备列表
            if (uiState.isLoading && uiState.devices.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (filteredDevices.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.DevicesOther,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "没有找到设备",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                DeviceList(
                    devices = filteredDevices,
                    onDeviceClick = onDeviceClick,
                    onDeviceToggle = { device, turnOn ->
                        viewModel.controlDevice(device, turnOn)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSection(
    selectedFilter: DeviceType?,
    showOnlineOnly: Boolean,
    onFilterSelected: (DeviceType?) -> Unit,
    onOnlineFilterChanged: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        // 设备类型筛选
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { onFilterSelected(null) },
                label = { Text("全部") },
                leadingIcon = {
                    if (selectedFilter == null) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            )

            FilterChip(
                selected = selectedFilter == DeviceType.LED,
                onClick = {
                    onFilterSelected(if (selectedFilter == DeviceType.LED) null else DeviceType.LED)
                },
                label = { Text("灯具") },
                leadingIcon = {
                    Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            )

            FilterChip(
                selected = selectedFilter == DeviceType.SWITCH,
                onClick = {
                    onFilterSelected(if (selectedFilter == DeviceType.SWITCH) null else DeviceType.SWITCH)
                },
                label = { Text("开关") },
                leadingIcon = {
                    Icon(Icons.Filled.ToggleOn, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 在线筛选
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = showOnlineOnly,
                onClick = { onOnlineFilterChanged(!showOnlineOnly) },
                label = { Text("仅显示在线") },
                leadingIcon = {
                    if (showOnlineOnly) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun DeviceList(
    devices: List<Device>,
    onDeviceClick: (Device) -> Unit,
    onDeviceToggle: (Device, Boolean) -> Unit
) {
    val deviceStates = remember(devices) {
        mutableStateMapOf<String, Boolean>().apply {
            devices.forEach { device ->
                put(device.deviceId, device.isOnline)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(
            items = devices,
            key = { it.deviceId }
        ) { device ->
            val isOn = deviceStates[device.deviceId] ?: false

            AnimatedVisibility(
                visible = true,
                enter = fadeIn() + slideInVertically(),
                exit = fadeOut() + slideOutVertically()
            ) {
                DeviceCard(
                    device = device,
                    isOn = isOn,
                    onToggle = { turnOn ->
                        deviceStates[device.deviceId] = turnOn
                        onDeviceToggle(device, turnOn)
                    },
                    onClick = { onDeviceClick(device) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 底部空间
        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}
