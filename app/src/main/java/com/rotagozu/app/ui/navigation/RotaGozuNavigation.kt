package com.rotagozu.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rotagozu.app.R
import com.rotagozu.app.ui.auth.AuthScreen
import com.rotagozu.app.ui.map.MapScreen
import com.rotagozu.app.ui.onboarding.OnboardingScreen
import com.rotagozu.app.ui.profile.ProfileScreen
import com.rotagozu.app.ui.record.RecordScreen
import com.rotagozu.app.ui.route.RouteScreen

private const val ONBOARDING = "onboarding"
private const val AUTH = "auth"

/** Alt gezinme çubuğundaki sekmeler. */
private enum class Tab(val route: String, val label: String, @DrawableRes val icon: Int) {
    MAP("map", "Harita", R.drawable.ic_map),
    RECORD("record", "Kayıt", R.drawable.ic_record),
    ROUTE("route", "Rota", R.drawable.ic_route),
    PROFILE("profile", "Profil", R.drawable.ic_person),
}

@Composable
fun RotaGozuNavigation(onboardingCompleted: Boolean) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    // Tanıtım bitince ayar değişir; başlangıç hedefi sabit kalmazsa gezinme grafiği sıfırlanır.
    val startDestination = remember { if (onboardingCompleted) Tab.MAP.route else ONBOARDING }

    Scaffold(
        bottomBar = {
            if (Tab.entries.any { it.route == currentRoute }) {
                BottomBar(currentRoute, navController::navigateToTab)
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(ONBOARDING) {
                OnboardingScreen(onFinished = {
                    navController.navigate(AUTH) { popUpTo(ONBOARDING) { inclusive = true } }
                })
            }
            composable(AUTH) {
                AuthScreen(onFinished = {
                    // Profilden gelindiyse oraya dönülür, tanıtımdan gelindiyse haritaya geçilir.
                    if (!navController.popBackStack(Tab.PROFILE.route, inclusive = false)) {
                        navController.navigate(Tab.MAP.route) { popUpTo(AUTH) { inclusive = true } }
                    }
                })
            }
            composable(Tab.MAP.route) { MapScreen() }
            composable(Tab.RECORD.route) { RecordScreen() }
            composable(Tab.ROUTE.route) { RouteScreen() }
            composable(Tab.PROFILE.route) {
                ProfileScreen(onSignInClick = { navController.navigate(AUTH) { launchSingleTop = true } })
            }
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

/** Sekmeler üst üste yığılmaz; geri tuşu her sekmeden haritaya döner. */
private fun NavHostController.navigateToTab(tab: Tab) = navigate(tab.route) {
    popUpTo(Tab.MAP.route) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
