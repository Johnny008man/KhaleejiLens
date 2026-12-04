package com.khaleejilens.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.ui.camera.CameraScreen
import com.khaleejilens.ui.camera.CameraViewModel
import com.khaleejilens.ui.onboarding.OnboardingScreen
import com.khaleejilens.ui.settings.SettingsScreen
import com.khaleejilens.ui.settings.SettingsViewModel
import com.khaleejilens.ui.theme.LensTheme
import com.khaleejilens.ui.chat.ChatScreen
import com.khaleejilens.ui.translate.TranslateScreen
import com.khaleejilens.ui.translate.TranslateViewModel
import com.khaleejilens.ui.wordbook.WordbookScreen
import com.khaleejilens.ui.wordbook.WordbookViewModel
import kotlinx.coroutines.launch

private data class Destination(val route: String, val label: String, val icon: ImageVector)

private val destinations = listOf(
    Destination("translate", "Translate", Icons.Rounded.Translate),
    Destination("chat", "Chat", Icons.Rounded.Forum),
    Destination("wordbook", "Wordbook", Icons.Rounded.Style),
    Destination("lens", "Lens", Icons.Rounded.CenterFocusStrong),
    Destination("settings", "Settings", Icons.Rounded.Settings),
)

@Composable
fun AppRoot(
    settings: AppSettings,
    settingsRepo: SettingsRepository,
    onRequestCapture: () -> Unit,
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    if (!settings.onboardingDone) {
        val settingsViewModel: SettingsViewModel = hiltViewModel()
        OnboardingScreen(
            viewModel = settingsViewModel,
            onRequestCapture = onRequestCapture,
            onDone = {
                scope.launch { settingsRepo.setOnboardingDone(true) }
            },
        )
    } else {
        MainShell(onRequestCapture = onRequestCapture)
    }
}

@Composable
private fun MainShell(onRequestCapture: () -> Unit) {
    val navController = rememberNavController()
    val palette = LensTheme.palette
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Box(
                Modifier
                    .background(palette.surface)
                    .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            ) {
                NavigationBar(
                    containerColor = palette.surface,
                    tonalElevation = 0.dp,
                ) {
                    destinations.forEach { destination ->
                        val selected = currentRoute == destination.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (currentRoute != destination.route) {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Box(
                                    Modifier
                                        .clip(CircleShape)
                                        .then(
                                            if (selected) {
                                                Modifier.background(palette.accentSoft)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        destination.icon,
                                        contentDescription = destination.label,
                                        tint = if (selected) palette.accentDeep else palette.textMuted,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            },
                            label = {
                                Text(
                                    destination.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) palette.accentDeep else palette.textMuted,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                selectedIconColor = palette.accentDeep,
                                unselectedIconColor = palette.textMuted,
                                selectedTextColor = palette.accentDeep,
                                unselectedTextColor = palette.textMuted,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NavHost(
                navController = navController,
                startDestination = "translate",
                modifier = Modifier.fillMaxSize(),
            ) {
                composable("translate") {
                    val viewModel: TranslateViewModel = hiltViewModel()
                    TranslateScreen(
                        viewModel = viewModel,
                        onOpenSettings = { navController.navigate("settings") },
                    )
                }
                composable("chat") {
                    ChatScreen()
                }
                composable("wordbook") {
                    val viewModel: WordbookViewModel = hiltViewModel()
                    WordbookScreen(viewModel = viewModel)
                }
                composable("lens") {
                    val viewModel: CameraViewModel = hiltViewModel()
                    CameraScreen(
                        viewModel = viewModel,
                        onOpenSettings = { navController.navigate("settings") },
                    )
                }
                composable("settings") {
                    val viewModel: SettingsViewModel = hiltViewModel()
                    SettingsScreen(viewModel = viewModel)
                }
            }
        }
    }
}
