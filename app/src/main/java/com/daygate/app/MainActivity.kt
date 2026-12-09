package com.daygate.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.daygate.app.data.LocalStore
import com.daygate.app.service.GateMonitorService
import com.daygate.app.ui.screens.DashboardScreen
import com.daygate.app.ui.screens.LoginScreen
import com.daygate.app.ui.screens.PermissionsOnboardingScreen
import com.daygate.app.ui.theme.DayGateTheme
import com.daygate.app.util.PermissionHelper

private enum class AppRoute {
    LOGIN,
    PERMISSIONS,
    DASHBOARD
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = LocalStore(this)

        setContent {
            DayGateTheme {
                val initialRoute = when {
                    !store.getSession().isLoggedIn -> AppRoute.LOGIN
                    !PermissionHelper.hasOverlayPermission(this) ||
                        !PermissionHelper.hasUsageStatsPermission(this) -> AppRoute.PERMISSIONS
                    else -> {
                        GateMonitorService.start(this)
                        AppRoute.DASHBOARD
                    }
                }

                var route by remember { mutableStateOf(initialRoute) }

                when (route) {
                    AppRoute.LOGIN -> LoginScreen(
                        onLoginSuccess = { email ->
                            store.login(email)
                            route = AppRoute.PERMISSIONS
                        }
                    )
                    AppRoute.PERMISSIONS -> PermissionsOnboardingScreen(
                        onComplete = {
                            GateMonitorService.start(this)
                            route = AppRoute.DASHBOARD
                        }
                    )
                    AppRoute.DASHBOARD -> DashboardScreen(
                        store = store,
                        onOpenPermissions = { route = AppRoute.PERMISSIONS },
                        onLogout = {
                            store.logout()
                            route = AppRoute.LOGIN
                        }
                    )
                }
            }
        }
    }
}
