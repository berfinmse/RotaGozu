package com.rotagozu.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rotagozu.app.R
import com.rotagozu.app.data.profile.Reward
import com.rotagozu.app.ui.auth.AuthScreen
import com.rotagozu.app.ui.components.RewardCelebration
import com.rotagozu.app.ui.map.MapScreen
import com.rotagozu.app.ui.onboarding.OnboardingScreen
import com.rotagozu.app.ui.profile.EditProfileScreen
import com.rotagozu.app.ui.profile.ProfileScreen
import com.rotagozu.app.ui.record.RecordScreen
import com.rotagozu.app.ui.report.ReportScreen
import com.rotagozu.app.ui.route.RouteScreen
import com.rotagozu.app.ui.settings.SettingsScreen
import kotlinx.coroutines.flow.Flow

private const val ONBOARDING = "onboarding"
private const val AUTH = "auth"
private const val EDIT_PROFILE = "edit_profile"
private const val SETTINGS = "settings"

private const val ARG_POINT_ID = "pointId"
private const val ARG_REPORT_ID = "reportId"
private const val REPORT = "report?$ARG_POINT_ID={$ARG_POINT_ID}&$ARG_REPORT_ID={$ARG_REPORT_ID}"

/** Haritaya "şu noktayı göster" isteğini taşıyan anahtar. */
private const val FOCUS_POINT_ID = "focusPointId"

/** Alt gezinme çubuğundaki sekmeler. */
private enum class Tab(val route: String, val label: String, @DrawableRes val icon: Int) {
    MAP("map", "Harita", R.drawable.ic_map),
    RECORD("record", "Kayıt", R.drawable.ic_record),
    ROUTE("route", "Rota", R.drawable.ic_route),
    PROFILE("profile", "Profil", R.drawable.ic_person),
}

/**
 * @param reportPointId "Burada ne vardı?" bildiriminden gelindiyse bildirimin ait olduğu nokta.
 */
@Composable
fun RotaGozuNavigation(
    onboardingCompleted: Boolean,
    reportPointId: String?,
    onReportPointHandled: () -> Unit,
    rewards: Flow<Reward>,
) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    // Tanıtım bitince ayar değişir; başlangıç hedefi sabit kalmazsa gezinme grafiği sıfırlanır.
    val startDestination = remember { if (onboardingCompleted) Tab.MAP.route else ONBOARDING }

    LaunchedEffect(reportPointId) {
        if (reportPointId != null) {
            navController.navigate("report?$ARG_POINT_ID=$reportPointId")
            onReportPointHandled()
        }
    }

    Scaffold(
        bottomBar = {
            if (Tab.entries.any { it.route == currentRoute }) {
                BottomBar(currentRoute, navController::navigateToTab)
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
            ) {
                composable(ONBOARDING) {
                    OnboardingScreen(onFinished = {
                        navController.navigate(AUTH) { popUpTo(ONBOARDING) { inclusive = true } }
                    })
                }
                composable(AUTH) {
                    AuthScreen(onFinished = {
                        // Başka bir ekrandan gelindiyse oraya dönülür, tanıtımdan gelindiyse haritaya geçilir.
                        if (navController.previousBackStackEntry != null) {
                            navController.popBackStack()
                        } else {
                            navController.navigate(Tab.MAP.route) { popUpTo(AUTH) { inclusive = true } }
                        }
                    })
                }
                composable(Tab.MAP.route) { entry ->
                    val focusPointId by entry.savedStateHandle
                        .getStateFlow<String?>(FOCUS_POINT_ID, null)
                        .collectAsStateWithLifecycle()
                    MapScreen(
                        focusPointId = focusPointId,
                        onFocusHandled = { entry.savedStateHandle[FOCUS_POINT_ID] = null },
                        onAddReport = { navController.navigate("report") },
                        onSignInClick = navController::navigateToAuth,
                    )
                }
                composable(Tab.RECORD.route) { RecordScreen() }
                composable(Tab.ROUTE.route) { RouteScreen() }
                composable(Tab.PROFILE.route) {
                    ProfileScreen(
                        onSignInClick = navController::navigateToAuth,
                        onEditProfile = { navController.navigate(EDIT_PROFILE) { launchSingleTop = true } },
                        onSettings = { navController.navigate(SETTINGS) { launchSingleTop = true } },
                        onShowOnMap = { pointId ->
                            navController.getBackStackEntry(Tab.MAP.route).savedStateHandle[FOCUS_POINT_ID] = pointId
                            navController.popBackStack(Tab.MAP.route, inclusive = false)
                        },
                        onEditReport = { navController.navigate("report?$ARG_REPORT_ID=$it") },
                    )
                }
                composable(EDIT_PROFILE) {
                    EditProfileScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                    )
                }
                composable(SETTINGS) { SettingsScreen(onBack = { navController.popBackStack() }) }
                composable(
                    REPORT,
                    arguments = listOf(ARG_POINT_ID, ARG_REPORT_ID).map { name ->
                        navArgument(name) {
                            type = NavType.StringType
                            nullable = true
                        }
                    },
                ) { entry ->
                    ReportScreen(
                        pointId = entry.arguments?.getString(ARG_POINT_ID),
                        reportId = entry.arguments?.getString(ARG_REPORT_ID),
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                        onSignInClick = navController::navigateToAuth,
                    )
                }
            }
            RewardCelebration(rewards, Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
private fun BottomBar(currentRoute: String?, onSelect: (Tab) -> Unit) {
    NavigationBar {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab.route == currentRoute,
                onClick = { onSelect(tab) },
                // Etiket zaten okunduğu için ikonun ayrıca açıklaması yoktur.
                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                label = { Text(tab.label) },
            )
        }
    }
}

private fun NavHostController.navigateToAuth() = navigate(AUTH) { launchSingleTop = true }

/** Sekmeler üst üste yığılmaz; geri tuşu her sekmeden haritaya döner. */
private fun NavHostController.navigateToTab(tab: Tab) = navigate(tab.route) {
    popUpTo(Tab.MAP.route) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
