package com.cognitech.longjump.nav

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.cognitech.longjump.ui.screens.*

object Routes {
    const val Splash = "splash"
    const val Login = "login"
    const val Dashboard = "dashboard"
    const val Scan = "scan"
    const val Connected = "connected"
    const val Tabs = "tabs"
}

@Composable
fun LongJumpNav() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Routes.Splash) {
        composable(Routes.Splash) {
            SplashScreen(onDone = {
                nav.navigate(Routes.Login) {
                    popUpTo(0)
                }
            })
        }
        composable(Routes.Login) {
            LoginScreen(onSuccess = {
                nav.navigate(Routes.Dashboard)
            })
        }
        composable(Routes.Dashboard) {
            DashboardScreen(onConnect = {
                nav.navigate(Routes.Scan)
            })
        }
        composable(Routes.Scan) {
            ScanScreen(
                onConnected = {
                    nav.navigate(Routes.Connected)
                },
                onBack = {
                    nav.popBackStack()
                }
            )
        }
        composable(Routes.Connected) {
            ConnectedScreen(onContinue = {
                nav.navigate(Routes.Tabs) {
                    popUpTo(0)
                }
            })
        }
        composable(Routes.Tabs) {
            TabsScreen()
        }
    }
}
