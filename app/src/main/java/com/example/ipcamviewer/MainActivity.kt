package com.example.ipcamviewer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ipcamviewer.ui.CameraGridScreen
import com.example.ipcamviewer.ui.DiscoveryScreen
import com.example.ipcamviewer.ui.FullScreenCameraScreen
import com.example.ipcamviewer.ui.theme.IpCamViewerTheme
import com.example.ipcamviewer.data.WireGuardManager
import com.example.ipcamviewer.ui.WireGuardScreen
import com.example.ipcamviewer.viewmodel.MainViewModel
import androidx.compose.runtime.remember

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IpCamViewerTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()
                    val viewModel: MainViewModel = viewModel()
                    val wgManager = remember { WireGuardManager(this@MainActivity) }

                    NavHost(
                        navController = navController,
                        startDestination = "grid"
                    ) {
                        composable("grid") {
                            CameraGridScreen(
                                viewModel = viewModel,
                                onCameraClick = { camera ->
                                    navController.navigate("fullscreen/${camera.id}")
                                },
                                onOpenDiscovery = {
                                    navController.navigate("discovery")
                                },
                                onOpenWireGuard = {
                                    navController.navigate("wireguard")
                                }
                            )
                        }
                        composable("discovery") {
                            DiscoveryScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("wireguard") {
                            WireGuardScreen(
                                wgManager = wgManager,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("fullscreen/{cameraId}") { backStackEntry ->
                            val cameraId = backStackEntry.arguments?.getString("cameraId")
                            val cameras by viewModel.cameras.collectAsStateWithLifecycle()
                            val camera = cameras.find { it.id == cameraId }

                            if (camera != null) {
                                FullScreenCameraScreen(
                                    camera = camera,
                                    onBack = { navController.popBackStack() }
                                )
                            } else {
                                navController.popBackStack()
                            }
                        }
                    }
                }
            }
        }
    }
}
