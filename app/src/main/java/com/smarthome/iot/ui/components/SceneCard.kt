package com.smarthome.iot.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smarthome.iot.data.model.Scene
import com.smarthome.iot.data.model.SceneIcon
import com.smarthome.iot.ui.theme.*

@Composable
fun SceneCard(
    scene: Scene,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (scene.isActive) 1.02f else 1f,
        animationSpec = tween(200),
        label = "scale"
    )

    val backgroundColor by animateColorAsState(
        targetValue = if (scene.isActive) {
            getSceneColor(scene.icon).copy(alpha = 0.15f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = tween(300),
        label = "backgroundColor"
    )

    Card(
        modifier = modifier
            .scale(scale)
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (scene.isActive) 6.dp else 2.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 场景图标
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        if (scene.isActive) {
                            Brush.linearGradient(
                                listOf(
                                    getSceneColor(scene.icon),
                                    getSceneColor(scene.icon).copy(alpha = 0.7f)
                                )
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surface,
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = getSceneIcon(scene.icon),
                    contentDescription = scene.name,
                    tint = if (scene.isActive) Color.White else getSceneColor(scene.icon),
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 场景名称
            Text(
                text = scene.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            // 状态指示
            Text(
                text = if (scene.isActive) "已激活" else "${scene.actions.size}个动作",
                style = MaterialTheme.typography.bodySmall,
                color = if (scene.isActive) getSceneColor(scene.icon) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SceneCardHorizontal(
    scene: Scene,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (scene.isActive) {
            getSceneColor(scene.icon).copy(alpha = 0.15f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = tween(300),
        label = "backgroundColor"
    )

    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 场景图标
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (scene.isActive) {
                            getSceneColor(scene.icon)
                        } else {
                            getSceneColor(scene.icon).copy(alpha = 0.2f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = getSceneIcon(scene.icon),
                    contentDescription = scene.name,
                    tint = if (scene.isActive) Color.White else getSceneColor(scene.icon),
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = scene.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${scene.actions.size}个动作",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 执行按钮
            FilledTonalButton(
                onClick = onClick,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (scene.isActive) {
                        getSceneColor(scene.icon)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (scene.isActive) {
                        Color.White
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                )
            ) {
                Text(if (scene.isActive) "已激活" else "执行")
            }
        }
    }
}

@Composable
private fun getSceneIcon(sceneIcon: SceneIcon): ImageVector {
    return when (sceneIcon) {
        SceneIcon.HOME -> Icons.Filled.Home
        SceneIcon.AWAY -> Icons.Filled.ExitToApp
        SceneIcon.SLEEP -> Icons.Filled.Bedtime
        SceneIcon.MOVIE -> Icons.Filled.Movie
        SceneIcon.PARTY -> Icons.Filled.Celebration
        SceneIcon.WORK -> Icons.Filled.Work
        SceneIcon.MORNING -> Icons.Filled.WbSunny
        SceneIcon.EVENING -> Icons.Filled.NightsStay
        SceneIcon.CUSTOM -> Icons.Filled.AutoAwesome
    }
}

@Composable
private fun getSceneColor(sceneIcon: SceneIcon): Color {
    return when (sceneIcon) {
        SceneIcon.HOME -> SceneHomeColor
        SceneIcon.AWAY -> SceneAwayColor
        SceneIcon.SLEEP -> SceneSleepColor
        SceneIcon.MOVIE -> SceneMovieColor
        SceneIcon.PARTY -> Color(0xFFFF5722)
        SceneIcon.WORK -> Color(0xFF607D8B)
        SceneIcon.MORNING -> Color(0xFFFFB300)
        SceneIcon.EVENING -> Color(0xFF5C6BC0)
        SceneIcon.CUSTOM -> MaterialTheme.colorScheme.primary
    }
}
