package com.smarthome.iot.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.smarthome.iot.ui.theme.*
import com.smarthome.iot.viewmodel.ConfigUiState
import com.smarthome.iot.viewmodel.ConfigViewModel
import com.smarthome.iot.viewmodel.ConnectionState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudConfigScreen(
    onBack: () -> Unit,
    onConfigSuccess: () -> Unit,
    viewModel: ConfigViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()

    // 连接成功后自动返回
    LaunchedEffect(uiState.connectionState) {
        if (uiState.connectionState is ConnectionState.Success) {
            delay(1500)  // 显示成功状态1.5秒
            onConfigSuccess()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("云端配置", fontWeight = FontWeight.SemiBold)
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.resetConnectionState()
                        onBack()
                    }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (uiState.isConfigured) {
                        IconButton(onClick = { viewModel.clearConfig() }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "清除配置")
                        }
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(16.dp)
            ) {
                // 顶部图标
                ConfigHeader(isConfigured = uiState.isConfigured)

                Spacer(modifier = Modifier.height(24.dp))

                // 配置表单
                ConfigForm(
                    uiState = uiState,
                    onEndpointChange = viewModel::updateEndpoint,
                    onProjectIdChange = viewModel::updateProjectId,
                    onAccessKeyChange = viewModel::updateAccessKey,
                    onSecretKeyChange = viewModel::updateSecretKey,
                    onTogglePassword = viewModel::togglePasswordVisibility
                )

                Spacer(modifier = Modifier.height(32.dp))

                // 连接按钮
                ConnectButton(
                    connectionState = uiState.connectionState,
                    progress = uiState.connectingProgress,
                    onConnect = viewModel::testConnection,
                    onRetry = viewModel::resetConnectionState
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 提示信息
                HelpText()

                Spacer(modifier = Modifier.height(100.dp))
            }

            // 连接中对话框
            if (uiState.connectionState is ConnectionState.Connecting) {
                ConnectingDialog(
                    progress = uiState.connectingProgress,
                    timeoutSeconds = uiState.timeoutSeconds,
                    onCancel = viewModel::resetConnectionState
                )
            }

            // 超时对话框
            if (uiState.connectionState is ConnectionState.Timeout) {
                TimeoutDialog(
                    onRetry = {
                        viewModel.resetConnectionState()
                        viewModel.testConnection()
                    },
                    onCancel = viewModel::resetConnectionState
                )
            }
        }
    }
}

@Composable
private fun ConfigHeader(isConfigured: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        if (isConfigured) {
                            listOf(OnlineGreen, OnlineGreen.copy(alpha = 0.7f))
                        } else {
                            listOf(GradientStart, GradientEnd)
                        }
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isConfigured) Icons.Filled.CloudDone else Icons.Filled.CloudUpload,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (isConfigured) "已连接华为云" else "配置华为云IoT",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = if (isConfigured) "点击测试连接验证配置" else "请输入华为云IoTDA连接参数",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ConfigForm(
    uiState: ConfigUiState,
    onEndpointChange: (String) -> Unit,
    onProjectIdChange: (String) -> Unit,
    onAccessKeyChange: (String) -> Unit,
    onSecretKeyChange: (String) -> Unit,
    onTogglePassword: () -> Unit
) {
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
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // API Endpoint
            ConfigTextField(
                value = uiState.endpoint,
                onValueChange = onEndpointChange,
                label = "接入地址 (Endpoint)",
                placeholder = "https://iotda.cn-north-4.myhuaweicloud.com",
                icon = Icons.Outlined.Cloud,
                keyboardType = KeyboardType.Uri
            )

            // Project ID
            ConfigTextField(
                value = uiState.projectId,
                onValueChange = onProjectIdChange,
                label = "项目ID (Project ID)",
                placeholder = "32位字符串",
                icon = Icons.Outlined.Folder
            )

            // Access Key
            ConfigTextField(
                value = uiState.accessKey,
                onValueChange = onAccessKeyChange,
                label = "Access Key (AK)",
                placeholder = "20位字符串",
                icon = Icons.Outlined.Key
            )

            // Secret Key
            ConfigTextField(
                value = uiState.secretKey,
                onValueChange = onSecretKeyChange,
                label = "Secret Key (SK)",
                placeholder = "点击眼睛图标显示",
                icon = Icons.Outlined.Lock,
                isPassword = true,
                showPassword = uiState.showPassword,
                onTogglePassword = onTogglePassword
            )
        }
    }
}

@Composable
private fun ConfigTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    icon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    showPassword: Boolean = false,
    onTogglePassword: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        trailingIcon = {
            if (isPassword && onTogglePassword != null) {
                IconButton(onClick = onTogglePassword) {
                    Icon(
                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (showPassword) "隐藏" else "显示"
                    )
                }
            }
        },
        visualTransformation = if (isPassword && !showPassword) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
private fun ConnectButton(
    connectionState: ConnectionState,
    progress: Float,
    onConnect: () -> Unit,
    onRetry: () -> Unit
) {
    val isError = connectionState is ConnectionState.Failed
    val isSuccess = connectionState is ConnectionState.Success

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Button(
            onClick = {
                when (connectionState) {
                    is ConnectionState.Failed -> onRetry()
                    is ConnectionState.Idle, is ConnectionState.Success -> onConnect()
                    else -> {}
                }
            },
            enabled = connectionState !is ConnectionState.Connecting,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = when {
                    isSuccess -> OnlineGreen
                    isError -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                }
            )
        ) {
            when (connectionState) {
                is ConnectionState.Connecting -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("连接中...")
                }
                is ConnectionState.Success -> {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("连接成功")
                }
                is ConnectionState.Failed -> {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("重试")
                }
                else -> {
                    Icon(Icons.Filled.Link, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("测试连接")
                }
            }
        }

        // 错误信息
        AnimatedVisibility(visible = isError) {
            val errorMessage = (connectionState as? ConnectionState.Failed)?.message ?: "连接失败"
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun ConnectingDialog(
    progress: Float,
    timeoutSeconds: Int,
    onCancel: () -> Unit
) {
    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 动画图标
                val infiniteTransition = rememberInfiniteTransition(label = "connecting")
                val rotation by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(2000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "rotation"
                )

                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(70.dp),
                        strokeWidth = 4.dp,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Icon(
                        imageVector = Icons.Filled.Cloud,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "正在连接华为云...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(8.dp))

                val remainingSeconds = ((1 - progress) * timeoutSeconds).toInt()
                Text(
                    text = "超时时间: ${remainingSeconds}秒",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Spacer(modifier = Modifier.height(20.dp))

                TextButton(onClick = onCancel) {
                    Text("取消")
                }
            }
        }
    }
}

@Composable
private fun TimeoutDialog(
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        icon = {
            Icon(
                Icons.Filled.WifiOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(48.dp)
            )
        },
        title = {
            Text(
                text = "连接超时",
                textAlign = TextAlign.Center
            )
        },
        text = {
            Text(
                text = "无法连接到华为云服务器，请检查：\n\n" +
                        "1. 网络连接是否正常\n" +
                        "2. 接入地址是否正确\n" +
                        "3. 防火墙是否阻止连接",
                textAlign = TextAlign.Start
            )
        },
        confirmButton = {
            Button(onClick = onRetry) {
                Text("重试")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun HelpText() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "获取参数说明",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "• 接入地址：IoTDA控制台 → 总览\n" +
                            "• 项目ID：我的凭证 → API凭证\n" +
                            "• AK/SK：我的凭证 → 访问密钥",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
