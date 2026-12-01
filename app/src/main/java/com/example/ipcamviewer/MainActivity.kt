package com.example.ipcamviewer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ipcamviewer.data.WireGuardManager
import com.example.ipcamviewer.ui.CameraGridScreen
import com.example.ipcamviewer.ui.DiscoveryScreen
import com.example.ipcamviewer.ui.WireGuardScreen
import com.example.ipcamviewer.ui.theme.IpCamViewerTheme
import com.example.ipcamviewer.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private lateinit var wgManager: WireGuardManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wgManager = WireGuardManager(applicationContext)
        wgManager.tryAutoConnect()
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

            IpCamViewerTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()
                    val wg = remember { wgManager }

                    NavHost(
                        navController = navController,
                        startDestination = "grid"
                    ) {
                        composable("grid") {
                            CameraGridScreen(
                                viewModel = viewModel,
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
                                wgManager = wg,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            try {
                if (::wgManager.isInitialized) {
                    // Keep VPN if user enabled auto-start (reconnect on next launch)
                    // Always tear down on exit to avoid orphaned tunnel without UI
                    wgManager.disconnectBlocking()
                }
            } catch (_: Exception) {
            }
        }
        super.onDestroy()
    }
}
