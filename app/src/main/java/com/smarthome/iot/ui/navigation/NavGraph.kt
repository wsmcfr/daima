package com.smarthome.iot.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.smarthome.iot.ui.screens.*

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object DeviceList : Screen("devices")
    data object DeviceDetail : Screen("device/{deviceId}") {
        fun createRoute(deviceId: String) = "device/$deviceId"
    }
    data object SceneList : Screen("scenes")
    data object Settings : Screen("settings")
    data object CloudConfig : Screen("cloud_config")
}

@Composable
fun NavGraph(
    navController: NavHostController,
    startDestination: String = Screen.Home.route
) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Home.route) {
            HomeScreen(
                onDeviceClick = { device ->
                    navController.navigate(Screen.DeviceDetail.createRoute(device.deviceId))
                },
                onSeeAllDevices = {
                    navController.navigate(Screen.DeviceList.route)
                },
                onSeeAllScenes = {
                    navController.navigate(Screen.SceneList.route)
                }
            )
        }

        composable(Screen.DeviceList.route) {
            DeviceListScreen(
                onDeviceClick = { device ->
                    navController.navigate(Screen.DeviceDetail.createRoute(device.deviceId))
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.DeviceDetail.route,
            arguments = listOf(
                navArgument("deviceId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val deviceId = backStackEntry.arguments?.getString("deviceId") ?: ""
            DeviceDetailScreen(
                deviceId = deviceId,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.SceneList.route) {
            SceneListScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onCloudConfig = { navController.navigate(Screen.CloudConfig.route) }
            )
        }

        composable(Screen.CloudConfig.route) {
            CloudConfigScreen(
                onBack = { navController.popBackStack() },
                onConfigSuccess = { navController.popBackStack() }
            )
        }
    }
}
